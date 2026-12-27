package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlbumResumeTest {
    // Three 5-minute songs.
    private val album = Album("alb", "Live at Wacken", "Band", 2019, "", (1..3).map { Track(it, "Song $it", 300_000L, uri = "u$it") }, 1L)

    @Test
    fun keepsTheSpotWhenLeftPartWay() {
        val m = AlbumResume.left(emptyMap(), album, 1, 42_000L, now = 5L)
        assertEquals(ResumePoint(1, 42_000L, 5L), m["alb"])
    }

    @Test
    fun barelyStartedKeepsTheOlderSpot() {
        val old = mapOf("alb" to ResumePoint(2, 10_000L, 1L))
        assertEquals(old, AlbumResume.left(old, album, 0, 20_000L, now = 9L))
        assertNull(AlbumResume.left(emptyMap(), album, 0, 59_000L, now = 9L)["alb"])
    }

    @Test
    fun finishingForgetsIt() {
        val old = mapOf("alb" to ResumePoint(1, 10_000L, 1L))
        assertNull(AlbumResume.left(old, album, 2, 250_000L, now = 9L)["alb"])
    }

    @Test
    fun mixedQueuesAreNotAlbums() {
        val queue = album.copy(id = "queue/liked")
        assertEquals(emptyMap<String, ResumePoint>(), AlbumResume.left(emptyMap(), queue, 1, 100_000L, now = 1L))
    }

    @Test
    fun keepsTheNewestHundred() {
        var m = emptyMap<String, ResumePoint>()
        for (i in 0 until 105) m = AlbumResume.left(m, album.copy(id = "a$i"), 1, 0L, now = i.toLong())
        assertEquals(AlbumResume.MAX_ALBUMS, m.size)
        assertNull(m["a0"])
        assertEquals(ResumePoint(1, 0L, 104L), m["a104"])
    }

    @Test
    fun savedSpotsRoundTrip() {
        val m = mapOf("x" to ResumePoint(3, 12_345L, 99L), "y" to ResumePoint(0, 61_000L, 100L))
        assertEquals(m, AlbumResume.decode(AlbumResume.encode(m)))
        assertEquals(emptyMap<String, ResumePoint>(), AlbumResume.decode("junk"))
    }
}
