package com.sonora.playback

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin

/** Songs spin up and slow down in the real player, not only in the motor. Plays silently. */
class VinylPlaybackTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val rate = 44_100
    private val seconds = 7
    private val heard = ArrayList<Short>()

    private val tap = object : TeeAudioProcessor.AudioBufferSink {
        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) = Unit
        override fun handleBuffer(buffer: ByteBuffer) {
            val b = buffer.duplicate().order(ByteOrder.nativeOrder())
            synchronized(heard) { while (b.remaining() >= 2) heard += b.short }
        }
    }

    @After fun clean() {
        VinylPlan.crackle = true
        VinylPlan.edges = emptyMap()
    }

    private fun tone(): ByteArray {
        val n = rate * seconds
        val pcm = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until n) pcm.putShort((20_000 * sin(2 * PI * 440 * i / rate)).toInt().toShort())
        return pcm.array()
    }

    private fun wav(name: String): String {
        val pcm = tone()
        val head = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        head.put("RIFF".toByteArray()).putInt(36 + pcm.size).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size)
        return save(name, head.array() + pcm)
    }

    private fun flac(name: String): String {
        val pcm = tone()
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_FLAC, rate, 1)
        format.setInteger(MediaFormat.KEY_BIT_RATE, 0)
        format.setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, 5)
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_FLAC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val out = java.io.ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var at = 0
        while (true) {
            val i = if (at <= pcm.size) codec.dequeueInputBuffer(10_000) else -1
            if (i >= 0) {
                val b = codec.getInputBuffer(i)!!
                val n = minOf(b.remaining(), pcm.size - at)
                b.put(pcm, at, n)
                codec.queueInputBuffer(i, 0, n, at / 2 * 1_000_000L / rate, if (n == 0) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                at += if (n == 0) pcm.size + 1 else n
            }
            val o = codec.dequeueOutputBuffer(info, 10_000)
            if (o >= 0) {
                val bytes = ByteArray(info.size)
                codec.getOutputBuffer(o)!!.apply { position(info.offset) }.get(bytes)
                out.write(bytes)
                codec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
        codec.release()
        return save(name, out.toByteArray())
    }

    private fun save(name: String, bytes: ByteArray): String =
        Uri.fromFile(File(context.cacheDir, name).apply { writeBytes(bytes) }).toString()

    /** Everything that reaches the speaker while [songs] play through. */
    private fun play(songs: List<String>): List<Short> {
        synchronized(heard) { heard.clear() }
        VinylPlan.crackle = false
        VinylPlan.edges = songs.associateWith { VinylEdge(starts = true, stops = true) }
        val done = CountDownLatch(1)
        lateinit var player: ExoPlayer
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            player = ExoPlayer.Builder(context, VinylRenderersFactory(context, tap)).build()
            player.volume = 0f
            player.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) done.countDown()
                }
            })
            player.setMediaItems(songs.map { MediaItem.fromUri(it) })
            player.prepare()
            player.play()
        }
        assertTrue(done.await(40, TimeUnit.SECONDS))
        InstrumentationRegistry.getInstrumentation().runOnMainSync { player.release() }
        return synchronized(heard) { heard.toList() }
    }

    /** Pitch in Hz over a quarter second starting [at] seconds in. */
    private fun pitch(sound: List<Short>, at: Double): Int {
        val from = (at * rate).toInt()
        return (from + 1 until from + rate / 4).count { sound[it - 1] < 0 && sound[it] >= 0 } * 4
    }

    private fun check(kind: String, songs: List<String>) {
        val sound = play(songs)
        val pitches = (0 until songs.size).map { s -> listOf(0.0, 0.4, 0.65, 1.0, 3.0, 5.5, 6.6).map { pitch(sound, s * seconds + it) } }
        Log.i("VinylTest", "$kind ${sound.size / rate.toFloat()} s: $pitches")
        for (p in pitches) {
            assertTrue("$kind spins up: $pitches", p[1] < 200 && p[2] < 400)
            assertTrue("$kind plays true: $pitches", p[4] in 430..450)
            assertTrue("$kind slows down: $pitches", p.last() < 250)
        }
    }

    @Test fun wavSongs() = check("wav", listOf(wav("a.wav"), wav("b.wav")))

    @Test fun flacSongs() = check("flac", listOf(flac("a.flac"), flac("b.flac")))
}
