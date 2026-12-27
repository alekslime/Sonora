package com.sonora.playback

import android.content.ContentUris
import android.provider.MediaStore
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The service's crossfade pattern: only the audible player holds audio
 * focus, and focus moves when the fade ends. Both players must keep
 * playing throughout. Muted (volume 0) and uses the first song on the phone.
 */
@RunWith(AndroidJUnit4::class)
class CrossfadeFocusTest {
    private val music = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()

    @Test
    fun bothPlayersKeepPlayingThroughAFade() {
        val instr = InstrumentationRegistry.getInstrumentation()
        val ctx = instr.targetContext
        val uri = ctx.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Audio.Media._ID), null, null, null)!!.use {
            it.moveToFirst()
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it.getLong(0))
        }
        fun player(focus: Boolean) = ExoPlayer.Builder(ctx).setAudioAttributes(music, focus).build().apply {
            volume = 0f
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
        }
        lateinit var front: ExoPlayer
        lateinit var back: ExoPlayer
        instr.runOnMainSync { front = player(true).apply { play() } }
        Thread.sleep(1500)
        instr.runOnMainSync { back = player(false).apply { play() } }
        Thread.sleep(1500)
        instr.runOnMainSync {
            assertTrue("outgoing paused when the incoming track started", front.playWhenReady && front.isPlaying)
            assertTrue(back.isPlaying)
            // Fade ends: focus moves to the incoming player.
            front.setAudioAttributes(music, false)
            back.setAudioAttributes(music, true)
            front.stop()
        }
        Thread.sleep(1000)
        instr.runOnMainSync {
            assertTrue("incoming lost playback at the hand-over", back.playWhenReady && back.isPlaying)
            front.release()
            back.release()
        }
    }
}
