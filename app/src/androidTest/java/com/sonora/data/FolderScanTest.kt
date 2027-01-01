package com.sonora.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The real scan fills in folders and the tree has something in it. */
@RunWith(AndroidJUnit4::class)
class FolderScanTest {
    @Test
    fun realLibraryHasFolders() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val albums = runBlocking { MediaLibrary.scanLibrary(ctx.contentResolver)!! }
        val withFolder = albums.sumOf { a -> a.tracks.count { it.folder != null } }
        val tree = FolderTree.build(albums)
        android.util.Log.i("FolderScan", "songs with folder=$withFolder top=" + tree.children.joinToString { "${it.name}(${it.totalSongs}; ${it.children.size} sub)" })
        assertTrue(withFolder > 0)
        assertTrue(tree.children.isNotEmpty())
    }
}
