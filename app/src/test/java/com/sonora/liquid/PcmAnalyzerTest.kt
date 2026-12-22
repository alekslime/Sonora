package com.sonora.liquid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin

class PcmAnalyzerTest {

    private val rate = 44_100
    private val dt = 512f / rate

    private fun sine(hz: Float, amp: Float = 0.8f, n: Int = PcmAnalyzer.FFT_SIZE, phase: Int = 0) =
        FloatArray(n) { i -> (amp * sin(2.0 * PI * hz * (i + phase) / rate)).toFloat() }

    /** Index of the log-spaced band containing [hz], mirroring the analyzer layout. */
    private fun bandOf(hz: Float): Int {
        val ratio = PcmAnalyzer.TOP_HZ / PcmAnalyzer.BOTTOM_HZ
        return (ln(hz / PcmAnalyzer.BOTTOM_HZ) / ln(ratio) * SPECTRUM_BINS).toInt()
    }

    @Test
    fun `a pure tone peaks in its own band`() {
        val analyzer = PcmAnalyzer()
        for (hz in listOf(100f, 1_000f, 5_000f)) {
            analyzer.reset()
            val spectrum = analyzer.analyze(sine(hz), rate, dt).frame.spectrum
            val peak = spectrum.indices.maxBy { spectrum[it] }
            assertTrue("tone $hz Hz peaked at band $peak, expected ~${bandOf(hz)}", abs(peak - bandOf(hz)) <= 1)
            assertEquals(1f, spectrum[peak], 1e-3f)
        }
    }

    @Test
    fun `silence stays dark`() {
        val signal = PcmAnalyzer().analyze(FloatArray(PcmAnalyzer.FFT_SIZE), rate, dt)
        assertTrue(signal.frame.spectrum.all { it == 0f })
        assertTrue(signal.frame.waveform.all { it == 0f })
        assertEquals(0f, signal.bands.pulse, 0f)
    }

    @Test
    fun `bass tone drives the bass band, treble tone the treble band`() {
        val low = PcmAnalyzer().analyze(sine(80f), rate, dt).bands
        assertTrue(low.bass > low.treble)
        val high = PcmAnalyzer().analyze(sine(8_000f), rate, dt).bands
        assertTrue(high.treble > high.bass)
    }

    @Test
    fun `quiet and loud masters fill the same range`() {
        val loud = PcmAnalyzer().analyze(sine(440f, amp = 0.9f), rate, dt).frame.spectrum.max()
        val quiet = PcmAnalyzer().analyze(sine(440f, amp = 0.05f), rate, dt).frame.spectrum.max()
        assertEquals(loud, quiet, 0.02f)
    }

    @Test
    fun `a bass hit after quiet registers as a pulse`() {
        val analyzer = PcmAnalyzer()
        repeat(10) { analyzer.analyze(sine(1_000f, amp = 0.3f), rate, dt) }
        val hit = FloatArray(PcmAnalyzer.FFT_SIZE) { i ->
            (0.3 * sin(2.0 * PI * 1_000 * i / rate) + 0.9 * sin(2.0 * PI * 60 * i / rate)).toFloat()
        }
        assertTrue(analyzer.analyze(hit, rate, dt).bands.pulse > 0.3f)
    }

    @Test
    fun `waveform is bounded and follows the signal`() {
        val wave = PcmAnalyzer().analyze(sine(200f, amp = 0.1f), rate, dt).frame.waveform
        assertEquals(WAVEFORM_POINTS, wave.size)
        assertTrue(wave.all { it in -1f..1f })
        // Gain-normalized: a quiet tone still draws near full height.
        assertTrue(wave.maxOf { abs(it) } > 0.8f)
    }

    @Test
    fun `outputs keep their sizes at other sample rates`() {
        val signal = PcmAnalyzer().analyze(sine(1_000f), 48_000, dt)
        assertEquals(SPECTRUM_BINS, signal.frame.spectrum.size)
        assertTrue(signal.frame.spectrum.all { it in 0f..1f })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a window of the wrong size`() {
        PcmAnalyzer().analyze(FloatArray(100), rate, dt)
    }

    @Test
    fun `spectrum follower rises fast and falls slower`() {
        val current = floatArrayOf(0f, 1f)
        smoothSpectrum(current, floatArrayOf(1f, 0f), dtSec = 1f / 60f)
        val rose = current[0]
        val fell = 1f - current[1]
        assertTrue(rose > fell)
        assertTrue(rose > 0.5f)
    }
}
