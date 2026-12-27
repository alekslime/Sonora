package com.sonora.nowplaying

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import com.sonora.data.Track
import kotlinx.coroutines.delay

/** Repeat behavior for end-of-track advance. */
enum class RepeatMode { OFF, ALL, ONE }

/**
 * Commands [NowPlayingState] forwards to the real engine. The state machine
 * stays the single owner of transport policy (shuffle picks, repeat wraps,
 * prev threshold); the engine only renders audio.
 */
interface EngineHandle {
    /** Cues [index] at [uri] and starts it from the top. */
    fun enginePlay(index: Int, uri: String)
    fun engineResume()
    fun enginePause()
    fun engineSeekTo(positionMs: Long)

    /**
     * The queue changed under the playing track (play next, add,
     * reorder, remove). [album] is the whole new queue and [index] the
     * playing track's new position; the engine must keep that track
     * playing untouched.
     */
    fun engineQueueChanged(album: Album, index: Int) {}
}

/**
 * Playback state with real transport semantics — play, pause, seek,
 * next/previous with end-of-track advance, shuffle and repeat. The state
 * machine owns all policy; when [engine] is attached (M5 real albums) every
 * decision also forwards to the engine, which renders audio and reports
 * back through [syncTrack], [syncPlayback] and [onPlaylistEnded]. With no
 * engine (demo albums) the ticker simulates the clock instead.
 */
@Stable
class NowPlayingState(album: Album, startTrackIndex: Int) {
    /**
     * The playing queue. Starts as the album (or virtual queue) that was
     * played and changes with queue edits; the id never changes, so
     * screens keyed on it keep their session.
     */
    var album: Album by mutableStateOf(album)
        private set

    /**
     * Stable identity per queue slot, parallel to [album]'s tracks, so
     * lists can key rows through reorders and duplicates.
     */
    var entryIds: List<Int> by mutableStateOf(List(album.tracks.size) { it })
        private set
    private var nextEntryId = album.tracks.size

    /**
     * Songs queued with play next / add to queue, sitting right after
     * the current track. They play in order even when shuffling; once
     * they've played, shuffle picks resume.
     */
    var upNext by mutableIntStateOf(0)
        private set

    var trackIndex by mutableIntStateOf(startTrackIndex.coerceIn(album.tracks.indices))
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(RepeatMode.OFF)
        private set

    /** Platform audio session of the attached engine; 0 when unattached. */
    var audioSessionId by mutableIntStateOf(0)

    /** Real engine for [com.sonora.data.Album.isReal]; null for demo. */
    var engine: EngineHandle? = null

