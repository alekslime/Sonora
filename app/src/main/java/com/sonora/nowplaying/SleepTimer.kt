package com.sonora.nowplaying

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.sonora.playback.PlaybackHub
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * App-scoped sleep timer. Playback pauses when the countdown ends (or,
 * in end-of-song mode, when the playing song finishes), no matter which
 * screen is showing, so it is driven from [run] in the app root. With
 * [fadeOut] the music eases down over the last stretch first. Time is
 * measured on the monotonic clock, so changing the wall clock cannot
 * stretch or skip it.
 */
object SleepTimer {
    /** Preset lengths offered in the sleep sheet, in minutes. */
    val presetMinutes: List<Int> = listOf(5, 10, 15, 30, 45, 60)

    /** Fade length before a timed stop, and before the end of a song. */
    const val FADE_MS = 60_000L
    const val SONG_FADE_MS = 12_000L

    /** Monotonic end time; 0 when no countdown is running. */
    var endAtMs by mutableLongStateOf(0L)
        private set

    /** True while waiting for the playing song to end. */
    var endOfSong by mutableStateOf(false)
        private set

    /** True while waiting for the playing album to end. */
    var endOfAlbum by mutableStateOf(false)
        private set

    /** How an end-of-album wait should stop. */
    enum class AlbumStop { NOW, REWIND }

    /**
     * End-of-album rule. Stops [NOW][AlbumStop.NOW] as the album's last
     * song runs out; if playing has already moved on (a new album, or
     * repeat wrapping back to the first song) it stops and rewinds that
     * song ([REWIND][AlbumStop.REWIND]). Pure.
     */
    internal fun albumStop(
        startAlbum: Any?,
        album: Any?,
        wasLast: Boolean,
        songChanged: Boolean,
        isLast: Boolean,
        leftMs: Long?,
    ): AlbumStop? = when {
        album != startAlbum -> AlbumStop.REWIND
        wasLast && songChanged -> AlbumStop.REWIND
        isLast && leftMs != null && leftMs <= 250L -> AlbumStop.NOW
        else -> null
    }

    /** Milliseconds left, refreshed while running. */
    var remainingMs by mutableLongStateOf(0L)
        private set

    /** Ease the music out before stopping (a setting, persisted). */
    var fadeOut by mutableStateOf(true)

    val isActive: Boolean get() = endAtMs > 0L || endOfSong || endOfAlbum

    fun start(minutes: Int) {
        val length = minutes.coerceAtLeast(1) * 60_000L
        endOfSong = false
        endOfAlbum = false
        remainingMs = length
        endAtMs = SystemClock.elapsedRealtime() + length
    }

    fun startEndOfSong() {
        endAtMs = 0L
        remainingMs = 0L
        endOfAlbum = false
        endOfSong = true
    }

    fun startEndOfAlbum() {
        endAtMs = 0L
        remainingMs = 0L
        endOfSong = false
        endOfAlbum = true
    }

    fun cancel() {
        endAtMs = 0L
        endOfSong = false
        endOfAlbum = false
        remainingMs = 0L
    }

    /** Fade level for a stop [left] ms away over a [span] ms fade. */
    internal fun fadeGain(left: Long, span: Long): Float {
        if (left >= span) return 1f
        val t = (left.toFloat() / span).coerceIn(0f, 1f)
        // Squared so it sounds even: loudness falls off faster than gain.
        return t * t
    }

    /**
     * Collects the timer for the life of the app. [songRemainingMs] is
     * the time left in the playing song (null when unknown), [songKey]
     * identifies it; [onExpire] pauses, told whether the song already
     * changed (then the new one should rewind).
     */
    suspend fun run(
        songRemainingMs: () -> Long?,
        songKey: () -> Any?,
        albumKey: () -> Any? = { null },
        lastOfAlbum: () -> Boolean = { true },
        onExpire: (songChanged: Boolean) -> Unit,
    ) {
        snapshotFlow { listOf(endAtMs, endOfSong, fadeOut, endOfAlbum) }.collectLatest { values ->
            val end = values[0] as Long
            val untilSongEnds = values[1] as Boolean
            val fade = values[2] as Boolean
            val untilAlbumEnds = values[3] as Boolean
            try {
                when {
                    untilAlbumEnds -> {
                        val startAlbum = albumKey()
                        var prevSong = songKey()
                        var wasLast = lastOfAlbum()
                        while (true) {
                            val left = songRemainingMs()
                            val song = songKey()
                            val last = lastOfAlbum()
                            remainingMs = left ?: 0L
                            PlaybackHub.sleepGain.value = if (fade && last && left != null) fadeGain(left, SONG_FADE_MS) else 1f
                            when (albumStop(startAlbum, albumKey(), wasLast, song != prevSong, last, left)) {
                                AlbumStop.NOW -> { expire { onExpire(false) }; return@collectLatest }
                                AlbumStop.REWIND -> { expire { onExpire(true) }; return@collectLatest }
                                null -> Unit
                            }
                            prevSong = song
                            wasLast = last
                            delay(100)
                        }
                    }
                    untilSongEnds -> {
                        val startKey = songKey()
                        while (true) {
                            val left = songRemainingMs()
                            remainingMs = left ?: 0L
                            PlaybackHub.sleepGain.value = if (fade && left != null) fadeGain(left, SONG_FADE_MS) else 1f
                            val changed = songKey() != startKey
                            if (changed || (left != null && left <= 250L)) {
                                expire { onExpire(changed) }
                                return@collectLatest
                            }
                            delay(100)
                        }
                    }
                    end > 0L -> while (true) {
                        val left = end - SystemClock.elapsedRealtime()
                        if (left <= 0L) {
                            expire { onExpire(false) }
                            return@collectLatest
                        }
                        remainingMs = left
                        val fading = fade && left < FADE_MS
                        PlaybackHub.sleepGain.value = if (fading) fadeGain(left, FADE_MS) else 1f
                        delay(if (fading) 200L else minOf(1_000L, left - FADE_MS + 1).coerceIn(50L, 1_000L))
                    }
                    else -> PlaybackHub.sleepGain.value = 1f
                }
            } finally {
                // Cancelled, changed or done: the level always comes back.
                if (!isActive) PlaybackHub.sleepGain.value = 1f
            }
        }
    }

    private suspend fun expire(pause: () -> Unit) {
        PlaybackHub.sleepGain.value = if (fadeOut) 0f else 1f
        pause()
        // Restore the level once the pause has landed, so the next play
        // starts at the normal volume; clearing the timer comes last
        // because it restarts this collector.
        delay(400)
        PlaybackHub.sleepGain.value = 1f
        cancel()
    }

    /** "12:05" style countdown for the player chip. */
    fun format(ms: Long): String {
        val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }
}
