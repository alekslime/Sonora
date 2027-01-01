package com.sonora.playback

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.audio.AudioSink
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A speaker that takes half of what is left of a buffer at a time, like a full audio track. */
class VinylSinkTest {
    private val rate = 8000
    private val heard = ArrayList<Short>()
    private val speaker = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, method, args ->
        if (method.name == "handleBuffer") {
            val b = (args[0] as ByteBuffer).order(ByteOrder.nativeOrder())
            var n = (b.remaining() / 2 + 1) / 2
            while (n-- > 0) heard += b.short
            !b.hasRemaining()
        } else {
            null
        }
    } as AudioSink
    private val sink = VinylSink(speaker)

    @org.junit.Before fun quiet() {
        VinylPlan.crackle = false
    }

    @After fun clean() {
        VinylPlan.crackle = true
        VinylPlan.edges = emptyMap()
    }

    private fun play(offsetUs: Long, seconds: Int, fromSecond: Int = 0): List<Short> {
        heard.clear()
        sink.setOutputStreamOffsetUs(offsetUs)
        for (i in fromSecond * 20 until seconds * 20) {
            val buffer = ByteBuffer.allocateDirect(rate / 20 * 2).order(ByteOrder.nativeOrder())
            repeat(rate / 20) { buffer.putShort(1000) }
            buffer.flip()
            while (!sink.handleBuffer(buffer, offsetUs + i * 50_000L, 1)) assertTrue(heard.size < 10_000_000)
            assertFalse(buffer.hasRemaining())
        }
        return heard.toList()
    }

    private fun configure() = sink.configure(
        Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setPcmEncoding(C.ENCODING_PCM_16BIT)
            .setSampleRate(rate).setChannelCount(1).build(),
        0, null,
    )

    @Test fun eachSongGetsItsOwnStartAndStopAndKeepsItsLength() {
        configure()
        VinylPlan.edges = mapOf("first" to VinylEdge(starts = true, stops = false), "last" to VinylEdge(starts = false, stops = true))
        sink.queued(1_000_000L, "first", 10_000_000L)
        sink.queued(11_000_000L, "last", 10_000_000L)
        val first = play(1_000_000L, 10)
        assertEquals(10 * rate, first.size)
        assertTrue(first[10] < 300)
        assertEquals(1000, first.last().toInt())
        val last = play(11_000_000L, 10)
        assertEquals(10 * rate, last.size)
        assertEquals(1000, last.first().toInt())
        assertTrue(last.last() < 50)
    }

    @Test fun carryingOnInTheMiddleDoesNotSpinUp() {
        configure()
        VinylPlan.edges = mapOf("song" to VinylEdge(starts = true, stops = true))
        sink.queued(0L, "song", 100_000_000L)
        assertTrue(play(0L, 8, fromSecond = 5).all { it.toInt() == 1000 })
        sink.flush()
        assertTrue(play(0L, 1).first() < 300)
    }

    @Test fun aLengthLearnedLaterStillStopsTheSong() {
        configure()
        VinylPlan.edges = mapOf("song" to VinylEdge(starts = false, stops = true))
        sink.queued(0L, "song", C.TIME_UNSET, period = "p")
        sink.lengthsKnown { if (it == "p") 10_000_000L else null }
        assertTrue(play(0L, 10).last() < 50)
    }

    @Test fun offMeansUntouched() {
        configure()
        sink.queued(0L, "song", 5_000_000L)
        assertTrue(play(0L, 5).all { it.toInt() == 1000 })
    }
}
