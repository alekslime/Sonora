package com.sonora.data

import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore

/**
 * Lookup tables derived from one library scan, built once and reused.
 *
 * Liked songs, history, playlists, stats and virtual queues all turn
 * track keys back into songs. Before the index each lookup walked
 * every track in the library, and several ran on every recomposition,
 * so big libraries paid O(tracks) many times a second. Now the walk
 * happens once per scan and lookups are hash hits.
 *
 * The cache is keyed by list identity: a rescan produces a new list
 * and therefore a fresh index; the same list always gets the same one.
 */
class LibraryIndex private constructor(val albums: List<Album>) {

    /** Every track in album/track order. */
    val entries: List<LikedEntry>

    /** Canonical key -> position in [entries]. */
    private val positionByKey: HashMap<String, Int>

    init {
        val list = ArrayList<LikedEntry>(albums.sumOf { it.tracks.size })
        val map = HashMap<String, Int>(list.size * 2)
        albums.forEach { album ->
            album.tracks.indices.forEach { index ->
                val key = LikedStore.keyFor(album, index)
                // First occurrence wins, matching the old linear scans
                // for resolve; resolveOrdered used last-wins, but keys
                // are unique per track in practice (content URIs).
                if (key !in map) map[key] = list.size
                list += LikedEntry(album, index)
            }
        }
        entries = list
        positionByKey = map
    }

    fun entryFor(key: String): LikedEntry? = positionByKey[key]?.let { entries[it] }

    /** Keys in the given order, vanished songs dropped. */
    fun resolveOrdered(keys: List<String>): List<LikedEntry> = keys.mapNotNull(::entryFor)

    /** Keys in library (album/track) order, vanished songs dropped. */
    fun resolveInLibraryOrder(keys: Collection<String>): List<LikedEntry> {
        if (keys.isEmpty()) return emptyList()
        val positions = IntArray(keys.size)
        var n = 0
        for (key in keys) {
            val pos = positionByKey[key] ?: continue
            positions[n++] = pos
        }
        positions.sort(0, n)
        val out = ArrayList<LikedEntry>(n)
        var last = -1
        for (i in 0 until n) {
            val pos = positions[i]
            if (pos != last) out += entries[pos]
            last = pos
        }
        return out
    }

    /** Every song, title A-Z (case-insensitive). */
    val songsByTitle: List<LikedEntry> by lazy {
        entries.sortedBy { it.album.tracks[it.trackIndex].title.lowercase() }
    }

    /** Artists A-Z with their albums in library order. */
    val artists: List<ArtistEntry> by lazy {
        albums.groupBy { it.artist }
            .map { (name, list) ->
                ArtistEntry(name = name, albums = list, songCount = list.sumOf { it.tracks.size })
            }
            .sortedBy { it.name.lowercase() }
    }

    private val albumsByCredit: Map<String, List<Album>> by lazy {
        val out = HashMap<String, MutableList<Album>>()
        for (album in albums) for (track in album.tracks) {
            for (key in Credits.everyone(track.artist ?: album.artist, track.title)) {
                val list = out.getOrPut(key) { mutableListOf() }
                if (list.lastOrNull() !== album) list += album
            }
        }
        out
    }

    /** Other artists' albums and compilations with a song by, or with, [artist]. */
    fun appearsOn(artist: String): List<Album> {
        val key = LibraryCheck.artistKey(artist)
        return albumsByCredit[key].orEmpty().filter { LibraryCheck.artistKey(it.artist) != key }
    }

    val artistByName: Map<String, ArtistEntry> by lazy { artists.associateBy { it.name } }

    companion object {
        @Volatile
        private var last: LibraryIndex? = null

        fun of(albums: List<Album>): LibraryIndex {
            last?.let { if (it.albums === albums) return it }
            return LibraryIndex(albums).also { last = it }
        }
    }
}
