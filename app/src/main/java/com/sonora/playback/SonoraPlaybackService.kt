package com.sonora.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.SessionError
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.sonora.auto.AutoBrowser
import com.sonora.auto.AutoSource
import com.sonora.auto.AutoTree
import com.sonora.auto.VoicePlay
import com.sonora.MainActivity
import com.sonora.R
import com.sonora.data.Album
import com.sonora.data.PlaybackSnapshot
import com.sonora.data.SonoraPrefs
import com.sonora.nowplaying.EngineHandle
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.RepeatMode
import com.sonora.studio.AudioStudioConfig
import com.sonora.studio.ReplayGain
import com.sonora.studio.ReplayGainTags
import com.sonora.studio.StudioEffects
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.sonora.i18n.tr
import androidx.compose.ui.graphics.asAndroidBitmap

/**
 * M6 background playback. Owns both players (front for output, back as the
 * crossfade partner), the media session behind the notification and
 * lock-screen, the Studio EQ on each audio session, the FFT analyzer, and
 * ReplayGain application. Transport policy stays in the orchestrator's
 * [NowPlayingState]: the service executes cue/queue commands and reports
 * engine truth through [PlaybackHub].
 */
// Media3 marks several session hooks used here (custom layouts, sink
// builders, resumption) as unstable API; they are pinned to 1.4.1.
@OptIn(UnstableApi::class)
class SonoraPlaybackService : MediaLibraryService() {

    companion object {
        const val ACTION_START = "sonora.action.START"
        private val MUSIC: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        private const val POLL_MS = 100L
        private const val SNAPSHOT_TICKS = 100
        private const val ART_TIMEOUT_MS = 400L
        private const val RG_CACHE_CAP = 32
        private const val ART_CACHE_CAP = 8
        private const val LIKE_TICKS = 10
        private const val LOCK_ART_PX = 512
    }

    private lateinit var session: MediaLibrarySession
    private val auto by lazy { AutoBrowser(this) }
    private lateinit var front: ExoPlayer
    private lateinit var back: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var studio = AudioStudioConfig()
    private var queueUris: List<String> = emptyList()
    private var queueTitles: List<String> = emptyList()
    private var queueArtists: List<String> = emptyList()
    private var singleQueue = false
    private var queueGeneration = 0

    private var rgFront = 1f
    private var rgBack = 1f
    private var frontUri: String? = null
    private var backUri: String? = null
    private val rgCache = LinkedHashMap<String, ReplayGainTags?>(RG_CACHE_CAP, 0.75f, true)
    private val artCache = LinkedHashMap<String, ByteArray>(ART_CACHE_CAP, 0.75f, true)

    private var effectsFront = StudioEffects()
    private var effectsBack = StudioEffects()
    // One PCM tap per player; the visualizer follows the audible one.
    private val taps = HashMap<ExoPlayer, AudioTap>()

    private var fade: FadeRun? = null

    private data class FadeRun(val targetIndex: Int, val targetUri: String, val fadeMs: Long)

    // --- Lifecycle ----------------------------------------------------------

    override fun onCreate() {
        super.onCreate()
        front = buildPlayer(holdsFocus = true)
        back = buildPlayer(holdsFocus = false)
        front.addListener(playerListener(front))
        back.addListener(playerListener(back))
        VizFeed.active = taps[front]
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibrarySession.Builder(this, front, sessionCallback)
            .setId("sonora")
            .setSessionActivity(contentIntent)
            .build()
        val provider = DefaultMediaNotificationProvider(this)
        provider.setSmallIcon(R.drawable.ic_notification)
        setMediaNotificationProvider(provider)
        scope.launch { ensureStudio() }
        // Sleep-timer fade: follow the level the app sets.
        scope.launch { PlaybackHub.sleepGain.collect { applyVolumes() } }
        scope.launch {
            while (isActive) {
                delay(POLL_MS)
                poll()
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildPlayer(holdsFocus: Boolean): ExoPlayer {
        val tap = AudioTap()
        // The tap sits in the audio sink after gapless trimming, so it
        // sees exactly the samples that will be played.
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(TeeAudioProcessor(tap)))
                .build()
        }
        return ExoPlayer.Builder(this, renderers)
            // Only the audible player holds audio focus. Android treats two
            // focus holders in one app as rivals: the incoming crossfade
            // track took focus from the outgoing one, which paused it, and
            // the pause then stopped the incoming track as well.
            .setAudioAttributes(MUSIC, holdsFocus)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_OFF
                shuffleModeEnabled = false
                volume = 1f
                tap.bind(this)
                taps[this] = tap
            }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        // A null intent means the system restarted us: resume only when
        // listening was actually interrupted, otherwise stand down.
        if (intent == null) scope.launch { restoreSnapshot() }
        return START_STICKY
    }

