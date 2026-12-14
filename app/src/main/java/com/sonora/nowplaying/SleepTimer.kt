package com.sonora.nowplaying

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * App-scoped sleep timer. Playback pauses when the countdown ends, no
 * matter which screen is showing, so it is driven from [run] in the app
 * root rather than from the player screen. Time is measured on the
 * monotonic clock, so changing the wall clock cannot stretch or skip it.
 */
object SleepTimer {
    /** Preset lengths offered in the player's sleep sheet, in minutes. */
    val presetMinutes: List<Int> = listOf(5, 10, 15, 30, 45, 60)

    /** Monotonic end time; 0 when no timer is running. */
    var endAtMs by mutableLongStateOf(0L)
        private set

    /** Milliseconds left, refreshed about once a second while running. */
    var remainingMs by mutableLongStateOf(0L)
        private set

    val isActive: Boolean get() = endAtMs > 0L

    fun start(minutes: Int) {
        val length = minutes.coerceAtLeast(1) * 60_000L
        remainingMs = length
        endAtMs = SystemClock.elapsedRealtime() + length
    }

    fun cancel() {
        endAtMs = 0L
        remainingMs = 0L
    }

    /** Collects the timer for the life of the app; [onExpire] pauses playback. */
    suspend fun run(onExpire: () -> Unit) {
        snapshotFlow { endAtMs }.collectLatest { end ->
            if (end == 0L) return@collectLatest
            while (true) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0L) {
                    cancel()
                    onExpire()
                    return@collectLatest
                }
                remainingMs = left
                delay(minOf(1_000L, left))
            }
        }
    }

    /** "12:05" style countdown for the player chip. */
    fun format(ms: Long): String {
        val totalSeconds = ((ms + 999L) / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }
}
