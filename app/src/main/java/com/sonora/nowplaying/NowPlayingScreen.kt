package com.sonora.nowplaying

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.sonora.R
import com.sonora.components.ArtBackdrop
import com.sonora.components.GlassSheet
import com.sonora.components.rememberMusicEnergy
import com.sonora.data.Album
import com.sonora.data.rememberAlbumAccent
import com.sonora.i18n.tr
import com.sonora.liquid.LiquidSettingsSheet
import com.sonora.playback.PlaybackHub
import com.sonora.playback.PlaybackOrchestrator
import com.sonora.playback.ServiceEngine
import com.sonora.studio.AudioStudioStore
import kotlinx.coroutines.launch

private data class Persisted(
    val track: Int,
    val position: Long,
    val playing: Boolean,
    val shuffle: Boolean,
    val repeat: RepeatMode,
)

/**
 * Now Playing in the Obsidian glass voice: the artwork washes a blurred
 * full-bleed backdrop, transport sits on frosted-glass circles, and the
 * play control is one solid white disc. Shuffle/repeat live in the
 * options sheet, the queue lists the album, and the heart/add pair
 * share the persisted liked-songs state. Real albums play through the
 * M6 background service via the app-scoped orchestrator, so
 * notification and lock-screen stay in sync; demo albums simulate
 * playback with a screen-local state ticker.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    album: Album,
    startTrackIndex: Int,
    autoplay: Boolean,
    onBack: () -> Unit,
    onOpenLiquid: () -> Unit,
    onOpenStudio: () -> Unit,
    onSession: (NowPlayingState) -> Unit,
    onOpenDriving: () -> Unit = {},
    modifier: Modifier = Modifier,
    /**
     * Live app-scoped session to adopt (mini-player expand). For demo
     * albums with a matching session the position is kept and no
     * restore runs; otherwise a fresh local state starts the visit.
     */
    adoptSession: NowPlayingState? = null,
    /** Canonical artist per track; virtual queues resolve the library. */
    artistFor: (Int) -> String = { album.artist },
    /** Origin album per track; artwork, backdrop and tint follow it. */
    artAlbumFor: (Int) -> Album = { album },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current

    var persistedTrack by rememberSaveable(album.id, startTrackIndex) { mutableIntStateOf(startTrackIndex) }
    var persistedPosition by rememberSaveable(album.id, startTrackIndex) { mutableLongStateOf(0L) }
    var persistedPlaying by rememberSaveable(album.id, startTrackIndex) { mutableStateOf(autoplay) }
    var persistedShuffle by rememberSaveable(album.id, startTrackIndex) { mutableStateOf(false) }
    var persistedRepeat by rememberSaveable(album.id, startTrackIndex) { mutableStateOf(RepeatMode.OFF) }

    // Real playback joins the orchestrator session (started from Detail,
    // or here after process death); demo keeps screen-local ticker state.
    LaunchedEffect(album.id) {
        if (album.isReal && PlaybackOrchestrator.state?.album?.id != album.id) {
            PlaybackOrchestrator.startAlbum(
                context = context,
                album = album,
                startIndex = persistedTrack,
                positionMs = persistedPosition,
                playing = persistedPlaying,
                shuffle = persistedShuffle,
            )
        }
    }
    val localState = remember(album.id, startTrackIndex) { NowPlayingState(album, startTrackIndex) }
    val orchestrated = PlaybackOrchestrator.state
    val adopted = adoptSession?.takeIf { !album.isReal && it.album.id == album.id }
    val state = if (album.isReal && orchestrated?.album?.id == album.id) {
        orchestrated
    } else {
        adopted ?: localState
    }
    val artAlbum = remember(album.id, state.trackIndex) { artAlbumFor(state.trackIndex) }
    val glassTint = rememberAlbumAccent(artAlbum)
    val engine = remember(album.id) { if (album.isReal) ServiceEngine.get(context) else null }
    // Service stopped alone (swiped away while paused) across a relaunch:
    // restart the session where it stood instead of commanding a ghost.
    val connected = if (engine != null) engine.connected.collectAsState().value else true
    val hadConnection = if (engine != null) engine.hadConnection.collectAsState().value else false
    LaunchedEffect(connected, hadConnection) {
        val current = PlaybackOrchestrator.state
        if (album.isReal && current?.album?.id == album.id && hadConnection && !connected) {
            PlaybackOrchestrator.startAlbum(
                context = context,
                album = album,
                startIndex = current.trackIndex,
                positionMs = current.positionMs,
                playing = current.isPlaying,
                shuffle = current.shuffle,
            )
        }
    }

    LaunchedEffect(state) {
        onSession(state)
        // Fresh demo visits restore the persisted slot; an adopted live
        // session keeps its clock. The demo ticker runs app-scoped so
        // playback survives navigation to the mini-player.
        if (!album.isReal && state === localState) {
            state.restore(
                persistedTrack, persistedPosition, persistedPlaying,
                persistedShuffle, persistedRepeat,
            )
        }
    }
    // Mirrors the session into saved state without reading the clock in
    // composition: a 10 Hz position read here used to recompose the
    // entire player on every tick.
    LaunchedEffect(state) {
        snapshotFlow {
            Persisted(state.trackIndex, state.positionMs, state.isPlaying, state.shuffle, state.repeatMode)
        }.collect {
            persistedTrack = it.track
            persistedPosition = it.position
            persistedPlaying = it.playing
            persistedShuffle = it.shuffle
            persistedRepeat = it.repeat
        }
    }
    // Queue strategy follows shuffle and gapless; startAlbum owns the
    // initial queue, so the first run only records what was applied.
    val studioConfig = AudioStudioStore.config
    val singleQueue = state.shuffle || !studioConfig.gapless
    var appliedSingleQueue by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(singleQueue) {
        if (appliedSingleQueue == null) {
            appliedSingleQueue = singleQueue
        } else if (appliedSingleQueue != singleQueue) {
            appliedSingleQueue = singleQueue
            // The live queue, edits included, not the album as opened.
            val queue = state.album
            engine?.sendQueue(
                queue.tracks.mapNotNull { it.uri },
                queue.tracks.map { it.title },
                queue.tracks.map { it.artist ?: queue.artist },
                state.trackIndex,
                singleQueue,
                state.positionMs,
            )
        }
    }
    LaunchedEffect(state.repeatMode) {
        engine?.sendRepeatOne(state.repeatMode == RepeatMode.ONE)
    }
    // The full Studio snapshot rides to the service, which applies EQ,
    // preamp, ReplayGain and crossfade on its players.
    LaunchedEffect(studioConfig) {
        engine?.sendStudio(studioConfig)
    }
    // Background controls need the notification runtime permission.
    val notifPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(album.id) {
        if (album.isReal && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var liquidSheetOpen by rememberSaveable { mutableStateOf(false) }
    var queueOpen by rememberSaveable { mutableStateOf(false) }
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    var plusOpen by rememberSaveable { mutableStateOf(false) }
    var sleepOpen by rememberSaveable { mutableStateOf(false) }
    var speedOpen by rememberSaveable { mutableStateOf(false) }
    var bookmarksOpen by rememberSaveable { mutableStateOf(false) }
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    val format by PlaybackHub.format.collectAsState()
    val likedKey = remember(state.album, state.trackIndex) {
        LikedStore.keyFor(state.album, state.trackIndex)
    }
    val liked = LikedStore.isLiked(likedKey)

    fun playQueueIndex(index: Int) {
        queueOpen = false
        if (album.isReal) {
            PlaybackOrchestrator.startAlbum(
                context, state.album, index, playing = true, shuffle = state.shuffle,
            )
        } else {
            state.playTrack(index)
        }
    }

    fun shareTrack() {
        val uri = state.track.uri ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, "${state.track.title} — ${state.album.artist}")
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    val coverSwipe = rememberCoverSwipe(
        trackIndex = state.trackIndex,
        canNext = { state.previewNext() != null },
        prevChangesTrack = { state.prevChangesTrack() },
        onNext = { state.next() },
        onPrev = { state.prev() },
    )

    // Drag down anywhere to put the player away, like a card.
    val dismissDrag = remember { Animatable(0f) }
    val dragScope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                // Pulled down, the player becomes a card: it shrinks a
                // touch and rounds its corners as it follows the finger.
                val drag = dismissDrag.value
                translationY = drag
                val p = (drag / size.height).coerceIn(0f, 1f)
                val s = 1f - 0.10f * p
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0.5f, 0f)
                if (drag > 0f) {
                    shape = RoundedCornerShape((p * 6f).coerceAtMost(1f) * 36.dp.toPx())
                    clip = true
                }
            }
            .pointerInput(Unit) {
                val threshold = 140.dp.toPx()
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dismissDrag.value > threshold) {
                            onBack()
                        } else {
                            dragScope.launch { dismissDrag.animateTo(0f, spring(dampingRatio = 0.8f)) }
                        }
                    },
                    onDragCancel = { dragScope.launch { dismissDrag.animateTo(0f) } },
                ) { change, dy ->
                    change.consume()
                    dragScope.launch { dismissDrag.snapTo((dismissDrag.value + dy).coerceAtLeast(0f)) }
                }
            }
            .semantics { contentDescription = tr(R.string.now_playing) },
    ) {
        ArtBackdrop(
            album = artAlbum,
            accent = glassTint,
            vivid = true,
            energy = rememberMusicEnergy(state.isPlaying),
        )
        val controls: @Composable (Modifier) -> Unit = { m ->
            PlayerControls(
                state = state,
                format = format,
                liked = liked,
                demo = !album.isReal,
                artistFor = artistFor,
                onToggleLike = { LikedStore.toggle(likedKey) },
                onOpenOptions = { optionsOpen = true },
                onOpenLiquid = onOpenLiquid,
                onOpenQueue = { queueOpen = true },
                onOpenLyrics = { lyricsOpen = true },
                modifier = m,
            )
        }
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ObsidianArtwork(
                        album = artAlbum,
                        onOpenLiquid = onOpenLiquid,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f)
                            .then(coverSwipe),
                        glow = glassTint,
                        playing = state.isPlaying,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .navigationBarsPadding()
                        .padding(end = 28.dp, top = 8.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    controls(Modifier)
                }
            }
        } else {
            // The cover runs edge to edge from the top and melts into its
            // own blur; the controls sit on the lower half over a scrim.
            val heroHeight = minOf(maxWidth * 1.2f, maxHeight * 0.64f)
            PlayerHero(
                album = artAlbum,
                onOpenLiquid = onOpenLiquid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .then(coverSwipe),
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.30f to Color.Transparent,
                            0.62f to Color.Black.copy(alpha = 0.18f),
                            1f to Color.Black.copy(alpha = 0.40f),
                        ),
                    ),
            )
            controls(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = 640.dp)
                    .padding(start = 28.dp, end = 28.dp, bottom = 6.dp),
            )
        }
        PlayerGrabber(
            onBack = onBack,
            onOpenSleep = { sleepOpen = true },
            // Landscape: centred over the cover so it stays clear of the title.
            modifier = if (maxWidth > maxHeight) {
                Modifier.align(Alignment.TopStart).fillMaxWidth(0.5f)
            } else {
                Modifier.align(Alignment.TopCenter)
            },
        )
        if (queueOpen) {
            GlassSheet(tint = glassTint, onDismiss = { queueOpen = false }) {
                QueueSheet(
                    state = state,
                    onPlayTrack = ::playQueueIndex,
                    artistFor = artistFor,
                )
            }
        }
        if (optionsOpen) {
            GlassSheet(tint = glassTint, onDismiss = { optionsOpen = false }) {
                PlayerOptionsSheet(
                    state = state,
                    formatLine = format?.displayLine,
                    artAlbum = artAlbum,
                    artist = artistFor(state.trackIndex),
                    onOpenLiquid = {
                        optionsOpen = false
                        onOpenLiquid()
                    },
                    onOpenLiquidSettings = {
                        optionsOpen = false
                        liquidSheetOpen = true
                    },
                    onOpenPlus = {
                        optionsOpen = false
                        plusOpen = true
                    },
                    onShareTrack = ::shareTrack,
                    onOpenSleep = {
                        optionsOpen = false
                        sleepOpen = true
                    },
                    onOpenSpeed = {
                        optionsOpen = false
                        speedOpen = true
                    },
                    onOpenStudio = {
                        optionsOpen = false
                        onOpenStudio()
                    },
                    onOpenDriving = {
                        optionsOpen = false
                        onOpenDriving()
                    },
                    onOpenBookmarks = {
                        optionsOpen = false
                        bookmarksOpen = true
                    },
                )
            }
        }
        if (plusOpen) {
            GlassSheet(tint = glassTint, onDismiss = { plusOpen = false }) {
                PlusSheet(
                    trackKey = likedKey,
                    isLiked = liked,
                    onToggleLike = { LikedStore.toggle(likedKey) },
                )
            }
        }
        if (speedOpen) {
            GlassSheet(tint = glassTint, onDismiss = { speedOpen = false }) {
                SpeedSheet()
            }
        }
        if (bookmarksOpen) {
            GlassSheet(tint = glassTint, onDismiss = { bookmarksOpen = false }) {
                SongBookmarksSheet(
                    key = LikedStore.keyFor(state.album, state.trackIndex),
                    onSeek = {
                        state.seekTo(it)
                        if (!state.isPlaying) state.play()
                        bookmarksOpen = false
                    },
                )
            }
        }
        if (sleepOpen) {
            GlassSheet(tint = glassTint, onDismiss = { sleepOpen = false }) {
                SleepSheet(onDone = { sleepOpen = false })
            }
        }
        if (liquidSheetOpen) {
            GlassSheet(tint = glassTint, onDismiss = { liquidSheetOpen = false }) {
                LiquidSettingsSheet()
            }
        }
        if (lyricsOpen) {
            LyricsView(
                album = state.album,
                trackIndex = state.trackIndex,
                artAlbum = artAlbum,
                artist = artistFor(state.trackIndex),
                accent = glassTint,
                positionMs = { (state.positionMs - com.sonora.playback.VinylPlan.behindMs).coerceAtLeast(0L) },
                isPlaying = { state.isPlaying },
                onSeek = { state.seekTo(it) },
                onDismiss = { lyricsOpen = false },
            )
        }
    }
}