    private var studioLoaded = false

    private suspend fun ensureStudio() {
        if (studioLoaded) return
        studioLoaded = true
        studio = SonoraPrefs.loadStudio(applicationContext)
        applyStudioToPlayers()
        applyVolumes()
    }

    /** M7 sticky resume: rebuilds the interrupted session headlessly. */
    private suspend fun restoreSnapshot() {
        ensureStudio()
        com.sonora.nowplaying.StoreBoot.ensure(applicationContext)
        val snapshot = SonoraPrefs.loadSnapshot(applicationContext)
        val album = snapshot?.toAlbum()
        if (snapshot == null || album == null || !album.isReal || !snapshot.wasPlaying) {
            stopSelf()
            return
        }
        val restored = NowPlayingState(album, snapshot.trackIndex).apply {
            restore(
                snapshot.trackIndex,
                snapshot.positionMs,
                playing = true,
                snapshot.shuffle,
                if (snapshot.repeatOne) RepeatMode.ONE else RepeatMode.OFF,
            )
            engine = directEngine
        }
        PlaybackOrchestrator.attachRestored(restored)
        handleQueueLoad(
            uris = snapshot.trackUris,
            titles = snapshot.trackTitles,
            artists = List(snapshot.trackUris.size) { album.artist },
            index = restored.trackIndex,
            singleQueue = snapshot.shuffle || !studio.gapless,
            positionMs = restored.positionMs,
        )
        front.repeatMode = if (snapshot.repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        restored.play()
    }

    /** Direct in-process engine for restored sessions (no binder hop). */
    private val directEngine = object : EngineHandle {
        override fun enginePlay(index: Int, uri: String) = handleCueTrack(index, uri)

        override fun engineResume() {
            if (front.playbackState == Player.STATE_ENDED) {
                front.seekTo(front.currentMediaItemIndex, 0L)
            }
            front.play()
        }

        override fun enginePause() = front.pause()

        override fun engineQueueChanged(album: Album, index: Int) = handleQueueEdit(
            uris = album.tracks.map { it.uri ?: "" },
            titles = album.tracks.map { it.title },
            artists = album.tracks.map { it.artist ?: album.artist },
            index = index,
        )

        override fun engineSeekTo(positionMs: Long) {
            front.seekTo(positionMs.coerceAtLeast(0L))
            PlaybackHub.publishPosition(positionMs.coerceAtLeast(0L))
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!front.isPlaying && !back.isPlaying) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        VizFeed.active = null
        effectsFront.release()
        effectsBack.release()
        session.release()
        front.release()
        back.release()
        super.onDestroy()
    }

    // --- Session callbacks --------------------------------------------------

    private val sessionCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                .buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()
            // Browsing for everyone (the car); Spindle's own queue and
            // studio commands only for Spindle itself.
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                .buildUpon()
                // The heart: lock screen, notification and car may all tap it.
                .add(SessionCommand(PlaybackCommands.LIKE, Bundle.EMPTY))
                .apply {
                    if (controller.packageName == packageName) {
                        add(SessionCommand(PlaybackCommands.CUE, Bundle.EMPTY))
                        add(SessionCommand(PlaybackCommands.QUEUE, Bundle.EMPTY))
                        add(SessionCommand(PlaybackCommands.QUEUE_EDIT, Bundle.EMPTY))
                        add(SessionCommand(PlaybackCommands.STUDIO, Bundle.EMPTY))
                        add(SessionCommand(PlaybackCommands.REPEAT_ONE, Bundle.EMPTY))
                    }
                }
                .build()
            return MediaSession.ConnectionResult.accept(sessionCommands, playerCommands)
        }

