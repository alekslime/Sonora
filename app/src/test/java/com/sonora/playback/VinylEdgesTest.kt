package com.sonora.playback

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VinylEdgesTest {
    private fun album(id: String, songs: Int, disc: (Int) -> Int = { 0 }) =
        Album(id, id, "TOOL", 0, "", List(songs) { Track(it + 1, "$it", 200_000L, uri = "$id/$it", disc = disc(it)) }, 1L)

    private fun queue(vararg songs: Pair<Album, Int>) = Album(
        "queue/liked", "Liked", "", 0, "", songs.map { (a, i) -> a.tracks[i].copy(albumId = a.id, disc = 0) }, 1L,
    )

    /** "|" where the record starts or stops, e.g. "|0 1|". */
    private fun draw(queue: Album, library: List<Album>, asAlbums: Boolean = true): String {
        val edges = VinylEdges.of(queue, asAlbums, library)
        return queue.tracks.joinToString(" ") { t ->
            val e = edges.getValue(t.uri!!)
            (if (e.starts) "|" else "") + t.title + (if (e.stops) "|" else "")
        }
    }

    @Test fun albumsStopOnlyAtTheEndOfASide() {
        val a = album("a", 6)
        assertEquals("|0 1 2| |3 4 5|", draw(a, listOf(a)))
    }

    @Test fun everyDiscHasItsOwnSides() {
        val a = album("a", 8) { if (it < 4) 1 else 2 }
        assertEquals("|0 1| |2 3| |4 5| |6 7|", draw(a, listOf(a)))
    }

    @Test fun anEpIsOneSide() {
        val a = album("a", 3)
        assertEquals("|0 1 2|", draw(a, listOf(a)))
    }

    @Test fun songsOnTheirOwnStartAndStop() {
        val a = album("a", 6)
        val b = album("b", 6)
        assertEquals("|0| |4| |2|", draw(queue(a to 0, b to 4, a to 2), listOf(a, b), asAlbums = false))
        assertEquals("|0| |1| |2| |3| |4| |5|", draw(a, listOf(a), asAlbums = false))
    }

    @Test fun anArtistsSongsEachStartAndStopButAlbumShuffleRunsOn() {
        val a = album("a", 6)
        val b = album("b", 6)
        val songs = queue(a to 1, a to 2, a to 3, a to 4, b to 0, b to 1)
        assertEquals("|1| |2| |3| |4| |0| |1|", draw(songs, listOf(a, b), asAlbums = false))
        assertEquals("|1 2| |3 4| |0 1|", draw(songs, listOf(a, b)))
    }

    @Test fun aSongQueuedIntoAnAlbumBreaksIt() {
        val a = album("a", 6)
        val b = album("b", 6)
        val edited = a.copy(tracks = a.tracks.toMutableList().apply { add(1, b.tracks[5].copy(albumId = "b")) })
        assertEquals("|0| |5| |1 2| |3 4 5|", draw(edited, listOf(a, b)))
    }

    @Test fun favoritePartsAreLeftAlone() {
        val a = album("a", 6)
        val part = a.copy(id = "queue/parts/all", tracks = listOf(a.tracks[0].copy(partStartMs = 5_000, partEndMs = 9_000, albumId = "a")))
        assertNull(VinylEdges.of(part, true, listOf(a))["a/0"])
    }
}
