package com.sonora.playback

import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.sonora.auto.AutoBrowser
import com.sonora.auto.AutoSource
import com.sonora.auto.AutoTree
import com.sonora.auto.VoicePlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the session asks of the playback service. */
internal interface SessionCommandHandler {
    fun cue(args: Bundle)
    fun queue(args: Bundle)
    fun queueEdit(uris: List<String>, titles: List<String>, artists: List<String>, index: Int)
    fun studio(args: Bundle)
    fun repeatOne(enabled: Boolean)
    fun toggleLike()
    fun resumeLast()
}

/**
 * The media session's side of playback: who may do what, lock-screen and
 * notification buttons, and browsing, search and voice from the car.
 */
@OptIn(UnstableApi::class)
internal class SessionCallback(
    private val context: Context,
    private val scope: CoroutineScope,
    private val commands: SessionCommandHandler,
) : MediaLibrarySession.Callback {

    private val auto by lazy { AutoBrowser(context) }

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
                if (controller.packageName == context.packageName) {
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
            PlaybackCommands.CUE -> commands.cue(args)
            PlaybackCommands.QUEUE -> commands.queue(args)
            PlaybackCommands.QUEUE_EDIT -> commands.queueEdit(
                uris = args.getStringArrayList(PlaybackCommands.EXTRA_URIS)?.toList().orEmpty(),
                titles = args.getStringArrayList(PlaybackCommands.EXTRA_TITLES)?.toList().orEmpty(),
                artists = args.getStringArrayList(PlaybackCommands.EXTRA_ARTISTS)?.toList().orEmpty(),
                index = args.getInt(PlaybackCommands.EXTRA_INDEX),
            )
            PlaybackCommands.STUDIO -> commands.studio(args)
            PlaybackCommands.LIKE -> commands.toggleLike()
            PlaybackCommands.REPEAT_ONE -> commands.repeatOne(args.getBoolean(PlaybackCommands.EXTRA_ENABLED))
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
                    VoicePlay.play(context, VoicePlay.request(query, hints))
                } else {
                    AutoTree.resolve(item.mediaId, auto.source())?.let { VoicePlay.start(context, it) }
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
        commands.resumeLast()
        return Futures.immediateFailedFuture(UnsupportedOperationException("Resumed through Spindle's queue"))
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
}
