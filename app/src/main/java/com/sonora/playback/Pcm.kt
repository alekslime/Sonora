package com.sonora.playback

import androidx.media3.common.C
import java.nio.ByteBuffer

/**
 * Samples in the PCM encodings decoders produce, as floats from -1 to 1.
 * Android's own encoding numbers are the same as Media3's. Buffers must
 * be in the phone's (little endian) byte order.
 */
internal object Pcm {
    /** Bytes in a sample; null for encodings that are not handled. */
    fun width(encoding: Int): Int? = when (encoding) {
        C.ENCODING_PCM_16BIT -> 2
        C.ENCODING_PCM_24BIT -> 3
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
        else -> null
    }

    fun read(from: ByteBuffer, encoding: Int): Float = when (encoding) {
        C.ENCODING_PCM_16BIT -> from.short / 32768f
        C.ENCODING_PCM_FLOAT -> from.float
        C.ENCODING_PCM_32BIT -> from.int / 2147483648f
        else -> {
            val low = from.get().toInt() and 0xFF
            val middle = from.get().toInt() and 0xFF
            ((from.get().toInt() shl 16) or (middle shl 8) or low) / 8388608f
        }
    }

    fun write(to: ByteBuffer, encoding: Int, sample: Float) {
        when (encoding) {
            C.ENCODING_PCM_16BIT -> to.putShort(Math.round(sample * 32768f).coerceIn(-32768, 32767).toShort())
            C.ENCODING_PCM_FLOAT -> to.putFloat(sample)
            C.ENCODING_PCM_32BIT -> to.putInt((sample.toDouble() * 2147483648.0).toInt())
            else -> {
                val v = Math.round(sample * 8388608f).coerceIn(-8388608, 8388607)
                to.put(v.toByte()).put((v shr 8).toByte()).put((v shr 16).toByte())
            }
        }
    }
}
