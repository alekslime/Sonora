package com.sonora.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderTreeTest {
    private var n = 0
    private fun album(title: String, folder: String?, vararg songs: String) = Album(
        id = "a${++n}", title = title, artist = "X", year = 0, label = "",
        tracks = songs.mapIndexed { i, t -> Track(i + 1, t, 1000L, uri = "content://$n/$i", folder = folder) },
        artSeed = n.toLong(),
    )

    @Test fun normalizesBothSources() {
        assertEquals("Music/Metal", FolderTree.normalize("Music/Metal/", fromFilePath = false))
        assertEquals("Music/Metal", FolderTree.normalize("/storage/emulated/0/Music/Metal/x.mp3", fromFilePath = true))
        assertEquals("Music", FolderTree.normalize("/storage/1A2B-3C4D/Music/song.flac", fromFilePath = true))
        assertNull(FolderTree.normalize("", fromFilePath = false))
        assertNull(FolderTree.normalize("/storage/emulated/0/x.mp3", fromFilePath = true))
    }

    @Test fun lonelyFoldersAreJoined() {
        val root = FolderTree.build(listOf(
            album("Lateralus", "Music/Metal/Tool", "Schism", "Parabola"),
            album("Mars", "Music/Metal/Gojira", "Backbone"),
        ))
        // Music holds only Metal: one row, saying where it is.
        assertEquals(listOf("Metal"), root.children.map { it.name })
        val metal = root.children.single()
        assertEquals("Music", metal.within)
        assertEquals("Music/Metal", metal.path)
        assertEquals(listOf("Gojira", "Tool"), metal.children.map { it.name })
        assertEquals(3, metal.totalSongs)
    }

    @Test fun foldersWithSongsAreNotJoined() {
        val root = FolderTree.build(listOf(
            album("Loose", "Download", "Song A"),
            album("Lateralus", "Download/Tool", "Schism"),
        ))
        val download = root.children.single()
        assertEquals("Download", download.name)
        assertEquals(listOf("Song A"), download.songs.map { it.album.tracks[it.trackIndex].title })
        assertEquals(listOf("Tool"), download.children.map { it.name })
        assertEquals(listOf("Song A", "Schism"), download.allSongs.map { it.album.tracks[it.trackIndex].title })
    }

    @Test fun findsFoldersAlsoThroughJoins() {
        val root = FolderTree.build(listOf(album("Lateralus", "Music/Metal/Tool", "Schism"), album("Mars", "Music/Metal/Gojira", "Backbone")))
        assertEquals("Tool", FolderTree.find(root, "Music/Metal/Tool")?.name)
        assertEquals("Music/Metal", FolderTree.find(root, "Music")?.path)
        assertNull(FolderTree.find(root, "Pictures"))
    }

    @Test fun deepChainsShowTheLastFolderAndWhereItIs() {
        val root = FolderTree.build(listOf(album("Voice", "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio", "a")))
        val row = root.children.single()
        assertEquals("WhatsApp Audio", row.name)
        assertEquals("Android/media/com.whatsapp/WhatsApp/Media", row.within)
    }

    @Test fun songsWithoutAFolderAreLeftOut() {
        val root = FolderTree.build(listOf(album("Old", null, "x")))
        assertEquals(0, root.children.size)
    }
}