    val track get() = album.tracks[trackIndex]
    val durationMs: Long get() = track.durationMs
    val fraction: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)

    fun play() {
        if (positionMs >= durationMs) positionMs = 0L
        isPlaying = true
        engine?.engineResume()
    }

    fun pause() {
        isPlaying = false
        engine?.enginePause()
    }

    fun toggle() = if (isPlaying) pause() else play()

    fun toggleShuffle() {
        shuffle = !shuffle
        resetShuffle()
    }

    /** Shuffle off, by song, or by album (whole albums in a random order). */
    fun setShuffleMode(on: Boolean, byAlbum: Boolean) {
        shuffle = on
        shuffleAlbums = byAlbum
        resetShuffle()
    }

    // --- Shuffle order ---------------------------------------------------
    //
    // Planned, not rolled per skip: every song once before any repeats,
    // artists kept apart, liked songs sooner (see ShufflePlan). Tracked by
    // entry id, so queue edits never confuse it. Previous walks back
    // through what was actually heard.

    /** Album shuffle instead of song shuffle; only read while [shuffle] is on. */
    var shuffleAlbums by mutableStateOf(false)
        private set
    private val shufflePlan = ArrayDeque<Int>()
    private val shuffleHistory = ArrayList<Int>()

    private fun resetShuffle() {
        shufflePlan.clear()
        shuffleHistory.clear()
    }

    private fun shuffleItems(): List<ShufflePlan.Item> = album.tracks.mapIndexed { i, t ->
        ShufflePlan.Item(
            id = entryIds[i],
            artist = t.artist ?: album.artist,
            album = t.albumId ?: album.id,
            liked = LikedStore.isLiked(LikedStore.keyFor(album, i)),
        )
    }

    /** The next shuffled index; [take] commits it. Null with nothing else to play. */
    private fun shuffleNext(take: Boolean): Int? {
        if (album.tracks.size <= 1) return null
        val current = entryIds.getOrNull(trackIndex)
        var refilled = false
        while (true) {
            if (shufflePlan.isEmpty()) {
                if (refilled) return null
                refilled = true
                val items = shuffleItems()
                shufflePlan.addAll(if (shuffleAlbums) ShufflePlan.albums(items, current) else ShufflePlan.songs(items, current))
            }
            val id = shufflePlan.first()
            val index = entryIds.indexOf(id)
            // Gone from the queue, or the song playing now: skip it.
            if (index < 0 || id == current) {
                shufflePlan.removeFirst()
                continue
            }
            if (take) shufflePlan.removeFirst()
            return index
        }
    }

    private fun rememberHeard() {
        entryIds.getOrNull(trackIndex)?.let { shuffleHistory += it }
        if (shuffleHistory.size > MAX_SHUFFLE_HISTORY) shuffleHistory.removeAt(0)
    }

    fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    fun seekTo(position: Long) {
        positionMs = position.coerceIn(0L, durationMs)
        engine?.engineSeekTo(positionMs)
    }

    fun next() {
        if (upNext > 0 && trackIndex < album.tracks.lastIndex) {
            upNext -= 1
            trackIndex += 1
            positionMs = 0L
            forwardPlay()
        } else if (shuffle && album.tracks.size > 1) {
            val pick = shuffleNext(take = true) ?: return
            rememberHeard()
            trackIndex = pick
            positionMs = 0L
            forwardPlay()
        } else if (trackIndex < album.tracks.lastIndex) {
            trackIndex += 1
            positionMs = 0L
            forwardPlay()
        } else if (repeatMode == RepeatMode.ALL) {
            trackIndex = 0
            positionMs = 0L
            forwardPlay()
        } else {
            positionMs = durationMs
            isPlaying = false
            engine?.enginePause()
            engine?.engineSeekTo(durationMs)
        }
    }

    /**
     * True when [prev] would move to the previous track; false when it
     * would only restart the current one (past the threshold, or first track).
     */
    fun prevChangesTrack(): Boolean {
        if (positionMs > RESTART_THRESHOLD_MS) return false
        if (shuffle && shuffleHistory.any { it in entryIds }) return true
        return trackIndex > 0
    }

    fun prev() {
        if (prevChangesTrack()) {
            if (shuffle && shuffleHistory.isNotEmpty()) {
                // Back to the song heard before, and this one comes up next again.
                var back = -1
                while (back < 0 && shuffleHistory.isNotEmpty()) back = entryIds.indexOf(shuffleHistory.removeAt(shuffleHistory.lastIndex))
                if (back >= 0) {
                    entryIds.getOrNull(trackIndex)?.let { shufflePlan.addFirst(it) }
                    trackIndex = back
                } else if (trackIndex > 0) {
                    trackIndex -= 1
                }
            } else {
                trackIndex -= 1
            }
        }
        positionMs = 0L
        forwardPlay()
    }

    /**
     * Jumps to an arbitrary track (queue sheet) and plays it from the
     * top. Out-of-range indices are ignored, leaving state untouched.
     */
    fun playTrack(index: Int) {
        if (index !in album.tracks.indices) return
        // A jump leaves the queued block behind: it plays as ordinary queue.
        upNext = 0
        if (shuffle && index != trackIndex) {
            rememberHeard()
            shufflePlan.remove(entryIds[index])
        }
        trackIndex = index
        positionMs = 0L
        isPlaying = true
        forwardPlay()
    }

    /** Cues the current track on the engine; no-op without engine or URI. */
    private fun forwardPlay() {
        val uri = track.uri ?: return
        engine?.enginePlay(trackIndex, uri)
    }

    /** Mirrors an engine-reported natural (gapless) transition. */
    fun syncTrack(index: Int) {
        if (engine == null || index !in album.tracks.indices) return
        if (upNext > 0 && index == trackIndex + 1) upNext -= 1
        if (shuffle && index != trackIndex) {
            // A crossfade or gapless advance landed on the planned song.
            rememberHeard()
            if (shufflePlan.firstOrNull() == entryIds.getOrNull(index)) shufflePlan.removeFirst()
        }
        trackIndex = index
        positionMs = 0L
    }

    /** Mirrors engine position/play flags from the poll loop. */
    fun syncPlayback(position: Long, playing: Boolean) {
        if (engine == null) return
        positionMs = position.coerceIn(0L, durationMs)
        isPlaying = playing && positionMs < durationMs
    }

    /** Natural playlist end: same policy as running past the last track. */
    fun onPlaylistEnded() {
        if (engine == null) return
        next()
    }

    /**
     * Previews the M6 crossfade target without advancing: the same pick
     * [next] would make, or null when playback would stop. The shuffle
     * pick commits when the fade starts, so a cancelled fade simply
     * discards it.
     */
    fun previewNext(): Int? {
        if (upNext > 0 && trackIndex < album.tracks.lastIndex) return trackIndex + 1
        if (shuffle && album.tracks.size > 1) return shuffleNext(take = false)
        if (trackIndex < album.tracks.lastIndex) return trackIndex + 1
        if (repeatMode == RepeatMode.ALL) return 0
        return null
    }

    // --- Queue editing --------------------------------------------------

    /**
     * Plays [track] right after the current one, ahead of anything queued
     * before it. [track] should carry its originKey and artist (see
     * [queueTrack]) so hearts and art resolve.
     */
    fun playNext(track: Track) {
        insert(trackIndex + 1, track)
        upNext += 1
    }

    /** Queues [track] after the current song and anything already queued. */
    fun addToQueue(track: Track) {
        insert(trackIndex + 1 + upNext, track)
        upNext += 1
    }

    /**
     * Moves the song at [from] to [to] (indices into the queue as it is
     * now). The playing song can move too; it keeps playing.
     */
    fun moveTrack(from: Int, to: Int) {
        val tracks = album.tracks
        if (from !in tracks.indices || to !in tracks.indices || from == to) return
        val stamped = stamp()
        val list = stamped.toMutableList()
        val ids = entryIds.toMutableList()
        list.add(to, list.removeAt(from))
        ids.add(to, ids.removeAt(from))
        val current = trackIndex
        val newCurrent = when {
            from == current -> to
            from < current && to >= current -> current - 1
            from > current && to <= current -> current + 1
            else -> current
        }
        // The queued block is tracked by entry id: a song dropped inside
        // (or right after) it joins, one dragged out leaves, and the block
        // is whatever run of queued songs now follows the playing one.
        if (from == current) {
            upNext = 0
        } else {
            val queued = entryIds.subList(current + 1, current + 1 + upNext).toMutableSet()
            val moved = entryIds[from]
            val joins = to > newCurrent && to <= newCurrent + queued.size + (if (moved in queued) 0 else 1)
            if (joins) queued += moved else queued -= moved
            var run = 0
            while (newCurrent + 1 + run <= ids.lastIndex && ids[newCurrent + 1 + run] in queued) run++
            upNext = run
        }
        commit(list, ids, newCurrent)
    }

    /** Removes the song at [index]; the playing song can't be removed. */
    fun removeTrack(index: Int) {
        if (index !in album.tracks.indices || index == trackIndex || album.tracks.size <= 1) return
        val list = stamp().toMutableList()
        val ids = entryIds.toMutableList()
        list.removeAt(index)
        ids.removeAt(index)
        if (index in (trackIndex + 1)..(trackIndex + upNext)) upNext -= 1
        val newCurrent = if (index < trackIndex) trackIndex - 1 else trackIndex
        commit(list, ids, newCurrent)
    }

    private fun insert(at: Int, track: Track) {
        val list = stamp().toMutableList()
        val ids = entryIds.toMutableList()
        val slot = at.coerceIn(0, list.size)
        list.add(slot, track)
        ids.add(slot, nextEntryId++)
        commit(list, ids, trackIndex)
    }

    /**
     * The queue's tracks with their canonical key and artist pinned, so
     * they keep resolving (hearts, art, artist line) once they no longer
     * sit at their album position.
     */
    private fun stamp(): List<Track> = album.tracks.mapIndexed { i, t ->
        if (t.originKey != null && t.artist != null) {
            t
        } else {
            t.copy(
                originKey = t.originKey ?: LikedStore.keyFor(album, i),
                artist = t.artist ?: album.artist,
            )
        }
    }

    private fun commit(tracks: List<Track>, ids: List<Int>, current: Int) {
        album = album.copy(tracks = tracks)
        entryIds = ids
        trackIndex = current.coerceIn(tracks.indices)
        engine?.engineQueueChanged(album, trackIndex)
    }

    /** Restore a persisted position (rotation / process death). */
    fun restore(
        track: Int,
        position: Long,
        playing: Boolean,
        shuffleOn: Boolean = false,
        repeat: RepeatMode = RepeatMode.OFF,
    ) {
        trackIndex = track.coerceIn(album.tracks.indices)
        positionMs = position.coerceIn(0L, durationMs)
        isPlaying = playing && positionMs < durationMs
        shuffle = shuffleOn
        repeatMode = repeat
        resetShuffle()
    }

    /** Advance the clock; called by [ticker], rolls over at track end. */
    fun advanceBy(elapsedMs: Long) {
        if (!isPlaying || elapsedMs <= 0L) return
        if (positionMs + elapsedMs < durationMs) {
            positionMs += elapsedMs
        } else if (repeatMode == RepeatMode.ONE) {
            positionMs = 0L
        } else {
            next()
        }
    }

    suspend fun ticker() {
        while (true) {
            delay(TICK_MS)
            advanceBy(TICK_MS)
        }
    }

    companion object {
        const val TICK_MS = 100L
        const val RESTART_THRESHOLD_MS = 3000L
        const val MAX_SHUFFLE_HISTORY = 200
    }
}

/**
 * A queue-ready copy of [album]'s track [trackIndex]: canonical key and
 * artist pinned, for [NowPlayingState.playNext] and
 * [NowPlayingState.addToQueue].
 */
fun queueTrack(album: Album, trackIndex: Int): Track {
    val track = album.tracks[trackIndex]
    return track.copy(
        originKey = track.originKey ?: LikedStore.keyFor(album, trackIndex),
        artist = track.artist ?: album.artist,
    )
}
