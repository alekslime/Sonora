package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BookmarksTest {
    @Before
    fun clear() {
        BookmarkStore.replace(emptyList())
        BookmarkStore.cancelPart()
    }

    @Test
    fun momentsAndPartsRoundTrip() {
        BookmarkStore.addMoment("k1", 61_000L, now = 5L)
        BookmarkStore.startPart("k1", 90_000L)
        val part = BookmarkStore.endPart("k1", 125_000L, now = 6L)!!
        BookmarkStore.rename(part.id, "the solo\u001Fwith\nnoise")
        val back = BookmarkStore.decode(BookmarkStore.encode())
        assertEquals(BookmarkStore.items.map { it.copy(label = it.label.replace('\u001F', ' ').replace('\n', ' ')) }, back)
        assertEquals(listOf(false, true), back.map { it.isPart })
        assertEquals("the solo with noise", back[1].label)
    }

    @Test
    fun partEndsInEitherOrderAndNeedsTwoSeconds() {
        BookmarkStore.startPart("k1", 100_000L)
        assertNull(BookmarkStore.endPart("k1", 101_000L))
        assertNull(BookmarkStore.endPart("other", 150_000L))
        val part = BookmarkStore.endPart("k1", 80_000L)!!
        assertEquals(80_000L, part.startMs)
        assertEquals(100_000L, part.endMs)
        assertNull(BookmarkStore.marking)
    }

    @Test
    fun badLinesAreSkippedNotFatal() {
        val good = "id1\u001Fk\u001F1000\u001F-1\u001F0\u001F"
        val list = BookmarkStore.decode("garbage\n$good\nid2\u001Fk\u001Fx\u001F-1\u001F0\u001F")
        assertEquals(1, list.size)
        assertTrue(!list[0].isPart)
    }

    @Test
    fun partsBecomeAQueueThatCarriesTheirBounds() {
        val album = Album(
            id = "a", title = "Lateralus", artist = "Tool", year = 2001, label = "",
            tracks = listOf(Track(1, "Parabol", 183_000L, uri = "u1"), Track(2, "Parabola", 363_000L, uri = "u2")),
            artSeed = 1L,
        )
        val key = LikedStore.keyFor(album, 1)
        BookmarkStore.startPart(key, 30_000L)
        val part = BookmarkStore.endPart(key, 95_000L)!!
        BookmarkStore.addMoment(key, 10_000L)
        val resolved = FavoriteParts.resolve(BookmarkStore.items, listOf(album))
        assertEquals(1, resolved.size)
        val queue = FavoriteParts.album(FavoriteParts.QUEUE_ALL, "Favorite parts", resolved)!!
        val track = queue.tracks.single()
        assertEquals("u2", track.uri)
        assertEquals(30_000L, track.partStartMs)
        assertEquals(95_000L, track.partEndMs)
        assertTrue(track.isPart && queue.isReal)
        assertEquals(key, track.originKey)
        assertEquals(part.id, BookmarkStore.items.first { it.isPart }.id)
    }
}
