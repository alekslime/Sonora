package com.sonora.data

import org.junit.Assert.assertEquals
import org.junit.Test

class M3uTest {
    private val library = listOf(
        M3uCandidate("k1", "Schism.mp3", "Music/Metal/Tool/Schism.mp3", "Schism", "TOOL"),
        M3uCandidate("k2", "02 Parabola.flac", "Music/Metal/Tool/02 Parabola.flac", "Parabola", "TOOL"),
        M3uCandidate("k3", "backbone.mp3", "Download/backbone.mp3", "Backbone", "Gojira"),
        M3uCandidate("k4", "Stinkfist.m4a", "Music/Stinkfist.m4a", "Stinkfist", "TOOL"),
    )

    @Test fun readsExtendedPlaylists() {
        val entries = M3u.parse("\uFEFF#EXTM3U\r\n#EXTINF:405,TOOL - Schism\r\nMusic/Metal/Tool/Schism.mp3\r\n\r\n# comment\r\nC:\\Music\\backbone.mp3\r\n")
        assertEquals(2, entries.size)
        assertEquals(M3uEntry("Music/Metal/Tool/Schism.mp3", "Schism", "TOOL", 405), entries[0])
        assertEquals("backbone.mp3", entries[1].fileName)
        assertEquals(null, entries[1].title)
    }

    @Test fun writesWhatItReads() {
        val entries = listOf(M3uEntry("/storage/emulated/0/Music/Schism.mp3", "Schism", "TOOL", 405))
        assertEquals(entries, M3u.parse(M3u.write(entries)))
    }

    @Test fun matchesByPathNameAndTags() {
        val keys = M3u.match(
            listOf(
                M3uEntry("/storage/emulated/0/Music/Metal/Tool/Schism.mp3"), // full path
                M3uEntry("D:\\Rips\\02 Parabola.flac"), // same file name from a PC
                M3uEntry("x/y/z.mp3", "Backbone", "Gojira"), // tags only
                M3uEntry("Stinkfist.ogg"), // file name with another extension: title
                M3uEntry("nothing.mp3", "Unknown", "Nobody"),
            ),
            library,
        )
        assertEquals(listOf("k1", "k2", "k3", "k4"), keys)
    }

    @Test fun safeFileNames() {
        assertEquals("Drive time.m3u8", M3u.fileNameFor("Drive: time?"))
        assertEquals("Playlist.m3u8", M3u.fileNameFor("///"))
    }
}
