package com.sonora.auto

/**
 * When a chosen car or speaker connects, should Spindle start playing?
 * Only when music is not already playing, the sound actually goes out
 * over Bluetooth (not the phone speaker: a car that connects for calls
 * only must stay silent), and it has not just started for the same
 * connection, since Android can report one connection more than once.
 */
object CarStartPolicy {
    const val SETTLE_MS = 12_000L
    const val REPEAT_GUARD_MS = 60_000L

    fun shouldStart(playing: Boolean, bluetoothOutput: Boolean, nowMs: Long, lastStartMs: Long?): Boolean {
        if (playing || !bluetoothOutput) return false
        return lastStartMs == null || nowMs - lastStartMs >= REPEAT_GUARD_MS
    }
}
