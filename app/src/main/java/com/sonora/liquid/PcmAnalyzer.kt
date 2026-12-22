package com.sonora.liquid

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Turns windows of decoded mono PCM into visualizer frames: a 64-band
 * log-spaced spectrum, a 128-point waveform and the coarse [Bands].
 *
 * Replaces the platform Visualizer, which needs the microphone
 * permission (so it never attached and the show ran on the mock) and
 * only delivered ~30 coarse 8-bit frames a second. Here the FFT runs on
 * the real decoded samples at full resolution.
 *
 * Levels self-calibrate: an automatic gain tracks the loudest band with
 * instant attack and slow release, so quiet and loud masters both fill
 * the picture without a fixed reference, and true silence stays dark.
 * Stateful (gain, onset follower) but free of Android; tested directly.
 */
class PcmAnalyzer(
    val fftSize: Int = FFT_SIZE,
    private val bins: Int = SPECTRUM_BINS,
    private val wavePoints: Int = WAVEFORM_POINTS,
) {
    init {
        require(fftSize >= 64 && fftSize and (fftSize - 1) == 0) { "fftSize must be a power of two" }
    }

    private val half = fftSize / 2
    private val hann = FloatArray(fftSize) { i -> (0.5 - 0.5 * cos(2.0 * PI * i / (fftSize - 1))).toFloat() }
    private val bitReverse = IntArray(fftSize).also { table ->
        val bits = log2(fftSize.toDouble()).toInt()
        for (i in 0 until fftSize) {
            var r = 0
            var x = i
            repeat(bits) { r = (r shl 1) or (x and 1); x = x shr 1 }
            table[i] = r
        }
    }
    private val cosTable = FloatArray(half) { i -> cos(2.0 * PI * i / fftSize).toFloat() }
    private val sinTable = FloatArray(half) { i -> -sin(2.0 * PI * i / fftSize).toFloat() }
    private val re = FloatArray(fftSize)
    private val im = FloatArray(fftSize)
    private val magnitude = FloatArray(half)

    private var gainTopDb = SILENCE_DB
    private var waveGain = 0f
    private var bassFollower = 0f
    private var lastRate = 0
    private var bandFrom = IntArray(0)
    private var bandTo = IntArray(0)
    private var bandCenter = FloatArray(0)
    private var hzPerBin = 1f

    /** Clears the gain and onset state (after a seek or track change). */
    fun reset() {
        gainTopDb = SILENCE_DB
        waveGain = 0f
        bassFollower = 0f
    }

    /**
     * Analyzes [window] (chronological mono samples in -1..1, exactly
     * [fftSize] long) captured [dtSec] after the previous call.
     */
    fun analyze(window: FloatArray, sampleRate: Int, dtSec: Float): VizSignal {
        require(window.size == fftSize) { "window must hold $fftSize samples" }
        if (sampleRate != lastRate) layoutBands(sampleRate)

        // Windowed FFT (iterative radix-2, in place).
        for (i in 0 until fftSize) {
            val j = bitReverse[i]
            re[j] = window[i] * hann[i]
            im[j] = 0f
        }
        var size = 2
        while (size <= fftSize) {
            val halfSize = size / 2
            val step = fftSize / size
            var start = 0
            while (start < fftSize) {
                var k = 0
                for (j in start until start + halfSize) {
                    val wr = cosTable[k]
                    val wi = sinTable[k]
                    val l = j + halfSize
                    val tr = wr * re[l] - wi * im[l]
                    val ti = wr * im[l] + wi * re[l]
                    re[l] = re[j] - tr
                    im[l] = im[j] - ti
                    re[j] += tr
                    im[j] += ti
                    k += step
                }
                start += size
            }
            size *= 2
        }
        // Hann halves the coherent gain; scale so a full-scale sine ~ 0 dB.
        val norm = 4f / fftSize
        for (i in 0 until half) magnitude[i] = sqrt(re[i] * re[i] + im[i] * im[i]) * norm

        // Log-spaced bands in dB with a +3 dB/octave tilt: music falls off
        // toward the treble, and without it the right half stays flat.
        val db = FloatArray(bins)
        var frameTop = SILENCE_DB
        for (b in 0 until bins) {
            val peak = if (bandTo[b] - bandFrom[b] <= 1) {
                // Narrower than one FFT bin (the low end): interpolate at
                // the band centre, or neighbouring bars repeat one bin
                // and the bass reads as a staircase.
                val pos = (bandCenter[b] / hzPerBin).coerceIn(1f, (half - 2).toFloat())
                val i = pos.toInt()
                val f = pos - i
                magnitude[i] * (1f - f) + magnitude[i + 1] * f
            } else {
                var m = 0f
                for (i in bandFrom[b] until bandTo[b]) m = max(m, magnitude[i])
                m
            }
            val level = 20f * log10(peak + 1e-9f) + TILT_DB_PER_OCTAVE * log2(bandCenter[b] / 1000f)
            db[b] = level
            frameTop = max(frameTop, level)
        }
        // Automatic gain: instant attack, slow release, floored so true
        // silence never gets amplified into noise.
        gainTopDb = max(frameTop, gainTopDb - GAIN_RELEASE_DB_PER_SEC * dtSec).coerceAtLeast(SILENCE_DB)
        val floor = gainTopDb - DYNAMIC_RANGE_DB
        val spectrum = FloatArray(bins) { b -> ((db[b] - floor) / DYNAMIC_RANGE_DB).coerceIn(0f, 1f) }

        var bass = 0f; var bassN = 0
        var mid = 0f; var midN = 0
        var treble = 0f; var trebleN = 0
        for (b in 0 until bins) {
            val f = bandCenter[b]
            when {
                f < BASS_TOP_HZ -> { bass += spectrum[b]; bassN++ }
                f < MID_TOP_HZ -> { mid += spectrum[b]; midN++ }
                else -> { treble += spectrum[b]; trebleN++ }
            }
        }
        bass = if (bassN > 0) bass / bassN else 0f
        mid = if (midN > 0) mid / midN else 0f
        treble = if (trebleN > 0) treble / trebleN else 0f
        // Onset: bass rising above its own recent average is a kick.
        val follow = (ONSET_FOLLOW_PER_SEC * dtSec).coerceIn(0f, 1f)
        val pulse = ((bass - bassFollower) * PULSE_GAIN).coerceIn(0f, 1f)
        bassFollower += (bass - bassFollower) * follow

        // Waveform: the most recent stretch, box-averaged down to
        // wavePoints and gain-normalized so quiet tracks still draw.
        val span = (fftSize / 2).coerceAtLeast(wavePoints)
        val per = span / wavePoints
        val from = fftSize - per * wavePoints
        val wave = FloatArray(wavePoints)
        var wavePeak = 0f
        for (p in 0 until wavePoints) {
            var sum = 0f
            val base = from + p * per
            for (k in 0 until per) sum += window[base + k]
            wave[p] = sum / per
            wavePeak = max(wavePeak, kotlin.math.abs(wave[p]))
        }
        waveGain = max(wavePeak, waveGain * (1f - (WAVE_RELEASE_PER_SEC * dtSec).coerceIn(0f, 1f)))
        val waveScale = 1f / max(waveGain, WAVE_FLOOR)
        for (p in 0 until wavePoints) wave[p] = (wave[p] * waveScale).coerceIn(-1f, 1f)

        return VizSignal(
            bands = Bands(bass = bass, mid = mid, treble = treble, pulse = pulse),
            frame = VizFrame(wave, spectrum, 0L),
        )
    }

    private fun layoutBands(sampleRate: Int) {
        lastRate = sampleRate
        val nyquist = sampleRate / 2f
        val top = minOf(TOP_HZ, nyquist * 0.95f)
        val ratio = (top / BOTTOM_HZ).toDouble()
        hzPerBin = sampleRate.toFloat() / fftSize
        bandFrom = IntArray(bins)
        bandTo = IntArray(bins)
        bandCenter = FloatArray(bins)
        for (b in 0 until bins) {
            val lo = BOTTOM_HZ * ratio.pow(b.toDouble() / bins).toFloat()
            val hi = BOTTOM_HZ * ratio.pow((b + 1).toDouble() / bins).toFloat()
            bandCenter[b] = sqrt(lo * hi)
            val from = (lo / hzPerBin).toInt().coerceIn(1, half - 1)
            val to = (hi / hzPerBin).toInt().coerceIn(from + 1, half)
            bandFrom[b] = from
            bandTo[b] = to
        }
    }

    companion object {
        const val FFT_SIZE = 2048
        const val BOTTOM_HZ = 40f
        const val TOP_HZ = 16_000f
        const val BASS_TOP_HZ = 250f
        const val MID_TOP_HZ = 4_000f
        const val SILENCE_DB = -60f
        const val DYNAMIC_RANGE_DB = 48f
        const val GAIN_RELEASE_DB_PER_SEC = 6f
        const val TILT_DB_PER_OCTAVE = 3f
        const val ONSET_FOLLOW_PER_SEC = 4f
        const val PULSE_GAIN = 3f
        const val WAVE_RELEASE_PER_SEC = 0.5f
        const val WAVE_FLOOR = 0.05f
    }
}
