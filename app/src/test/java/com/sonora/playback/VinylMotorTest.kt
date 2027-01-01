package com.sonora.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VinylMotorTest {
    private val rate = 8000

    /** Plays a whole song in uneven buffers, as the player does. */
    private fun play(motor: VinylMotor, song: FloatArray, stops: Boolean, audibleEnd: Long? = null, end: Long = song.size.toLong()): FloatArray {
        val out = FloatArray(song.size)
        var at = 0
        var size = 300
        while (at < song.size) {
            val n = minOf(size, song.size - at)
            val buffer = song.copyOfRange(at, at + n)
            val e = if (stops) end else null
            if (motor.needed(at.toLong(), n, e, audibleEnd)) motor.process(buffer, n, at.toLong(), e, audibleEnd)
            buffer.copyInto(out, at)
            at += n
            size = 200 + (size * 7) % 500
        }
        return out
    }

    private fun tone(seconds: Double, hz: Double = 200.0) =
        FloatArray((seconds * rate).toInt()) { (0.8 * sin(2 * PI * hz * it / rate)).toFloat() }

    private fun crossings(a: FloatArray, from: Double, to: Double): Int =
        ((from * rate).toInt() + 1 until (to * rate).toInt()).count { a[it - 1] < 0f && a[it] >= 0f }

    @Test fun withoutAnEdgeNothingIsTouched() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = false)
        assertFalse(motor.needed(0, 1000, null, null))
        assertFalse(motor.needed(0, 1000, 80_000, null))
        val song = tone(4.0)
        assertTrue(song.contentEquals(play(motor, song, stops = false)))
    }

    @Test fun thePitchFallsAndTheRecordStops() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = false)
        val song = tone(10.0)
        val out = play(motor, song, stops = true)
        // Untouched until it lets go.
        for (i in 0 until (7.5 * rate).toInt()) assertEquals(song[i], out[i], 0f)
        val early = crossings(out, 8.45, 8.75)
        val late = crossings(out, 9.4, 9.7)
        assertTrue("$early then $late", late in 1 until early / 2 + 1)
        assertEquals(0f, out.last(), 0.02f)
    }

    @Test fun silenceAfterTheSongIsUsedForTheStop() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = false)
        val sound = 7.0
        val song = tone(sound) + FloatArray(3 * rate)
        val out = play(motor, song, stops = true, audibleEnd = (sound * rate).toLong())
        // Lets go while there is sound, and is still heard after the song's own end.
        val letGo = sound - VinylMotor.BRAKE_SECS * VinylMotor.BRAKE_SHARE
        assertFalse(song.copyOfRange((letGo * rate).toInt() + 200, (sound * rate).toInt()).contentEquals(out.copyOfRange((letGo * rate).toInt() + 200, (sound * rate).toInt())))
        assertTrue((0 until rate / 2).any { abs(out[(sound * rate).toInt() + it]) > 0.1f })
        // Standing still, it stays quiet.
        for (i in ((letGo + VinylMotor.SCRATCH_SECS + VinylMotor.BRAKE_SECS + 0.01) * rate).toInt() until out.size) assertEquals(0f, out[i], 0f)
    }

    @Test fun spinsUpThenPlaysTheSongExactlyALittleBehind() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = true)
        val song = tone(5.0)
        val out = play(motor, song, stops = false)
        assertTrue(crossings(out, 0.4, 0.8) * 2 < crossings(song, 0.4, 0.8))
        val behind = (VinylMotor.START_LOSS_SECS * rate).toInt()
        val lag = (behind - 3..behind + 3).first { d -> (2 * rate until 3 * rate).all { out[it] == song[it - d] } }
        assertTrue((3 * rate until out.size).all { out[it] == song[it - lag] })
    }

    @Test fun spinningUpWaitsForTheFirstSound() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = true)
        val silence = 2 * rate
        val out = play(motor, FloatArray(silence) { 0.001f } + tone(4.0), stops = false)
        assertTrue((0 until silence).all { out[it] == 0.001f })
        assertTrue(crossings(out, 2.4, 2.8) in 5..40)
        assertTrue(crossings(out, 4.0, 5.0) in 199..201)
    }

    @Test fun aLongQuietOpeningIsLeftAlone() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = true)
        val song = FloatArray(6 * rate) { 0.001f } + tone(3.0)
        assertTrue(song.contentEquals(play(motor, song, stops = false)))
    }

    @Test fun theNextSideStartsCleanAfterAStop() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = true)
        play(motor, tone(8.0), stops = true)
        motor.start(spinUp = false)
        val next = tone(3.0, 300.0)
        assertTrue(next.contentEquals(play(motor, next, stops = false)))
    }

    @Test fun aWrongLengthDoesNotSilenceTheRest() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = false)
        val out = play(motor, tone(20.0), stops = true, end = 8L * rate)
        assertTrue(crossings(out, 12.0, 13.0) > 150)
    }

    @Test fun seekingIntoTheLastMomentJustLetsItEnd() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = false)
        val end = 10L * rate
        val last = tone(0.2)
        val buffer = last.copyOf()
        motor.process(buffer, buffer.size, end - buffer.size, end, null)
        assertTrue(last.contentEquals(buffer))
    }

    /** A rising ramp shows which way, and how far, the record moves. */
    @Test fun theRecordIsPulledBackTwiceBeforeItStops() {
        val motor = VinylMotor(rate, 1)
        motor.start(spinUp = false)
        val song = FloatArray(10 * rate) { it.toFloat() }
        val scratchFrom = ((10 - VinylMotor.SCRATCH_SECS - VinylMotor.BRAKE_SECS) * rate).toInt()
        val out = song.copyOf()
        motor.process(out, out.size, 0, out.size.toLong(), null)
        // Full volume wherever the record moves at speed: undo nothing, just count turns there.
        var back = 0
        var goingBack = false
        for (i in scratchFrom + 1 until scratchFrom + (VinylMotor.SCRATCH_SECS * rate).toInt()) {
            val d = out[i] - out[i - 1]
            val fast = out[i] > 0.97f * scratchFrom * 0.9f && kotlin.math.abs(d) in 1.05f..3f
            if (fast && d < 0 && !goingBack) { back++; goingBack = true }
            if (fast && d > 0) goingBack = false
        }
        assertEquals(2, back)
        assertTrue(out.all { it in 0f..song.last() })
    }

    @Test fun theNeedleIsHeardOnlyAroundStartsAndStops() {
        val motor = VinylMotor(rate, 1)
        motor.crackle = true
        motor.start(spinUp = true)
        val song = FloatArray(rate) + tone(14.0)
        val out = play(motor, song, stops = true)
        assertTrue((rate / 2 until rate).any { out[it] != 0f })
        assertTrue((0 until rate).all { abs(out[it]) < 0.25f })
        val behind = (4 * rate..4 * rate).first().let { at -> (0..2 * rate).first { d -> (at until at + 400).all { out[it] == song[it - d] } } }
        assertTrue((4 * rate until 12 * rate).all { out[it] == song[it - behind] })
    }

    @Test fun channelsStayApart() {
        val motor = VinylMotor(rate, 2)
        motor.start(spinUp = true)
        val data = FloatArray(2 * rate * 3) { if (it % 2 == 0) 0.5f else -0.25f }
        motor.process(data, data.size / 2, 0, 3L * rate, null)
        for (i in 0 until data.size / 2) assertEquals(data[2 * i], -2 * data[2 * i + 1], 1e-5f)
    }
}
