package com.sonora.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditsTest {
    private fun row(artist: String, albumArtist: String? = null, track: Int = 1, title: String = "Song $track", albumId: Long = 7L) =
        AudioRow(track + albumId * 100, title, artist, "Album $albumId", albumId, 0, track, 1000L, "content://media/$albumId/$track", albumArtist = albumArtist)

    private fun artistOf(vararg artists: String) = Credits.albumArtist(artists.map { row(it) })

    @Test fun aGuestDoesNotMakeACompilation() {
        assertEquals("TOOL", artistOf("TOOL", "TOOL", "TOOL feat. Somebody"))
        assertEquals("TOOL", artistOf("TOOL feat. A", "TOOL ft. B", "TOOL (featuring C)"))
        assertEquals("TOOL", artistOf("TOOL", "TOOL & Somebody", "TOOL, Another"))
    }

    @Test fun mostSongsDecideWithoutATag() {
        assertEquals("Gojira", artistOf("Gojira", "Gojira", "Someone Else"))
        assertEquals(Credits.VARIOUS, artistOf("A", "B", "C"))
        assertEquals(Credits.VARIOUS, artistOf("A", "A", "B", "C"))
    }

    @Test fun theAlbumArtistTagWins() {
        assertEquals("DJ", Credits.albumArtist(listOf(row("A", "DJ"), row("B", "DJ"), row("C", "DJ"))))
        assertEquals(Credits.VARIOUS, Credits.albumArtist(listOf(row("A", "Various Artists"), row("A", "Various Artists"))))
    }

    @Test fun songsDecideTheSpelling() {
        assertEquals("Gojira", Credits.albumArtist(listOf(row("Gojira", "GOJIRA"), row("Gojira", "GOJIRA"))))
    }

    @Test fun namesWithFeatInThemStay() {
        assertEquals("Little Feat", Credits.lead("Little Feat"))
        assertEquals("Daft Punk", Credits.lead("Daft Punk"))
        assertEquals("!!!", artistOf("!!!", "!!!"))
        assertEquals("Unknown artist", artistOf("", ""))
        // A longer name that merely starts the same is someone else.
        assertEquals(Credits.VARIOUS, artistOf("Sun", "Sunn O)))"))
    }

    @Test fun anEditedArtistOutranksTheTag() {
        val rows = listOf(row("Wrong", "Wrong", 1), row("Wrong", "Wrong", 2))
        val edits = rows.associate { it.uri to TagEdit(artist = "Right") }
        assertEquals("Right", MediaLibrary.groupIntoAlbums(TagEdits.apply(rows, edits)).single().artist)
    }

    @Test fun renamingAnAlbumKeepsItsGuestSongs() {
        val rows = listOf(row("TOOL", null, 1), row("TOOL feat. X", null, 2), row("Y", "TOOL", 3))
        val edits = rows.associate { it.uri to TagEdit(album = "Lateralus") }
        assertEquals(3, MediaLibrary.groupIntoAlbums(TagEdits.apply(rows, edits)).single().tracks.size)
    }

    @Test fun discsSortAndStayOnTheTrack() {
        val rows = listOf(row("A", track = 2001), row("A", track = 2), row("A", track = 1001), row("A", track = 1003))
        val tracks = MediaLibrary.groupIntoAlbums(rows).single().tracks
        assertEquals(listOf(1, 2, 3, 1), tracks.map { it.number })
        assertEquals(listOf(1, 0, 1, 2), tracks.map { it.disc })
    }

    @Test fun appearsOnFindsGuestSpotsAndCompilations() {
        val albums = MediaLibrary.groupIntoAlbums(
            listOf(
                row("TOOL", albumId = 1L),
                row("Other", track = 1, albumId = 2L), row("Other feat. Tool", track = 2, albumId = 2L),
                row("Tool", "Various Artists", 1, albumId = 3L), row("B", "Various Artists", 2, albumId = 3L),
                row("Third", track = 1, title = "Song (feat. TOOL & X)", albumId = 4L),
                row("Toolbox", albumId = 5L),
            ),
        )
        val on = LibraryIndex.of(albums).appearsOn("TOOL").map { it.id }
        assertEquals(setOf("media-2", "media-3", "media-4"), on.toSet())
        assertTrue(LibraryIndex.of(albums).appearsOn("Toolbox").isEmpty())
    }
}