        // Interception (not gating): next/prev execute state-machine
        // policy instead of raw player seeks. The return is a result code
        // (SUCCESS forwards, anything else drops); the deprecation points
        // at setAvailableCommands, which can only remove buttons, not
        // redirect them.
        @Suppress("DEPRECATION")
        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int {
            // Notification/lock-screen transport runs through the state
            // machine, never around it.
            return when (playerCommand) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                -> {
                    PlaybackOrchestrator.state?.next()
                    SessionResult.RESULT_ERROR_NOT_SUPPORTED
                }
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                -> {
                    PlaybackOrchestrator.state?.prev()
                    SessionResult.RESULT_ERROR_NOT_SUPPORTED
                }
                else -> SessionResult.RESULT_SUCCESS
            }
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            command: SessionCommand,
            args: Bundle,
        ): com.google.common.util.concurrent.ListenableFuture<SessionResult> {
            when (command.customAction) {
                PlaybackCommands.CUE -> handleCue(args)
                PlaybackCommands.QUEUE -> handleQueue(args)
                PlaybackCommands.QUEUE_EDIT -> handleQueueEdit(
                    uris = args.getStringArrayList(PlaybackCommands.EXTRA_URIS)?.toList().orEmpty(),
                    titles = args.getStringArrayList(PlaybackCommands.EXTRA_TITLES)?.toList().orEmpty(),
                    artists = args.getStringArrayList(PlaybackCommands.EXTRA_ARTISTS)?.toList().orEmpty(),
                    index = args.getInt(PlaybackCommands.EXTRA_INDEX),
                )
                PlaybackCommands.STUDIO -> handleStudio(args)
                PlaybackCommands.LIKE -> toggleLike()
                PlaybackCommands.REPEAT_ONE -> {
                    front.repeatMode = if (args.getBoolean(PlaybackCommands.EXTRA_ENABLED)) {
                        Player.REPEAT_MODE_ONE
                    } else {
                        Player.REPEAT_MODE_OFF
                    }
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        // --- Android Auto: browse, search, play --------------------------

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(auto.rootItem(), auto.rootParams()))

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = browse { src ->
            val all = AutoTree.shown(parentId, src)
            val from = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
            val to = (from.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
            LibraryResult.ofItemList(all.subList(from, to).map(auto::item), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = browse { src ->
            val parentGuess = AutoTree.root().map { it.id } + AutoTree.ALBUMS
            val node = parentGuess.asSequence().flatMap { AutoTree.children(it, src) }.firstOrNull { it.id == mediaId }
            if (node == null) LibraryResult.ofError(SessionError.ERROR_BAD_VALUE) else LibraryResult.ofItem(auto.item(node), null)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> = browse { src ->
            session.notifySearchResultChanged(browser, query, searchRows(query, src).size, params)
            LibraryResult.ofVoid()
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = browse { src ->
            val all = searchRows(query, src)
            val from = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
            val to = (from.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
            LibraryResult.ofItemList(all.subList(from, to).map(auto::item), params)
        }

        /**
         * A pick or a voice request from the car. Spindle plays it through
         * its own queue (the same one the phone screen drives), so the
         * items are never handed to the player directly: the failed
         * future tells Media3 there is nothing more to do.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val item = mediaItems.getOrNull(startIndex.coerceAtLeast(0)) ?: mediaItems.firstOrNull()
            if (item != null) {
                val query = item.requestMetadata.searchQuery
                val hints = item.requestMetadata.extras
                scope.launch {
                    if (query != null) {
                        VoicePlay.play(this@SonoraPlaybackService, VoicePlay.request(query, hints))
                    } else {
                        AutoTree.resolve(item.mediaId, auto.source())?.let { VoicePlay.start(this@SonoraPlaybackService, it) }
                    }
                }
            }
            return Futures.immediateFailedFuture(UnsupportedOperationException("Played through Spindle's queue"))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFailedFuture(UnsupportedOperationException("Played through Spindle's queue"))

        /** Play pressed in the car with nothing loaded: carry on from last time. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            scope.launch { resumeLast() }
            return Futures.immediateFailedFuture(UnsupportedOperationException("Resumed through Spindle's queue"))
        }
    }

    private fun <T : Any> browse(block: (AutoSource) -> LibraryResult<T>): ListenableFuture<LibraryResult<T>> {
        val future = SettableFuture.create<LibraryResult<T>>()
        scope.launch {
            future.set(
                try {
                    block(auto.source())
                } catch (_: Exception) {
                    LibraryResult.ofError<T>(SessionError.ERROR_UNKNOWN)
                },
            )
        }
        return future
    }

    /** Text search in the car: the best match first, then songs whose title or artist fits. */
    private fun searchRows(query: String, src: AutoSource) = AutoTree.searchRows(query, src)

    private suspend fun resumeLast() {
        ensureStudio()
        SessionResume.last(this)
    }

    // --- Commands -----------------------------------------------------------

    private fun handleQueue(args: Bundle) {
        val uris = args.getStringArrayList(PlaybackCommands.EXTRA_URIS)?.toList()
        if (uris.isNullOrEmpty()) return
        handleQueueLoad(
            uris = uris,
            titles = args.getStringArrayList(PlaybackCommands.EXTRA_TITLES)?.toList() ?: emptyList(),
            artists = args.getStringArrayList(PlaybackCommands.EXTRA_ARTISTS)?.toList() ?: emptyList(),
            index = args.getInt(PlaybackCommands.EXTRA_INDEX),
            singleQueue = args.getBoolean(PlaybackCommands.EXTRA_SINGLE),
            positionMs = args.getLong(PlaybackCommands.EXTRA_POSITION),
        )
    }

    private fun handleQueueLoad(
        uris: List<String>,
        titles: List<String>,
        artists: List<String>,
        index: Int,
        singleQueue: Boolean,
        positionMs: Long,
    ) {
        cancelFade()
        queueUris = uris
        queueTitles = titles.takeIf { it.size == uris.size } ?: List(uris.size) { "" }
        queueArtists = artists.takeIf { it.size == uris.size } ?: List(uris.size) { "" }
        this.singleQueue = singleQueue
        val safeIndex = index.coerceIn(uris.indices)
        val position = positionMs.coerceAtLeast(0L)
        val generation = ++queueGeneration
        PlaybackHub.reset()
        if (singleQueue) {
            front.setMediaItem(buildItem(uris[safeIndex], safeIndex))
        } else {
            front.setMediaItems(uris.mapIndexed { i, uri -> buildItem(uri, i) })
        }
        front.seekToDefaultPosition(if (singleQueue) 0 else safeIndex)
        if (position > 0L) front.seekTo(position)
        frontUri = uris[safeIndex]
        PlaybackHub.publishPosition(position)
        applyVolumes()
        // Prepare waits briefly for cover art so the notification is
        // complete from the first frame; playback never waits longer.
        scope.launch(Dispatchers.IO) {
            val bytes = artFor(uris[safeIndex])
            withContext(Dispatchers.Main.immediate) {
                if (generation != queueGeneration) return@withContext
                // Never enrich a playing item: replacing it would restart
                // the track. Slow art simply misses this track's artwork.
                if (bytes != null && !front.isPlaying) enrichItem(safeIndex, bytes)
                front.prepare()
            }
        }
        scope.launch(Dispatchers.Main.immediate) {
            delay(ART_TIMEOUT_MS)
            if (generation == queueGeneration) front.prepare()
        }
        resolveReplayGain(uris[safeIndex]) { gain ->
            rgFront = gain
            applyVolumes()
        }
        publishFormat()
        prefetchNextArt(safeIndex)
        persistSnapshot()
    }

    /**
     * Live queue edit. The playing item is never replaced (that would
     * restart it): in gapless mode the items around it are removed and
     * rebuilt in the new order; in single-item mode only the lists change,
     * since policy picks the next track anyway. A crossfade already
     * heading for a now-stale next track is dropped.
     */
    private fun handleQueueEdit(
        uris: List<String>,
        titles: List<String>,
        artists: List<String>,
        index: Int,
    ) {
        if (uris.isEmpty() || uris.any { it.isBlank() } || index !in uris.indices) return
        val playingUri = front.currentMediaItem?.localConfiguration?.uri?.toString()
        if (!singleQueue && playingUri != null && playingUri != uris[index]) {
            // A gapless advance landed between the edit and this command:
            // the UI's index is one behind. Reload at the item actually
            // playing rather than rebuild around the wrong one.
            val actual = uris.indexOf(playingUri).takeIf { it >= 0 } ?: index
            handleQueueLoad(uris, titles, artists, actual, singleQueue = false, positionMs = front.currentPosition)
            PlaybackHub.emitTransition(actual)
            return
        }
        cancelFade()
        queueUris = uris
        queueTitles = titles.takeIf { it.size == uris.size } ?: List(uris.size) { "" }
        queueArtists = artists.takeIf { it.size == uris.size } ?: List(uris.size) { "" }
        if (!singleQueue && front.mediaItemCount > 0) {
            val playing = front.currentMediaItemIndex
            if (playing + 1 < front.mediaItemCount) front.removeMediaItems(playing + 1, front.mediaItemCount)
            if (playing > 0) front.removeMediaItems(0, playing)
            if (index > 0) front.addMediaItems(0, (0 until index).map { buildItem(uris[it], it) })
            if (index < uris.lastIndex) {
                front.addMediaItems((index + 1..uris.lastIndex).map { buildItem(uris[it], it) })
            }
        }
        prefetchNextArt(index)
        persistSnapshot()
    }

    private fun handleCue(args: Bundle) {
        val index = args.getInt(PlaybackCommands.EXTRA_INDEX)
        val uri = args.getString(PlaybackCommands.EXTRA_URI) ?: return
        handleCueTrack(index, uri)
    }

    private fun handleCueTrack(index: Int, uri: String) {
        cancelFade()
        val generation = ++queueGeneration
        if (singleQueue) {
            val playing = front.playWhenReady
            front.setMediaItem(buildItem(uri, index))
            frontUri = uri
            scope.launch(Dispatchers.IO) {
                val bytes = artFor(uri)
                withContext(Dispatchers.Main.immediate) {
                    if (generation != queueGeneration) return@withContext
                    if (bytes != null && !front.isPlaying) enrichItem(index, bytes)
                    front.prepare()
                    if (playing) front.play()
                }
            }
            scope.launch(Dispatchers.Main.immediate) {
                delay(ART_TIMEOUT_MS)
                if (generation == queueGeneration) {
                    front.prepare()
                    if (playing) front.play()
                }
            }
        } else {
            front.seekToDefaultPosition(index.coerceIn(0, (front.mediaItemCount - 1).coerceAtLeast(0)))
            frontUri = queueUris.getOrNull(index) ?: uri
        }
        applyVolumes()
        PlaybackHub.publishPosition(0L)
        resolveReplayGain(uri) { gain ->
            rgFront = gain
            applyVolumes()
        }
        publishFormat()
        prefetchNextArt(index)
        persistSnapshot()
    }

    /** Captures the resumable session; skipped when nothing is playing. */
    private fun persistSnapshot() {
        val state = PlaybackOrchestrator.state ?: return
        val snapshot = PlaybackSnapshot.from(
            state.album,
            state.trackIndex,
            PlaybackHub.positionMs.value,
            state.isPlaying,
            state.shuffle,
            state.repeatMode == RepeatMode.ONE,
        ) ?: return
        scope.launch { SonoraPrefs.saveSnapshot(applicationContext, snapshot) }
    }

    private fun handleStudio(args: Bundle) {
        val bands = args.getFloatArray(PlaybackCommands.EXTRA_BANDS)?.toList()
        studio = AudioStudioConfig(
            eqEnabled = args.getBoolean(PlaybackCommands.EXTRA_EQ_ENABLED, studio.eqEnabled),
            bands = bands?.takeIf { it.size == AudioStudioConfig.BAND_COUNT } ?: studio.bands,
            presetName = studio.presetName,
            preampDb = args.getFloat(PlaybackCommands.EXTRA_PREAMP, studio.preampDb),
            replayGain = SonoraPrefs.decodeReplayGain(args.getString(PlaybackCommands.EXTRA_RG)),
            gapless = args.getBoolean(PlaybackCommands.EXTRA_GAPLESS, studio.gapless),
            crossfadeEnabled = args.getBoolean(
                PlaybackCommands.EXTRA_XFADE_ENABLED, studio.crossfadeEnabled,
            ),
            crossfadeSecs = args.getInt(PlaybackCommands.EXTRA_XFADE_SECS, studio.crossfadeSecs)
                .coerceIn(AudioStudioConfig.MIN_CROSSFADE_SECS, AudioStudioConfig.MAX_CROSSFADE_SECS),
            speed = AudioStudioConfig.clampSpeed(args.getFloat(PlaybackCommands.EXTRA_SPEED, studio.speed)),
            pitchSemitones = AudioStudioConfig.clampPitch(args.getInt(PlaybackCommands.EXTRA_PITCH, studio.pitchSemitones)),
        )
        applyStudioToPlayers()
        frontUri?.let { uri -> resolveReplayGain(uri) { rgFront = it; applyVolumes() } }
        backUri?.let { uri -> resolveReplayGain(uri) { rgBack = it; applyVolumes() } }
        applyVolumes()
    }

    // --- Player events --------------------------------------------------------
    //
    // Each player gets its own listener bound to its instance; the
    // front/back role is resolved per callback because fades swap roles.

    private fun playerListener(self: ExoPlayer) = object : Player.Listener {
        private fun isFront() = self === front

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            publishPlaying()
            if (isFront()) {
                if (fade != null) {
                    if (isPlaying) back.play() else back.pause()
                }
                persistSnapshot()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!isFront()) {
                cancelFade()
                return
            }
            // Unplayable track: let policy advance past it. A fully dead
            // library walks to the tail and stops on its own.
            cancelFade()
            val deadIndex = if (singleQueue) currentAlbumIndex() else front.currentMediaItemIndex
            PlaybackHub.emitSkipped(queueTitles.getOrNull(deadIndex) ?: "Track")
            PlaybackHub.emitEnded()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (!isFront() || fade != null) return
            val queueIndex = front.currentMediaItemIndex
            val albumIndex = if (singleQueue) currentAlbumIndex() else queueIndex
            frontUri = queueUris.getOrNull(albumIndex)
            PlaybackHub.publishPosition(0L)
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                PlaybackHub.emitTransition(albumIndex)
            }
            frontUri?.let { uri -> resolveReplayGain(uri) { rgFront = it; applyVolumes() } }
            publishFormat()
            prefetchNextArt(albumIndex)
            persistSnapshot()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (isFront()) {
                effectsFront.attach(audioSessionId)
                effectsFront.apply(studio)
                PlaybackHub.publishAudioSession(audioSessionId)
            } else {
                effectsBack.attach(audioSessionId)
                effectsBack.apply(studio)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_ENDED) return
            if (!isFront() && fade != null) {
                finishFade()
            } else if (isFront() && fade == null) {
                PlaybackHub.emitEnded()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (isFront()) publishFormat()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (isFront() && reason == Player.DISCONTINUITY_REASON_SEEK) {
                cancelFade()
            }
        }
    }

    private fun publishPlaying() {
        PlaybackHub.publishPlaying(front.isPlaying || (fade != null && back.isPlaying))
    }

    private fun currentAlbumIndex(): Int {
        return PlaybackOrchestrator.state?.trackIndex ?: 0
    }

    // --- Crossfade ------------------------------------------------------------

    private var pollTicks = 0

    private fun poll() {
        if (front.isPlaying) PlaybackHub.publishPosition(front.currentPosition)
        if (pollTicks % LIKE_TICKS == 0) {
            refreshLikeButton()
            // Stores save themselves on snapshot changes, which Compose only
            // announces while a screen is drawing: in the car with the
            // screen off, nudge it so likes, stats and bookmarks are saved.
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        }
        publishPlaying()
        maybeStartFade()
        tickFade()
        val tick = ++pollTicks
        // Visualizer clock: the taps extrapolate between these reads.
        taps[front]?.updateClock()
        taps[back]?.updateClock()
        publishVizReadout()
        // Position freshness for resume: a kill loses at most this window
        // on top of the event-driven saves.
        if (tick % SNAPSHOT_TICKS == 0 && front.isPlaying) persistSnapshot()
    }

    /** Low-rate copy of the live signal for the Liquid settings readout. */
    private fun publishVizReadout() {
        val tap = taps[front] ?: return
        val now = SystemClock.elapsedRealtime()
        val live = tap.isLive(now)
        PlaybackHub.publishVizActive(live)
        if (live) {
            tap.sample(now)?.let {
                PlaybackHub.publishVizSignal(it)
                PlaybackHub.publishBands(it.bands)
            }
        }
    }

    private fun maybeStartFade() {
        if (fade != null || !front.isPlaying) return
        if (front.repeatMode == Player.REPEAT_MODE_ONE) return
        val duration = front.duration
        if (duration <= 0L) return
        val state = PlaybackOrchestrator.state ?: return
        val target = state.previewNext() ?: return
        // Only an album's own next song flows on; in liked songs or a
        // playlist the next song is another record, so it may crossfade.
        val here = state.album.tracks.getOrNull(state.trackIndex)
        val sameRecord = !com.sonora.nowplaying.QueueIds.isQueue(state.album.id) ||
            (here?.albumId != null && here.albumId == state.album.tracks.getOrNull(target)?.albumId)
        val gaplessBoundary = studio.gapless && !state.shuffle && target == state.trackIndex + 1 && sameRecord
        val fadeMs = AudioStudioConfig.effectiveCrossfadeMs(studio, gaplessBoundary, duration)
        if (fadeMs <= 0L) return
        val remaining = duration - front.currentPosition
        if (remaining > fadeMs || remaining <= 0L) return
        val uri = queueUris.getOrNull(target) ?: return
        fade = FadeRun(target, uri, fadeMs)
        backUri = uri
        back.setMediaItem(buildItem(uri, target))
        artCache[uri]?.let { enrichPlayerItem(back, 0, it) }
        back.seekTo(0L)
        // Silence before the first tick: prepare+play would otherwise
        // blip the incoming track at full volume for up to one poll.
        back.volume = 0f
        back.prepare()
        back.play()
        resolveReplayGain(uri) { gain ->
            rgBack = gain
            applyVolumes()
        }
    }

    private fun tickFade() {
        val run = fade ?: return
        val duration = front.duration
        val remaining = if (duration > 0L) duration - front.currentPosition else 0L
        val t = 1f - (remaining.toFloat() / run.fadeMs.toFloat())
        if (t >= 1f || remaining <= 0L || front.playbackState == Player.STATE_ENDED) {
            finishFade()
            return
        }
        val (outgoing, incoming) = Crossfade.fadeGains(t)
        front.volume = ReplayGain.combinedGain(studio.preampDb, rgFront, outgoing * PlaybackHub.sleepGain.value)
        back.volume = ReplayGain.combinedGain(studio.preampDb, rgBack, incoming * PlaybackHub.sleepGain.value)
    }

    private fun finishFade() {
        val run = fade ?: return
        fade = null
        backUri = null
        val outgoing = front
        val repeatOne = outgoing.repeatMode == Player.REPEAT_MODE_ONE
        front = back
        back = outgoing
        // Hand audio focus to the new audible player: release first so the
        // two never hold it at once.
        back.setAudioAttributes(MUSIC, false)
        front.setAudioAttributes(MUSIC, true)
        val outgoingEffects = effectsFront
        effectsFront = effectsBack
        effectsBack = outgoingEffects
        front.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        back.stop()
        back.volume = 0f
        session.setPlayer(front)
        frontUri = run.targetUri
        rgFront = rgBack
        rgBack = 1f
        applyVolumes()
        PlaybackHub.publishPosition(front.currentPosition)
        PlaybackHub.publishAudioSession(front.audioSessionId)
        VizFeed.active = taps[front]
        PlaybackHub.emitTransition(run.targetIndex)
        publishFormat()
        prefetchNextArt(run.targetIndex)
        persistSnapshot()
    }

    private fun cancelFade() {
        if (fade == null) return
        fade = null
        backUri = null
        back.stop()
        applyVolumes()
        publishPlaying()
    }

    // --- Gains, format, artwork -------------------------------------------------

    private fun applyStudioToPlayers() {
        effectsFront.apply(studio)
        effectsBack.apply(studio)
        // Both players, so a crossfade's incoming song keeps the same speed.
        val params = PlaybackParameters(studio.speed, studio.pitchFactor)
        if (front.playbackParameters != params) front.playbackParameters = params
        if (back.playbackParameters != params) back.playbackParameters = params
    }

    private fun applyVolumes() {
        if (fade == null) {
            front.volume = ReplayGain.combinedGain(studio.preampDb, rgFront, PlaybackHub.sleepGain.value)
            back.volume = 0f
        }
    }

    private fun resolveReplayGain(uri: String, apply: (Float) -> Unit) {
        if (rgCache.containsKey(uri)) {
            apply(ReplayGain.gainFor(rgCache[uri], studio.replayGain))
            return
        }
        scope.launch(Dispatchers.IO) {
            // Own tags first; else Spindle's measurement, or ask for one
            // (it then levels the song from its next play).
            val tags = ReplayGain.readTags(applicationContext.contentResolver, uri)
                ?: com.sonora.studio.LoudnessScan.tagsFor(uri)
            if (tags == null && studio.replayGain != com.sonora.studio.ReplayGainMode.OFF) {
                com.sonora.studio.LoudnessScan.request(uri)
            }
            withContext(Dispatchers.Main.immediate) {
                if (tags == null) {
                    apply(1f)
                    return@withContext
                }
                rgCache[uri] = tags
                while (rgCache.size > RG_CACHE_CAP) {
                    rgCache.remove(rgCache.keys.first())
                }
                apply(ReplayGain.gainFor(tags, studio.replayGain))
            }
        }
    }

    private fun publishFormat() {
        PlaybackHub.publishFormat(audioFormatOf(front))
    }

    private fun audioFormatOf(player: ExoPlayer): TrackFormat? {
        return try {
            val group = player.currentTracks.groups
                .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.length > 0 }
                ?: return null
            val format = group.getTrackFormat(0)
            TrackFormat.describe(
                format.sampleMimeType,
                format.bitrate,
                format.sampleRate,
                format.channelCount,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun buildItem(uri: String, queueIndex: Int): MediaItem {
        val album = albumFor(uri)
        val metadata = MediaMetadata.Builder()
            .setAlbumTitle(album?.title)
            .setAlbumArtist(album?.artist)
            .setTitle(queueTitles.getOrNull(queueIndex)?.ifBlank { null } ?: tr(R.string.unknown_title))
            .setArtist(queueArtists.getOrNull(queueIndex)?.ifBlank { null } ?: tr(R.string.unknown_artist))
            .setDescription(
                // Lock-screen description reads better with album context.
                listOfNotNull(
                    queueArtists.getOrNull(queueIndex)?.ifBlank { null },
                    queueTitles.getOrNull(queueIndex)?.ifBlank { null },
                ).joinToString("  •  ").ifBlank { null },
            )
            .build()
        return MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun enrichItem(queueIndex: Int, art: ByteArray) {
        val position = if (singleQueue) 0 else queueIndex
        if (position >= front.mediaItemCount) return
        enrichPlayerItem(front, position, art)
    }

    private fun enrichPlayerItem(player: ExoPlayer, position: Int, art: ByteArray) {
        try {
            val current = player.getMediaItemAt(position)
            val enriched = current.buildUpon()
                .setMediaMetadata(
                    current.mediaMetadata.buildUpon().setArtworkData(art).build(),
                )
                .build()
            // Replacing the current item resets it to its default start,
            // which silently dropped a pending resume seek (Continue
            // listening always started at 0:00 for files with covers).
            val isCurrent = position == player.currentMediaItemIndex
            val resumeAt = player.currentPosition
            player.replaceMediaItem(position, enriched)
            if (isCurrent && resumeAt > 0L && player.currentPosition != resumeAt) {
                player.seekTo(position, resumeAt)
            }
        } catch (_: Exception) {
            // Art is decorative; playback continues without it.
        }
    }

    private fun artFor(uri: String): ByteArray? {
        artCache[uri]?.let { return it }
        // Embedded art first; else the cover Spindle shows for the album
        // (a folder image or its own drawn cover), so the lock screen is
        // never blank.
        val bytes = embeddedArt(uri) ?: albumArt(uri) ?: return null
        artCache[uri] = bytes
        while (artCache.size > ART_CACHE_CAP) {
            artCache.remove(artCache.keys.first())
        }
        return bytes
    }

    private fun albumArt(uri: String): ByteArray? = runCatching {
        val album = albumFor(uri) ?: return null
        val bitmap = com.sonora.data.ArtworkCache.getOrLoad(applicationContext, album, LOCK_ART_PX)
            .asAndroidBitmap()
        java.io.ByteArrayOutputStream().use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
    }.getOrNull()

    /** The library album a queued file belongs to, also inside mixed queues (liked, playlists). */
    private fun albumFor(uri: String): Album? {
        val library = com.sonora.data.LibraryHolder.albums
        val queue = PlaybackOrchestrator.state?.album
        val track = queue?.tracks?.firstOrNull { it.uri == uri }
        track?.albumId?.let { id -> library?.firstOrNull { it.id == id }?.let { return it } }
        if (queue != null && track != null && !com.sonora.nowplaying.QueueIds.isQueue(queue.id)) return queue
        return library?.firstOrNull { a -> a.tracks.any { it.uri == uri } }
    }

    // --- The heart -----------------------------------------------------------

    private var likeShown: Pair<String, Boolean>? = null

    private fun playingKey(): String? = PlaybackOrchestrator.state?.let {
        com.sonora.nowplaying.LikedStore.keyFor(it.album, it.trackIndex)
    }

    private fun toggleLike() {
        val key = playingKey() ?: return
        com.sonora.nowplaying.LikedStore.toggle(key)
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        refreshLikeButton()
    }

    /** One heart button, filled when the playing song is liked. */
    private fun refreshLikeButton() {
        val key = playingKey() ?: return
        val liked = key in com.sonora.nowplaying.LikedStore.liked
        if (likeShown == key to liked) return
        likeShown = key to liked
        val button = androidx.media3.session.CommandButton.Builder()
            .setDisplayName(tr(if (liked) R.string.unlike_song else R.string.like_song))
            .setIconResId(if (liked) R.drawable.ic_like else R.drawable.ic_like_outline)
            .setSessionCommand(SessionCommand(PlaybackCommands.LIKE, Bundle.EMPTY))
            .build()
        session.setCustomLayout(ImmutableList.of(button))
    }

    private fun embeddedArt(uri: String): ByteArray? {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(applicationContext, android.net.Uri.parse(uri))
            retriever.embeddedPicture
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Best effort.
            }
        }
    }

    private fun prefetchNextArt(fromIndex: Int) {
        val state = PlaybackOrchestrator.state
        val next = (
            if (state != null && (state.shuffle || singleQueue)) {
                state.previewNext()
            } else if (!singleQueue && fromIndex + 1 < queueUris.size) {
                fromIndex + 1
            } else {
                state?.previewNext()
            }
            ) ?: return
        val uri = queueUris.getOrNull(next) ?: return
        // Measure the next song now, so it is levelled when it starts.
        if (studio.replayGain != com.sonora.studio.ReplayGainMode.OFF && com.sonora.studio.LoudnessScan.tagsFor(uri) == null) {
            scope.launch(Dispatchers.IO) {
                if (ReplayGain.readTags(applicationContext.contentResolver, uri) == null) com.sonora.studio.LoudnessScan.request(uri)
            }
        }
        if (artCache.containsKey(uri)) {
            if (!singleQueue && next != currentAlbumIndex()) enrichItem(next, artCache[uri]!!)
            return
        }
        scope.launch(Dispatchers.IO) {
            val bytes = artFor(uri) ?: return@launch
            withContext(Dispatchers.Main.immediate) {
                if (!singleQueue && next != currentAlbumIndex()) enrichItem(next, bytes)
            }
        }
    }
}
