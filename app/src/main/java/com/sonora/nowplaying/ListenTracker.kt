package com.sonora.nowplaying

/**
 * Real listening time. Counts clock time only while audio is playing:
 * not the song's length, not jumps from seeking, not paused time. A song
 * counts as played once it has been heard for half its length or
 * [PLAY_AFTER_MS], whichever comes first, and only once per start.
 *
 * Time is handed out in slices ([onListen]) at most every [FLUSH_EVERY_MS]
 * and whenever playback pauses or the song changes, so stats are saved
 * often without writing on every frame. Pure: the clock is injected.
 */
class ListenTracker(
    private val clock: () -> Long,
    private val onListen: (artist: String, key: String, ms: Long) -> Unit,
    private val onPlay: (artist: String, key: String) -> Unit,
) {
    private var key: String? = null
    private var artist = ""
    private var threshold = PLAY_AFTER_MS
    private var heard = 0L
    private var pending = 0L
    private var counted = false
    private var playing = false
    private var mark = 0L

    /** A new song started (or the same one started again). */
    fun start(key: String, artist: String, durationMs: Long) {
        accrue()
        flush()
        this.key = key
        this.artist = artist
        threshold = if (durationMs > 0L) minOf(PLAY_AFTER_MS, durationMs / 2) else PLAY_AFTER_MS
        heard = 0L
        counted = false
        mark = clock()
    }

    fun setPlaying(now: Boolean) {
        accrue()
        playing = now
        if (!now) flush()
    }

    /** Call regularly while playing (each position update). */
    fun tick() {
        accrue()
        if (pending >= FLUSH_EVERY_MS) flush()
    }

    /** Playback ended or the session went away. */
    fun stop() {
        accrue()
        flush()
        key = null
        playing = false
    }

    private fun accrue() {
        val now = clock()
        val k = key
        if (playing && k != null) {
            // A long gap means the process slept, not that music played.
            val slice = (now - mark).coerceIn(0L, MAX_GAP_MS)
            heard += slice
            pending += slice
            if (!counted && heard >= threshold) {
                counted = true
                onPlay(artist, k)
            }
        }
        mark = now
    }

    private fun flush() {
        val k = key ?: return
        if (pending > 0L) onListen(artist, k, pending)
        pending = 0L
    }

    companion object {
        const val PLAY_AFTER_MS = 30_000L
        const val FLUSH_EVERY_MS = 15_000L
        const val MAX_GAP_MS = 5_000L
    }
}
