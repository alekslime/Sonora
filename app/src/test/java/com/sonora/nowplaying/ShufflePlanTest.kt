package com.sonora.nowplaying

import com.sonora.nowplaying.ShufflePlan.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShufflePlanTest {
    private fun items(): List<Item> = buildList {
        var id = 0
        for ((artist, album, count) in listOf(Triple("TOOL", "Lateralus", 6), Triple("Gojira", "Mars", 4), Triple("Mastodon", "Leviathan", 3))) {
            repeat(count) { add(Item(id++, artist, album, liked = false)) }
        }
    }

    @Test fun everySongOnceAndNotTheCurrentOne() {
        val order = ShufflePlan.songs(items(), current = 3, Random(1))
        assertEquals(12, order.size)
        assertEquals(order.size, order.toSet().size)
        assertFalse(3 in order)
    }

    @Test fun sameArtistIsKeptApartWhenPossible() {
        val all = items()
        repeat(50) { seed ->
            val order = ShufflePlan.songs(all, current = null, Random(seed)).map { id -> all[id].artist }
            val repeats = order.zipWithNext().count { (a, b) -> a == b }
            // 6 TOOL songs among 13: at most a couple of unavoidable neighbours.
            assertTrue("seed $seed: $order", repeats <= 1)
        }
    }

    @Test fun firstSongIsBySomeoneElseThanTheCurrent() {
        val all = items()
        repeat(30) { seed -> assertTrue(all[ShufflePlan.songs(all, current = 0, Random(seed)).first()].artist != "TOOL") }
    }

    @Test fun likedSongsComeUpSooner() {
        val all = List(40) { Item(it, "A$it", "B$it", liked = it < 10) }
        var likedInFirstTen = 0
        repeat(200) { seed -> likedInFirstTen += ShufflePlan.songs(all, null, Random(seed)).take(10).count { it < 10 } }
        // Unweighted this would average 2.5 of 10; doubled weight gives clearly more.
        assertTrue("avg ${likedInFirstTen / 200.0}", likedInFirstTen / 200.0 > 3.5)
    }

    @Test fun albumShufflePlaysWholeAlbumsInOrder() {
        val all = items()
        val order = ShufflePlan.albums(all, current = 0, Random(7))
        assertEquals(12, order.size)
        val albums = order.map { all[it].album }
        // Each album is one unbroken run, and the playing album comes last.
        assertEquals(3, albums.zipWithNext().count { (a, b) -> a != b } + 1)
        assertEquals("Lateralus", albums.last())
        val lateralus = order.filter { all[it].album == "Lateralus" }
        assertEquals(lateralus.sorted(), lateralus)
    }
}
