package com.sonora.playback

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Finds where a song's sound really ends. Most files close with a second
 * or two of silence, and a record slowing down in silence is not heard.
 */
object SongTail {
    private const val WINDOW_US = 15_000_000L
    private const val TIMEOUT_US = 10_000L
    private const val MAX_IDLE = 300

    /** Loudness steps. */
    const val BLOCK_US = 50_000L
    private const val SILENCE = 0.003f
    private const val FADED = 0.1f

    /** At most this much of a long fade-out is given up to stop while it can still be heard. */
    private const val MAX_CUT_US = 3_000_000L

    /**
     * Microseconds into the song where its sound dies away, from the
     * loudness of each [BLOCK_US] after [fromUs]. Null if all is silent. Pure.
     */
    fun audibleEndUs(fromUs: Long, loudness: List<Float>): Long? {
        val silentFrom = loudness.indexOfLast { it > SILENCE } + 1
        if (silentFrom == 0) return null
        val fadedFrom = loudness.indexOfLast { it > loudness.max() * FADED } + 1
        return fromUs + maxOf(fadedFrom * BLOCK_US, silentFrom * BLOCK_US - MAX_CUT_US)
    }

    /** Decodes the last seconds of [uri]. Blocking; null when that fails. */
    fun scan(context: Context, uri: String): Long? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(context, Uri.parse(uri), null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val fromUs = (format.getLong(MediaFormat.KEY_DURATION) - WINDOW_US).coerceAtLeast(0L)
            extractor.seekTo(fromUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!).apply {
                configure(format, null, null, 0)
                start()
            }
            val meter = Meter(fromUs)
            if (decode(codec, extractor, meter)) audibleEndUs(fromUs, meter.loudness()) else null
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /** True once the file's end was reached. */
    private fun decode(codec: MediaCodec, extractor: MediaExtractor, meter: Meter): Boolean {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var idle = 0
        while (idle < MAX_IDLE) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(0)
                if (index >= 0) {
                    val size = extractor.readSampleData(codec.getInputBuffer(index)!!, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val index = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            if (index < 0) {
                idle++
                continue
            }
            idle = 0
            codec.getOutputBuffer(index)?.takeIf { info.size > 0 }?.let { buffer ->
                buffer.position(info.offset)
                buffer.limit(info.offset + info.size)
                meter.add(buffer.order(ByteOrder.nativeOrder()), codec.outputFormat, info.presentationTimeUs)
            }
            codec.releaseOutputBuffer(index, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
        }
        return false
    }

    private class Meter(private val fromUs: Long) {
        private val sums = ArrayList<Double>()
        private val counts = ArrayList<Int>()

        fun add(pcm: ByteBuffer, format: MediaFormat, atUs: Long) {
            val rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val encoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                AudioFormat.ENCODING_PCM_16BIT
            }
            val width = Pcm.width(encoding) ?: error("PCM encoding $encoding")
            var frame = 0L
            while (pcm.remaining() >= width * channels) {
                val block = ((atUs + frame * 1_000_000L / rate - fromUs) / BLOCK_US).toInt()
                var sum = 0.0
                repeat(channels) { Pcm.read(pcm, encoding).let { s -> sum += s * s } }
                frame++
                if (block < 0) continue
                while (sums.size <= block) {
                    sums += 0.0
                    counts += 0
                }
                sums[block] += sum
                counts[block] += channels
            }
        }

        fun loudness(): List<Float> = sums.mapIndexed { i, sum -> if (counts[i] == 0) 0f else sqrt(sum / counts[i]).toFloat() }
    }
}
