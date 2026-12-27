package com.sonora.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TagEditsTest {
    private fun row(id: Long, title: String, artist: String, album: String, albumId: Long) =
        AudioRow(id, title, artist, album, albumId, 0, id.toInt(), 1000L, "content://media/$id")

    @Test fun editsApplyAndRegroup() {
        val rows = listOf(row(1, "a", "X", "Download", 7), row(2, "b", "Y", "Download", 7), row(3, "c", "Z", "Other", 8))
        val edits = mapOf(
            "content://media/1" to TagEdit(title = "Schism", artist = "TOOL", album = "Lateralus"),
            "content://media/3" to TagEdit(artist = "TOOL", album = "Lateralus"),
        )
        val albums = MediaLibrary.groupIntoAlbums(TagEdits.apply(rows, edits))
        val lateralus = albums.single { it.title == "Lateralus" }
        assertEquals(listOf("Schism", "c"), lateralus.tracks.map { it.title })
        assertEquals("TOOL", lateralus.artist)
        assertEquals(listOf("b"), albums.single { it.title == "Download" }.tracks.map { it.title })
    }

    @Test fun codecRoundTrips() {
        val edits = mapOf("content://1" to TagEdit("Schism", null, "Lateralus"), "content://2" to TagEdit(artist = "Gojira"))
        assertEquals(edits, TagEdits.decode(TagEdits.encode(edits)))
        assertEquals(emptyMap<String, TagEdit>(), TagEdits.decode("broken"))
    }

    @Test fun cleanupDropsVideoJunk() {
        val s = TagCleanup.suggest("TOOL - Schism (Official Video)", "ToolVEVO", "Download")!!
        assertEquals("Schism", s.title)
        assertEquals("TOOL", s.artist)
        assertNull(s.album)
    }

    @Test fun cleanupFixesTopicChannels() {
        val s = TagCleanup.suggest("Backbone", "Gojira - Topic", "From Mars to Sirius")!!
        assertNull(s.title)
        assertEquals("Gojira", s.artist)
    }

    @Test fun cleanupSplitsWhenArtistIsUnknown() {
        val s = TagCleanup.suggest("Mastodon - Blood and Thunder [HD] | lyrics", "<unknown>", "x")!!
        assertEquals("Blood and Thunder", s.title)
        assertEquals("Mastodon", s.artist)
    }

    @Test fun leavesRealDashTitlesAlone() {
        // "Parabol - Parabola" style titles by a real artist stay as they are.
        assertNull(TagCleanup.suggest("Interlude - Part 2", "TOOL", "Lateralus"))
        assertTrue(TagCleanup.suggest("Schism (Remastered 2021)", "TOOL", "Lateralus")!!.title == "Schism")
    }
}
