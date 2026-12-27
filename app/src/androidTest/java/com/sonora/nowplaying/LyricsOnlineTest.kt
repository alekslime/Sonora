package com.sonora.nowplaying

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** A real LRCLIB lookup: a well-known song is found synced, a made-up one is not, and both answers are saved. */
@RunWith(AndroidJUnit4::class)
class LyricsOnlineTest {
    @Test
    fun findsAndRemembers(): Unit = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue("needs a connection", LyricsOnline.isOnline(ctx))
        val songs = listOf("Metallica" to "Enter Sandman", "Zzqx Nonband" to "Qqzz Unsong 4471")
        try {
            val found = LyricsOnline.lookUp(ctx, songs[0].first, songs[0].second, "Metallica", 331_000L)
            assertTrue("$found", found is LyricsResult.Found && found.lyrics.synced)
            val missing = LyricsOnline.lookUp(ctx, songs[1].first, songs[1].second, null, 200_000L)
            assertEquals(LyricsResult.NotFound, missing)
            // Saved: answered again without the network.
            assertTrue(LyricsOnline.cached(ctx, songs[0].first, songs[0].second) is LyricsResult.Found)
            assertEquals(LyricsResult.NotFound, LyricsOnline.cached(ctx, songs[1].first, songs[1].second))
        } finally {
            songs.forEach { (artist, title) -> File(File(ctx.filesDir, "lyrics"), LyricsOnline.keyFor(artist, title) + ".lrc").delete() }
        }
    }
}
