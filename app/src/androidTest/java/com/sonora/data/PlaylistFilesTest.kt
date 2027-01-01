package com.sonora.data

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.Playlist
import com.sonora.nowplaying.PlaylistsStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Export a playlist to a file and import it back: the same songs return. */
@RunWith(AndroidJUnit4::class)
class PlaylistFilesTest {
    @Test
    fun roundTrip(): Unit = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val albums = MediaLibrary.scanLibrary(ctx.contentResolver)!!
        val keys = LibraryIndex.of(albums).entries.take(3).map { LikedStore.keyFor(it.album, it.trackIndex) }
        val file = File(ctx.cacheDir, "roundtrip.m3u8")
        val written = PlaylistFiles.export(ctx, Uri.fromFile(file), Playlist("t", "Round trip", keys), albums)
        assertEquals(3, written)
        val text = file.readText()
        assertTrue(text, text.startsWith("#EXTM3U") && text.contains("/storage/"))
        // The store may be saving to the app's real data: put it back after.
        val before = PlaylistsStore.lists
        try {
            PlaylistsStore.replace(emptyList())
            val back = PlaylistFiles.import(ctx, Uri.fromFile(file), albums)!!
            assertEquals(keys, back.playlist.keys)
            assertEquals("roundtrip", back.playlist.name)
        } finally {
            PlaylistsStore.replace(before)
            file.delete()
        }
    }
}
