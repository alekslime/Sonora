package com.sonora.auto

import com.sonora.data.Album
import com.sonora.data.Track
import com.sonora.nowplaying.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSearchTest {
    private fun album(id: String, title: String, artist: String, vararg songs: String) = Album(
        id = id, title = title, artist = artist, year = 2001, label = "",
        tracks = songs.mapIndexed { i, t -> Track(i + 1, t, 300_000L, uri = "content://audio/$id/$i") },
        artSeed = id.hashCode().toLong(),
    )

    private val src = AutoSource(
        albums = listOf(
            album("1", "Lateralus", "TOOL", "Parabol", "Parabola", "Schism", "Lateralus"),
            album("2", "Ænima", "TOOL", "Stinkfist", "Eulogy"),
            album("3", "From Mars to Sirius", "Gojira", "Ocean Planet", "Backbone"),
            album("4", "Master of Puppets", "Metallica", "Battery", "Master of Puppets"),
        ),
        liked = setOf("content://audio/3/1"),
        history = emptyList(),
        playlists = listOf(Playlist("p1", "Drive", listOf("content://audio/4/0", "content://audio/2/1"))),
    )

    private fun find(q: String, focus: VoiceRequest.Focus? = null, artist: String? = null, album: String? = null, title: String? = null, playlist: String? = null) =
        VoiceSearch.find(VoiceRequest(q, focus, artist, album, title, playlist), src)

    private fun AutoPlay.song() = album.tracks[index].title

    @Test fun albumFocusPicksTheAlbumNotTheSongOfTheSameName() {
        val play = find("Lateralus", VoiceRequest.Focus.ALBUM, album = "Lateralus")!!
        assertEquals("Lateralus", play.album.title)
        assertEquals(0, play.index)
        val song = find("Lateralus", VoiceRequest.Focus.SONG, title = "Lateralus")!!
        assertEquals(3, song.index)
    }

    @Test fun songFocusUsesTheArtistHint() {
        assertEquals("Master of Puppets", find("master of puppets", VoiceRequest.Focus.SONG, title = "Master of Puppets", artist = "Metallica")!!.song())
    }

    @Test fun artistFocusShufflesTheArtist() {
        val play = find("tool", VoiceRequest.Focus.ARTIST, artist = "Tool")!!
        assertTrue(play.shuffle)
        assertEquals(6, play.album.tracks.size)
    }

    @Test fun likedAndPlaylistsByName() {
        assertEquals(1, find("my liked songs")!!.album.tracks.size)
        assertEquals(1, find("favorites", VoiceRequest.Focus.PLAYLIST, playlist = "favorites")!!.album.tracks.size)
        assertEquals(listOf("Battery", "Eulogy"), find("drive playlist", VoiceRequest.Focus.PLAYLIST)!!.album.tracks.map { it.title })
        assertEquals(listOf("Battery", "Eulogy"), find("drive")!!.album.tracks.map { it.title })
    }

    @Test fun accentsPunctuationAndByAreForgiven() {
        assertEquals("Ænima", find("aenima")!!.album.title)
        assertEquals("Backbone", find("backbone by gojira")!!.song())
        assertEquals("From Mars to Sirius", find("from mars to sirius")!!.album.title)
    }

    @Test fun nothingSaidShufflesEverything() {
        val play = find("")!!
        assertTrue(play.shuffle)
        assertEquals(10, play.album.tracks.size)
    }

    @Test fun unknownMusicFindsNothing() {
        assertNull(find("taylor swift"))
        assertNull(find("zz", VoiceRequest.Focus.ALBUM, album = "zz"))
    }

    @Test fun wrongFocusStillFallsBackToTheWords() {
        assertEquals("Stinkfist", find("stinkfist", VoiceRequest.Focus.ALBUM, album = "stinkfist")!!.song())
    }
}
