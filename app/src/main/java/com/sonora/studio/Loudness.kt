package com.sonora.studio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.tan

/**
 * Integrated loudness of a song (ITU-R BS.1770 / EBU R128): K-weighted,
 * 400 ms blocks every 100 ms, gated at -70 LUFS and 10 LU under the
 * ungated mean. Feed it decoded PCM in any chunk sizes. Pure.
 */
class LoudnessMeter(private val sampleRate: Int, private val channels: Int) {
    private val stages = Array(channels) { kWeighting(sampleRate) }
    private val weights = DoubleArray(channels) { ch -> if (channels > 3 && ch >= 4) 1.41 else if (channels > 3 && ch == 3) 0.0 else 1.0 }
    private val subBlockFrames = (sampleRate / 10).coerceAtLeast(1)
    private val subBlocks = ArrayList<Double>()
    private var subSum = 0.0
    private var subFrames = 0
    private var channel = 0
    private var frameEnergy = 0.0

    /** Highest absolute sample seen, 0..1 (sample peak). */
    var peak = 0f
        private set

    /**
     * A jump in the audio (the next measured stretch of a song): filters
     * start over and no block spans the jump.
     */
    fun restart() {
        for (i in stages.indices) stages[i] = kWeighting(sampleRate)
        channel = 0
        frameEnergy = 0.0
        subSum = 0.0
        subFrames = 0
        if (subBlocks.isNotEmpty() && !subBlocks.last().isNaN()) subBlocks += Double.NaN
    }

    /** Interleaved samples scaled to -1..1. */
    fun add(samples: FloatArray, count: Int = samples.size) {
        for (i in 0 until count) push(samples[i])
    }

    /** Interleaved 16-bit samples. */
    fun add(samples: ShortArray, count: Int = samples.size) {
        for (i in 0 until count) push(samples[i] / 32768f)
    }

    private fun push(sample: Float) {
        val a = abs(sample)
        if (a > peak) peak = a
        val y = stages[channel].process(sample.toDouble())
        frameEnergy += weights[channel] * y * y
        channel++
        if (channel == channels) {
            channel = 0
            subSum += frameEnergy
            frameEnergy = 0.0
            subFrames++
            if (subFrames == subBlockFrames) {
                subBlocks += subSum / subFrames
                subSum = 0.0
                subFrames = 0
            }
        }
    }


    /** Gated loudness in LUFS, or null for silence or under 400 ms of audio. */
    fun integratedLufs(): Double? {
        if (subBlocks.size < 4) return null
        // A block holding a jump (NaN) is no block.
        val blocks = (0..subBlocks.size - 4).map { i ->
            (subBlocks[i] + subBlocks[i + 1] + subBlocks[i + 2] + subBlocks[i + 3]) / 4
        }.filterNot { it.isNaN() }
        val audible = blocks.filter { lufs(it) > ABSOLUTE_GATE }
        if (audible.isEmpty()) return null
        val relative = lufs(audible.average()) - RELATIVE_GATE_LU
        val gated = audible.filter { lufs(it) > relative }
        return if (gated.isEmpty()) null else lufs(gated.average())
    }

    private class Biquad(val b0: Double, val b1: Double, val b2: Double, val a1: Double, val a2: Double) {
        private var z1 = 0.0
        private var z2 = 0.0
        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    private class Chain(val shelf: Biquad, val highPass: Biquad) {
        fun process(x: Double) = highPass.process(shelf.process(x))
    }

    companion object {
        const val ABSOLUTE_GATE = -70.0
        const val RELATIVE_GATE_LU = 10.0

        fun lufs(meanSquare: Double): Double = -0.691 + 10 * log10(max(meanSquare, 1e-20))

        /** The two K-weighting filters for any sample rate (as libebur128 designs them). */
        private fun kWeighting(fs: Int): Chain {
            var f0 = 1681.974450955533
            val g = 3.999843853973347
            var q = 0.7071752369554196
            var k = tan(PI * f0 / fs)
            val vh = 10.0.pow(g / 20)
            val vb = vh.pow(0.4996667741545416)
            var a0 = 1 + k / q + k * k
            val shelf = Biquad(
                (vh + vb * k / q + k * k) / a0,
                2 * (k * k - vh) / a0,
                (vh - vb * k / q + k * k) / a0,
                2 * (k * k - 1) / a0,
                (1 - k / q + k * k) / a0,
            )
            f0 = 38.13547087602444
            q = 0.5003270373238773
            k = tan(PI * f0 / fs)
            a0 = 1 + k / q + k * k
            val highPass = Biquad(1.0, -2.0, 1.0, 2 * (k * k - 1) / a0, (1 - k / q + k * k) / a0)
            return Chain(shelf, highPass)
        }
    }
}

/** A measured song, saved so it is measured once. */
data class MeasuredLoudness(val lufs: Double, val peak: Float)

object Loudness {
    /** ReplayGain 2 reference level. */
    const val REFERENCE_LUFS = -18.0

    /** Each measured stretch of a long song. */
    const val WINDOW_US = 10_000_000L
    private val WINDOW_AT = listOf(0.2, 0.4, 0.6, 0.8)

    /**
     * Where to measure a song of [durationUs]: whole when short or of
     * unknown length (up to [maxUs]), else four 10 s stretches spread
     * through it, a quarter of the decoding for nearly the same answer.
     */
    fun windows(durationUs: Long, maxUs: Long): List<LongRange> =
        if (durationUs <= WINDOW_US * WINDOW_AT.size * 5 / 4) {
            listOf(0L..(if (durationUs > 0) durationUs else maxUs))
        } else {
            WINDOW_AT.map { at -> (durationUs * at).toLong().let { it..(it + WINDOW_US) } }
        }

    fun gainDb(lufs: Double): Float = (REFERENCE_LUFS - lufs).toFloat()

    /** One loudness for a whole album: the energy mean of its songs. */
    fun albumLufs(songs: List<Double>): Double? =
        if (songs.isEmpty()) null else 10 * log10(songs.map { 10.0.pow(it / 10) }.average())

    /**
     * Tags for a song that has none of its own: its measured track gain,
     * and the album gain once every song of the album is measured (until
     * then the track gain stands in, so the song is still levelled).
     */
    fun tags(song: MeasuredLoudness, album: List<MeasuredLoudness>?): ReplayGainTags {
        val albumLufs = album?.let { list -> albumLufs(list.map { it.lufs }) }
        return ReplayGainTags(
            trackGainDb = gainDb(song.lufs),
            albumGainDb = gainDb(albumLufs ?: song.lufs),
            trackPeak = song.peak,
            albumPeak = album?.maxOf { it.peak } ?: song.peak,
        )
    }

    fun encode(entries: Map<String, MeasuredLoudness>): String =
        entries.entries.joinToString("\n") { (uri, m) -> "$uri\t${"%.2f".format(java.util.Locale.ROOT, m.lufs)}\t${"%.4f".format(java.util.Locale.ROOT, m.peak)}" }

    fun decode(raw: String): Map<String, MeasuredLoudness> = raw.lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 3) return@mapNotNull null
        val lufs = parts[1].toDoubleOrNull() ?: return@mapNotNull null
        val peak = parts[2].toFloatOrNull() ?: return@mapNotNull null
        parts[0] to MeasuredLoudness(lufs, peak)
    }.toMap()
}
