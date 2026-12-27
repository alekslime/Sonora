package com.sonora.auto

import android.content.ComponentName
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sonora.playback.SonoraPlaybackService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/** Browses the service the way the car does. Never starts playback. */
@RunWith(AndroidJUnit4::class)
class AutoBrowseTest {

    @Test
    fun carCanBrowseTheLibrary() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val token = SessionToken(context, ComponentName(context, SonoraPlaybackService::class.java))
        val instr = InstrumentationRegistry.getInstrumentation()
        lateinit var browser: MediaBrowser
        instr.runOnMainSync { }
        val future = MediaBrowser.Builder(context, token).buildAsync()
        browser = future.get(10, TimeUnit.SECONDS)
        try {
            fun children(id: String) = callMain { browser.getChildren(id, 0, 500, null) }.get(30, TimeUnit.SECONDS).value!!
            val root = callMain { browser.getLibraryRoot(null) }.get(10, TimeUnit.SECONDS)
            assertEquals("root", root.value!!.mediaId)
            val tabs = children("root").map { it.mediaMetadata.title.toString() }
            assertEquals(listOf("Recent", "Albums", "Artists", "Playlists"), tabs)
            val albums = children("albums")
            assertTrue("albums: ${albums.size}", albums.isNotEmpty())
            val first = albums.first()
            val songs = children(first.mediaId)
            assertTrue("songs in ${first.mediaMetadata.title}", songs.isNotEmpty())
            val artists = children("artists")
            assertTrue(artists.isNotEmpty())
            assertTrue(children(artists.first().mediaId).first().mediaMetadata.title!!.startsWith("Shuffle"))
            assertEquals("Liked songs", children("playlists").first().mediaMetadata.title.toString())
            // Covers are served (to Spindle itself here; the car is allow-listed).
            val art = first.mediaMetadata.artworkUri!!
            context.contentResolver.openInputStream(art)!!.use { assertTrue(it.readBytes().size > 1000) }
            android.util.Log.i("AutoBrowseTest", "albums=${albums.size} artists=${artists.size} first=${first.mediaMetadata.title} songs=${songs.size}")
        } finally {
            instr.runOnMainSync { browser.release() }
        }
    }

    private fun <T> callMain(block: () -> T): T {
        var out: Any? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync { out = block() }
        @Suppress("UNCHECKED_CAST")
        return out as T
    }
}
