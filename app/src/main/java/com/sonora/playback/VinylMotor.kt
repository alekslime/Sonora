package com.sonora.playback

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * A turntable's motor for decoded sound: a song spins up to speed when
 * the record starts and slows to a stop, pitch falling, when it ends.
 *
 * As many frames come out as go in, so the player's clock, the seek bar
 * and the lyrics never notice. Slowing down means falling behind the
 * incoming audio ([lag]); a stop uses the silence after the song for
 * that, and only eats into the song when there is none. Spinning up
 * leaves the song [SPIN_LOSS_SECS] behind until it ends. Pure; one thread.
 */
class VinylMotor(private val rate: Int, private val channels: Int) {

    private enum class State { PLAYING, SPIN_UP, BRAKING, STOPPED }

    private var state = State.PLAYING

    /** Frames the sound heard is behind the sound coming in. */
    private var lag = 0.0
    private var step = 0L
    private var steps = 1L

    private val spinFrames = (SPIN_SECS * rate).toLong()
    private val brakeFrames = (BRAKE_SECS * rate).toLong()

    /** The last stretch of input, allocated when first needed. */
    private var ring = FloatArray(0)
    private val ringFrames = ((SPIN_LOSS_SECS + BRAKE_SECS) * rate).toInt() + 8
    private var written = 0L

    /** A new song (or a new spot in one) begins; [spinUp] when the record starts with it. */
    fun start(spinUp: Boolean) {
        if (spinUp) {
            lag = 0.0
            written = 0L
            begin(State.SPIN_UP, spinFrames)
        } else if (state == State.BRAKING || state == State.STOPPED) {
            lag = 0.0
            written = 0L
            state = State.PLAYING
        }
    }

    /** Forgets everything, as after a seek. */
    fun reset() {
        state = State.PLAYING
        lag = 0.0
        written = 0L
    }

    /** Whether frames [at] until [at]+[frames] of the song need [process]; if not, play them untouched. */
    fun needed(at: Long, frames: Int, end: Long?, audibleEnd: Long?): Boolean =
        state != State.PLAYING || lag > 0.0 || (end != null && at + frames > brakeAt(end, audibleEnd))

    /**
     * Works on interleaved [data] in place. [at] is its place in the song;
     * [end] is where the song ends if the record stops with it, else
     * null; [audibleEnd] is where its sound dies away, if known.
     */
    fun process(data: FloatArray, frames: Int, at: Long, end: Long?, audibleEnd: Long?) {
        if (ring.isEmpty()) ring = FloatArray(ringFrames * channels)
        if (state == State.PLAYING && lag == 0.0) written = 0L
        val brakeAt = if (end != null) brakeAt(end, audibleEnd) else Long.MAX_VALUE
        val lastCall = if (end != null) (minOf(audibleEnd ?: end, end) + lag - brakeFrames * BRAKE_SHARE / 2).toLong() else 0L
        for (i in 0 until frames) {
            val pos = at + i
            val slot = (written % ringFrames).toInt() * channels
            for (c in 0 until channels) ring[slot + c] = data[i * channels + c]
            written++
            // Joined too late (a seek into the last moment): let it just end.
            if (state == State.PLAYING && pos >= brakeAt && pos <= lastCall) {
                begin(State.BRAKING, minOf(brakeFrames, end!! - pos))
            }
            // The stated length was wrong and the song goes on: so does the record.
            if (state == State.STOPPED && end != null && pos > end + rate) start(spinUp = true).also { written = 1L }
            val speed = speed()
            lag += 1.0 - speed
            if (state == State.STOPPED) {
                for (c in 0 until channels) data[i * channels + c] = 0f
                continue
            }
            val gain = if (speed >= 1.0) 1f else sqrt(speed).toFloat()
            read(data, i * channels, gain)
            advance()
        }
    }

    private fun begin(next: State, length: Long) {
        state = next
        step = 0L
        steps = length.coerceAtLeast(1L)
    }

    private fun advance() {
        if (state != State.SPIN_UP && state != State.BRAKING) return
        if (++step < steps) return
        if (state == State.SPIN_UP) {
            // A whole number of frames behind copies the sound exactly.
            lag = lag.roundToLong().toDouble()
            state = State.PLAYING
        } else {
            state = State.STOPPED
        }
    }

    private fun speed(): Double {
        val t = step.toDouble() / steps
        return when (state) {
            State.PLAYING -> 1.0
            State.SPIN_UP -> 1.0 - (1.0 - t) * (1.0 - t)
            State.BRAKING -> (1.0 - t).pow(BRAKE_CURVE)
            State.STOPPED -> 0.0
        }
    }

    /** The frame [lag] behind the newest, between two frames where it falls between them. */
    private fun read(out: FloatArray, offset: Int, gain: Float) {
        val oldest = maxOf(0L, written - ringFrames)
        val place = (written - 1 - lag).coerceAtLeast(oldest.toDouble())
        val first = place.toLong()
        val part = (place - first).toFloat()
        val a = (first % ringFrames).toInt() * channels
        val b = (minOf(first + 1, written - 1) % ringFrames).toInt() * channels
        for (c in 0 until channels) out[offset + c] = (ring[a + c] * (1f - part) + ring[b + c] * part) * gain
    }

    /** Where to let go, so that the record stands still just as the sound runs out. */
    private fun brakeAt(end: Long, audibleEnd: Long?): Long =
        minOf((minOf(audibleEnd ?: end, end) + lag - brakeFrames * BRAKE_SHARE).toLong(), end - brakeFrames)

    companion object {
        const val SPIN_SECS = 0.9
        const val BRAKE_SECS = 1.8
        const val SPIN_LOSS_SECS = SPIN_SECS / 3
        private const val BRAKE_CURVE = 1.3

        /** Part of a stop's length that the song still moves on by. */
        const val BRAKE_SHARE = 1.0 / (BRAKE_CURVE + 1.0)
    }
}
