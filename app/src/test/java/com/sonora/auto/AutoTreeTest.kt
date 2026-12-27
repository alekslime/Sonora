package com.sonora.auto

import com.sonora.data.Album
import com.sonora.data.Track
import com.sonora.nowplaying.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoTreeTest {
    private fun album(id: String, title: String, artist: String, vararg songs: String) = Album(
        id = id, title = title, artist = artist, year = 2001, label = "",
        tracks = songs.mapIndexed { i, t -> Track(i + 1, t, 300_000L, uri = "content://audio/$id/$i") },
        artSeed = id.hashCode().toLong(), artUri = "content://audio/$id/0",
    )

    private val lateralus = album("1", "Lateralus", "TOOL", "Parabol", "Parabola", "Schism")
    private val aenima = album("2", "Ænima", "TOOL", "Stinkfist", "Eulogy")
    private val mars = album("3", "From Mars to Sirius", "Gojira", "Ocean Planet", "Backbone")
    private val src = AutoSource(
        albums = listOf(lateralus, aenima, mars),
        liked = setOf("content://audio/3/1", "content://audio/1/2"),
        history = listOf("content://audio/2/0", "content://audio/1/1"),
        playlists = listOf(Playlist("p1", "drive", listOf("content://audio/3/0", "content://audio/2/1"))),
    )

    @Test fun rootHasFourTabs() {
        assertEquals(listOf("Recent", "Albums", "Artists", "Playlists"), AutoTree.children(AutoTree.ROOT, src).map { it.title })
    }

    @Test fun albumsAreBrowsableAndPlayable() {
        val rows = AutoTree.children(AutoTree.ALBUMS, src)
        assertEquals(3, rows.size)
        assertTrue(rows.all { it.browsable && it.playable })
    }

    @Test fun albumOpensToItsSongsAndPlaysFromThePick() {
        val songs = AutoTree.children(AutoTree.albumId(lateralus), src)
        assertEquals(listOf("Parabol", "Parabola", "Schism"), songs.map { it.title })
        val play = AutoTree.resolve(songs[2].id, src)!!
        assertEquals("Lateralus", play.album.title)
        assertEquals(2, play.index)
    }

    @Test fun playlistsStartWithLikedSongs() {
        val rows = AutoTree.children(AutoTree.PLAYLISTS, src)
        assertEquals(listOf("Liked songs", "drive"), rows.map { it.title })
        val liked = AutoTree.resolve(AutoTree.LIKED, src)!!
        assertEquals(2, liked.album.tracks.size)
        val drive = AutoTree.children(rows[1].id, src)
        assertEquals(listOf("Ocean Planet", "Eulogy"), drive.map { it.title })
        assertEquals("From Mars to Sirius", drive[0].artAlbum?.title)
    }

    @Test fun recentKeepsHistoryOrder() {
        assertEquals(listOf("Stinkfist", "Parabola"), AutoTree.children(AutoTree.RECENT, src).map { it.title })
    }

    @Test fun artistOffersShuffleThenAlbums() {
        val rows = AutoTree.children(AutoTree.artistId("TOOL"), src)
        assertEquals("Shuffle TOOL", rows[0].title)
        assertEquals(setOf("Lateralus", "Ænima"), rows.drop(1).map { it.title }.toSet())
        val play = AutoTree.resolve(rows[0].id, src)!!
        assertTrue(play.shuffle)
        assertEquals(5, play.album.tracks.size)
    }

    @Test fun voiceSearchFindsArtistAlbumAndSong() {
        assertEquals("Lateralus", AutoTree.search("lateralus", src)!!.album.title)
        val song = AutoTree.search("schism", src)!!
        assertEquals(2, song.index)
        val artist = AutoTree.search("Gojira", src)!!
        assertTrue(artist.shuffle)
        val loose = AutoTree.search("backbone by gojira", src)!!
        assertEquals("Backbone", loose.album.tracks[loose.index].title)
        assertNotNull(AutoTree.search("", src))
        assertNull(AutoTree.search("taylor swift", src))
    }

    @Test fun emptyLibraryExplainsWhatToDo() {
        val empty = AutoSource(emptyList(), emptySet(), emptyList(), emptyList())
        val rows = AutoTree.shown(AutoTree.ALBUMS, empty)
        assertEquals("No music found", rows.single().title)
        assertTrue(!rows.single().playable && !rows.single().browsable)
        assertEquals(4, AutoTree.shown(AutoTree.ROOT, empty).size)
    }

    @Test fun emptyRecentSaysSo() {
        val fresh = src.copy(history = emptyList())
        assertEquals("Nothing played yet", AutoTree.shown(AutoTree.RECENT, fresh).single().title)
        assertEquals(3, AutoTree.shown(AutoTree.ALBUMS, fresh).size)
    }

    @Test fun unknownIdsResolveToNothing() {
        assertNull(AutoTree.resolve("album:nope", src))
        assertNull(AutoTree.resolve("t|9|album:1", src))
        assertTrue(AutoTree.children("garbage", src).isEmpty())
    }
}
