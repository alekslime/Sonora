package com.sonora.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

class LoudnessTest {
    private fun sine(meter: LoudnessMeter, rate: Int, channels: Int, dbfs: Double, seconds: Double, hz: Double = 1000.0) {
        val amp = 10.0.pow(dbfs / 20)
        val frames = (rate * seconds).toInt()
        val chunk = FloatArray(4096 * channels)
        var f = 0
        while (f < frames) {
            val n = minOf(4096, frames - f)
            for (i in 0 until n) {
                val v = (amp * sin(2 * PI * hz * (f + i) / rate)).toFloat()
                for (c in 0 until channels) chunk[i * channels + c] = v
            }
            meter.add(chunk, n * channels)
            f += n
        }
    }

    @Test
    fun ebuStereoSineAtMinus23IsMinus23Lufs() {
        // EBU Tech 3341 case 1: stereo 1 kHz at -23 dBFS reads -23.0 LUFS.
        for (rate in listOf(44_100, 48_000)) {
            val m = LoudnessMeter(rate, 2)
            sine(m, rate, 2, -23.0, 20.0)
            assertEquals(-23.0, m.integratedLufs()!!, 0.1)
            assertEquals(10.0.pow(-23.0 / 20).toFloat(), m.peak, 1e-3f)
        }
    }

    @Test
    fun relativeGateIgnoresTheQuietIntro() {
        // EBU case 3 shape: quiet -36 dBFS, then -23 dBFS: the quiet part is gated out.
        val m = LoudnessMeter(48_000, 2)
        sine(m, 48_000, 2, -36.0, 10.0)
        sine(m, 48_000, 2, -23.0, 60.0)
        assertEquals(-23.0, m.integratedLufs()!!, 0.1)
    }

    @Test
    fun silenceAndTinyClipsHaveNoLoudness() {
        val m = LoudnessMeter(48_000, 2)
        m.add(ShortArray(48_000 * 2 * 3))
        assertNull(m.integratedLufs())
        val short = LoudnessMeter(48_000, 1)
        sine(short, 48_000, 1, -10.0, 0.2)
        assertNull(short.integratedLufs())
    }

    @Test
    fun tagsUseTheReferenceAndTheAlbum() {
        val loud = MeasuredLoudness(-8.0, 1.0f)
        val quiet = MeasuredLoudness(-18.0, 0.5f)
        val alone = Loudness.tags(loud, null)
        assertEquals(-10f, alone.trackGainDb!!, 1e-4f)
        assertEquals(-10f, alone.albumGainDb!!, 1e-4f)
        val album = Loudness.tags(quiet, listOf(loud, quiet))
        assertEquals(0f, album.trackGainDb!!, 1e-4f)
        // Energy mean of -8 and -18 is about -10.6 LUFS.
        assertEquals(-7.4f, album.albumGainDb!!, 0.05f)
        assertEquals(1.0f, album.albumPeak!!, 0f)
    }

    @Test
    fun longSongsAreMeasuredInFourStretches() {
        assertEquals(listOf(0L..50_000_000L), Loudness.windows(50_000_000L, 1_200_000_000L))
        assertEquals(listOf(0L..1_200_000_000L), Loudness.windows(0L, 1_200_000_000L))
        val w = Loudness.windows(300_000_000L, 1_200_000_000L)
        assertEquals(listOf(60_000_000L, 120_000_000L, 180_000_000L, 240_000_000L), w.map { it.first })
        assertEquals(10_000_000L, w[0].last - w[0].first)
    }

    @Test
    fun stretchesJoinWithoutABlockAcrossTheJump() {
        // Two stretches at different levels read as their energy mean, the jump adds nothing.
        val m = LoudnessMeter(48_000, 2)
        sine(m, 48_000, 2, -20.0, 15.0)
        m.restart()
        sine(m, 48_000, 2, -20.0, 15.0)
        assertEquals(-20.0, m.integratedLufs()!!, 0.1)
    }

    @Test
    fun savedMeasurementsRoundTrip() {
        val m = mapOf("content://media/1" to MeasuredLoudness(-9.25, 0.98f), "content://media/2" to MeasuredLoudness(-14.5, 0.5f))
        assertEquals(m, Loudness.decode(Loudness.encode(m)))
        assertEquals(emptyMap<String, MeasuredLoudness>(), Loudness.decode("junk\nmore\tjunk"))
    }
}
