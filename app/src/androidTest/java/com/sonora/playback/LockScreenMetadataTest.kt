package com.sonora.playback

import android.content.ComponentName
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the lock screen and the car get: after resuming, the playing
 * song carries its album and a cover. Leaves playback as it found it
 * (paused). Run with media volume down: it plays for a few seconds.
 */
@RunWith(AndroidJUnit4::class)
class LockScreenMetadataTest {
    @Test
    fun playingSongHasAlbumAndCover() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val token = SessionToken(ctx, ComponentName(ctx, SonoraPlaybackService::class.java))
        var future: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
        inst.runOnMainSync { future = MediaController.Builder(ctx, token).buildAsync() }
        val c = future!!.get(10, java.util.concurrent.TimeUnit.SECONDS)
        try {
            inst.runOnMainSync { c.play() }
            var tries = 0
            var hasArt = false
            while (tries++ < 40) {
                Thread.sleep(250)
                inst.runOnMainSync { hasArt = c.mediaMetadata.artworkData != null || c.mediaMetadata.artworkUri != null }
                if (hasArt) break
            }
            // The heart follows within a second of the song starting.
            tries = 0
            var ready = false
            while (tries++ < 20 && !ready) {
                Thread.sleep(250)
                inst.runOnMainSync { ready = c.isPlaying && c.customLayout.isNotEmpty() }
            }
            var title: CharSequence? = null
            var album: CharSequence? = null
            var playing = false
            var buttons = 0
            inst.runOnMainSync {
                title = c.mediaMetadata.title
                album = c.mediaMetadata.albumTitle
                playing = c.isPlaying
                buttons = c.customLayout.size
            }
            android.util.Log.i("LOCKSCREEN", "playing=$playing title=${title != null} album=${album != null} art=$hasArt buttons=$buttons")
            assumeTrue("nothing to resume", title != null)
            assertNotNull(album)
            assertTrue(hasArt)
            assertTrue("heart button", buttons == 1)
        } finally {
            inst.runOnMainSync {
                c.pause()
                c.release()
            }
        }
    }
}
