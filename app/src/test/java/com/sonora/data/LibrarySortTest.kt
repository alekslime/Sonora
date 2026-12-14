package com.sonora.data

import com.sonora.nowplaying.LikedEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySortTest {

    private fun album(id: String, title: String, artist: String, year: Int, vararg tracks: Track) =
        Album(id = id, title = title, artist = artist, year = year, label = "L", tracks = tracks.toList(), artSeed = 1L)

    private val albums = listOf(
        album("a", "banana", "Zed", 1999, Track(1, "x", 60_000L)),
        album("b", "Apple", "ann", 2005, Track(1, "y", 600_000L)),
        album("c", "cherry", "Ann", 0, Track(1, "z", 180_000L)),
    )

    @Test
    fun albumsByTitleIgnoreCase() {
        assertEquals(
            listOf("Apple", "banana", "cherry"),
            LibrarySort.albums(albums, AlbumSort.TITLE).map { it.title },
        )
    }

    @Test
    fun albumsByArtistThenYearThenTitle() {
        // "ann" and "Ann" are the same artist; the older (unknown=0) first.
        assertEquals(
            listOf("cherry", "Apple", "banana"),
            LibrarySort.albums(albums, AlbumSort.ARTIST).map { it.title },
        )
    }

    @Test
    fun albumsByYearNewestFirstUnknownLast() {
        assertEquals(
            listOf("Apple", "banana", "cherry"),
            LibrarySort.albums(albums, AlbumSort.YEAR).map { it.title },
        )
    }

    private fun entries() = albums.flatMap { a -> a.tracks.indices.map { LikedEntry(a, it) } }

    @Test
    fun songsByLongestFirst() {
        assertEquals(
            listOf("y", "z", "x"),
            LibrarySort.songs(entries(), SongSort.LONGEST).map { it.album.tracks[it.trackIndex].title },
        )
    }

    @Test
    fun songsByArtistUseTrackArtistOverAlbumArtist() {
        val va = album(
            "v", "Mix", "Various artists", 2001,
            Track(1, "first", 1000L, artist = "Zulu"),
            Track(2, "second", 1000L, artist = "Alpha"),
        )
        val all = listOf(LikedEntry(va, 0), LikedEntry(va, 1))
        assertEquals(
            listOf("second", "first"),
            LibrarySort.songs(all, SongSort.ARTIST).map { it.album.tracks[it.trackIndex].title },
        )
        assertEquals("Alpha", artistOf(LikedEntry(va, 1)))
    }

    @Test
    fun artistsBySongCountThenName() {
        val list = listOf(
            ArtistEntry("b", emptyList(), 3),
            ArtistEntry("A", emptyList(), 3),
            ArtistEntry("c", emptyList(), 9),
        )
        assertEquals(listOf("c", "A", "b"), LibrarySort.artists(list, ArtistSort.SONGS).map { it.name })
        assertEquals(listOf("A", "b", "c"), LibrarySort.artists(list, ArtistSort.NAME).map { it.name })
    }

    @Test
    fun sectionsFollowTheSort() {
        assertEquals("1990s", LibrarySort.albumSection(albums[0], AlbumSort.YEAR))
        assertEquals("----", LibrarySort.albumSection(albums[2], AlbumSort.YEAR))
        assertEquals("Z", LibrarySort.albumSection(albums[0], AlbumSort.ARTIST))
        assertEquals("B", LibrarySort.albumSection(albums[0], AlbumSort.TITLE))
        assertEquals("#", initialOf("  9 lives"))
        assertEquals("#", initialOf(""))
        assertEquals("10+ min", LibrarySort.songSection(LikedEntry(albums[1], 0), SongSort.LONGEST))
    }
}
