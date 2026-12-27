package com.sonora.nowplaying

import kotlin.math.ln
import kotlin.random.Random

/**
 * Shuffle orders. Every song plays once before any repeats, the same
 * artist is kept apart where the queue allows, liked songs tend to come
 * up sooner, and album shuffle plays whole albums in a random order. Pure.
 */
object ShufflePlan {

    data class Item(val id: Int, val artist: String, val album: String, val liked: Boolean)

    /** How much sooner a liked song tends to come up. */
    const val LIKED_WEIGHT = 2.0
    /** How far ahead to look for a song by someone else. */
    private const val LOOKAHEAD = 12

    /** A song order; [current] (if given) is left out, the queue's song playing now. */
    fun songs(items: List<Item>, current: Int?, random: Random = Random.Default): List<Int> {
        val pool = items.filter { it.id != current }
        // Weighted random order (Efraimidis-Spirakis): smaller keys first.
        val weighted = pool.map { item ->
            val u = random.nextDouble().coerceAtLeast(1e-12)
            item to -ln(u) / (if (item.liked) LIKED_WEIGHT else 1.0)
        }.sortedBy { it.second }.map { it.first }.toMutableList()
        val lastArtist = items.firstOrNull { it.id == current }?.artist
        return spreadArtists(weighted, lastArtist).map { it.id }
    }

    /** Albums in a random order, each in queue order, starting away from [currentAlbum]. */
    fun albums(items: List<Item>, current: Int?, random: Random = Random.Default): List<Int> {
        val currentAlbum = items.firstOrNull { it.id == current }?.album
        val groups = items.filter { it.id != current }.groupBy { it.album }
        val order = groups.keys.shuffled(random).sortedBy { if (it == currentAlbum) 1 else 0 }
        return order.flatMap { album -> groups.getValue(album).map { it.id } }
    }

    /**
     * Takes the first song whose artist differs from the last one, looking
     * a little ahead. An artist with half or more of what is left goes now,
     * or its songs would bunch up at the end.
     */
    private fun spreadArtists(queue: MutableList<Item>, startAfter: String?): List<Item> {
        val out = ArrayList<Item>(queue.size)
        var last = startAfter
        val left = HashMap<String, Int>()
        queue.forEach { left.merge(it.artist.lowercase(), 1, Int::plus) }
        while (queue.isNotEmpty()) {
            val crowded = left.entries.maxByOrNull { it.value }
                ?.takeIf { it.value * 2 >= queue.size && !it.key.equals(last, ignoreCase = true) }?.key
            val pick = crowded?.let { name -> queue.indexOfFirst { it.artist.lowercase() == name } }?.takeIf { it >= 0 }
                ?: (0 until minOf(LOOKAHEAD, queue.size)).firstOrNull { !queue[it].artist.equals(last, ignoreCase = true) }
                ?: 0
            val item = queue.removeAt(pick)
            left.merge(item.artist.lowercase(), -1, Int::plus)
            out += item
            last = item.artist
        }
        return out
    }
}
