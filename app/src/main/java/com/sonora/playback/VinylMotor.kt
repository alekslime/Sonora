package com.sonora.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A turntable and a DJ's hand for decoded sound. A song starts with a
 * short scratch of its first note and spins up to speed; it ends with the
 * record pulled back and forth twice, then slowing to a stop, pitch
 * falling. [crackle] adds the needle's noise around both.
 *
 * As many frames come out as go in, so the player's clock, the seek bar
 * and the lyrics never notice. Slowing down means falling behind the
 * incoming audio ([lag]); a stop uses the silence after the song for
 * that, and only eats into the song when there is none. Most songs open
 * with a moment of silence, so spinning up waits for the first sound; it
 * leaves the song [START_LOSS_SECS] behind until it ends. Pure; one thread.
 */
class VinylMotor(private val rate: Int, private val channels: Int) {

    private enum class State { PLAYING, WAITING, CHIRP, SPIN_UP, SCRATCH, BRAKING, STOPPED }

    private var state = State.PLAYING

    /** Frames the sound heard is behind the sound coming in. */
    private var lag = 0.0
    private var step = 0L
    private var steps = 1L

    /** Pops and surface noise while the record starts and stops. */
    var crackle = false
    private val needle = NeedleNoise(rate)

    private val chirpFrames = (CHIRP_SECS * rate).toLong()
    private val scratchFrames = (SCRATCH_SECS * rate).toLong()
    private val spinFrames = (SPIN_SECS * rate).toLong()
    private val brakeFrames = (BRAKE_SECS * rate).toLong()

    /** The last stretch of input, allocated when first needed. */
    private var ring = FloatArray(0)
    private val ringFrames = ((START_LOSS_SECS + 2 * SCRATCH_SECS + BRAKE_SECS) * rate).toInt() + 8
    private var written = 0L

    /** A new song (or a new spot in one) begins; [spinUp] when the record starts with it. */
    fun start(spinUp: Boolean) {
        if (spinUp) {
            lag = 0.0
            written = 0L
            begin(State.WAITING, (MAX_WAIT_SECS * rate).toLong())
        } else if (state == State.SCRATCH || state == State.BRAKING || state == State.STOPPED) {
            lag = 0.0
            written = 0L
            state = State.PLAYING
        }
    }

    /** How far the sound heard is behind the player's clock. */
    val behindMs: Long get() = if (state == State.PLAYING) (lag * 1000 / rate).toLong() else 0L

    /** Forgets everything, as after a seek. */
    fun reset() {
        state = State.PLAYING
        lag = 0.0
        written = 0L
        needle.stop()
    }

    /** Whether frames [at] until [at]+[frames] of the song need [process]; if not, play them untouched. */
    fun needed(at: Long, frames: Int, end: Long?, audibleEnd: Long?): Boolean =
        state != State.PLAYING || lag > 0.0 || needle.heard || (end != null && at + frames > brakeAt(end, audibleEnd))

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
            if (state == State.WAITING) {
                if (!isSound(data, i)) {
                    if (++step >= steps) state = State.PLAYING
                    addNoise(data, i * channels, 1.0)
                    continue
                }
                begin(State.CHIRP, chirpFrames)
            }
            val slot = (written % ringFrames).toInt() * channels
            for (c in 0 until channels) ring[slot + c] = data[i * channels + c]
            written++
            // Joined too late (a seek into the last moment): let it just end.
            if (state == State.PLAYING && pos >= brakeAt && pos <= lastCall) {
                val left = end!! - pos
                if (left >= scratchFrames + brakeFrames / 2) begin(State.SCRATCH, scratchFrames) else begin(State.BRAKING, minOf(brakeFrames, left))
            }
            // The stated length was wrong and the song goes on: so does the record.
            if (state == State.STOPPED && end != null && pos > end + rate) {
                begin(State.SPIN_UP, spinFrames)
                lag = 0.0
            }
            val speed = speed()
            lag += 1.0 - speed
            if (state == State.STOPPED) {
                for (c in 0 until channels) data[i * channels + c] = 0f
                addNoise(data, i * channels, 0.0)
                continue
            }
            val gain = when (state) {
                // Loud enough from the first turn for the rising pitch to be heard.
                State.SPIN_UP -> speed.pow(SPIN_GAIN).toFloat()
                State.BRAKING, State.CHIRP, State.SCRATCH -> sqrt(abs(speed)).coerceAtMost(1.0).toFloat()
                else -> 1f
            }
            read(data, i * channels, gain)
            addNoise(data, i * channels, speed)
            advance(end?.let { it - pos } ?: Long.MAX_VALUE)
        }
    }

    private fun addNoise(data: FloatArray, offset: Int, speed: Double) {
        val around = crackle && state != State.PLAYING && state != State.STOPPED
        val noise = needle.next(around, abs(speed).coerceAtMost(1.0).toFloat())
        if (noise != 0f) for (c in 0 until channels) data[offset + c] += noise
    }

    private fun isSound(data: FloatArray, frame: Int): Boolean =
        (0 until channels).any { abs(data[frame * channels + it]) > SOUND }

    private fun begin(next: State, length: Long) {
        state = next
        step = 0L
        steps = length.coerceAtLeast(1L)
    }

    private fun advance(left: Long) {
        if (state == State.PLAYING || ++step < steps) return
        when (state) {
            State.CHIRP -> begin(State.SPIN_UP, spinFrames)
            State.SCRATCH -> begin(State.BRAKING, minOf(brakeFrames, left))
            State.SPIN_UP -> {
                // A whole number of frames behind copies the sound exactly.
                lag = lag.roundToLong().toDouble()
                state = State.PLAYING
            }
            else -> state = State.STOPPED
        }
    }

    private fun speed(): Double {
        val t = step.toDouble() / steps
        return when (state) {
            State.PLAYING, State.WAITING -> 1.0
            // Pushed forward and pulled back to where it was.
            State.CHIRP -> CHIRP_REACH / CHIRP_SECS * PI * sin(2 * PI * t)
            // Twice back and forth, hardest in the middle, leaving and rejoining normal speed.
            State.SCRATCH -> cos(4 * PI * t) * (1.0 + SCRATCH_FORCE * sin(PI * t).pow(2))
            State.SPIN_UP -> 1.0 - (1.0 - t).pow(SPIN_CURVE)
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
        minOf((minOf(audibleEnd ?: end, end) + lag - brakeFrames * BRAKE_SHARE).toLong(), end - brakeFrames - scratchFrames)

    companion object {
        const val SPIN_SECS = 1.2
        private const val SPIN_CURVE = 1.6
        private const val SPIN_GAIN = 0.3

        /** Quieter than this is the silence before a song (-40 dB). */
        private const val SOUND = 0.01f

        /** A song this quiet for this long is a quiet song: leave it be. */
        private const val MAX_WAIT_SECS = 5.0
        const val BRAKE_SECS = 1.6

        const val CHIRP_SECS = 0.4

        /** Seconds of the song's opening that the first scratch runs over. */
        private const val CHIRP_REACH = 0.16
        const val SCRATCH_SECS = 0.7
        private const val SCRATCH_FORCE = 1.2
        const val START_LOSS_SECS = CHIRP_SECS + SPIN_SECS / (SPIN_CURVE + 1.0)
        private const val BRAKE_CURVE = 1.3

        /** Part of a stop's length that the song still moves on by. */
        const val BRAKE_SHARE = 1.0 / (BRAKE_CURVE + 1.0)
    }
}
