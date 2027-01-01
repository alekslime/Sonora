package com.sonora.playback

import com.sonora.data.Album
import com.sonora.data.Track
import com.sonora.detail.Sides

/** Whether the record starts turning with a song, and stops with it. */
data class VinylEdge(val starts: Boolean, val stops: Boolean)

/**
 * Where the record starts and stops. Played as an album, it only starts
 * with the first song of each side and stops after the last. Anywhere
 * else (an artist's songs, a playlist, liked songs, shuffle) every song
 * is on its own and does both, also next to its album neighbours. Pure.
 */
object VinylEdges {

    /** By song address, for everything in [queue]; [asAlbums] when records are being played in their own order. */
    fun of(queue: Album, asAlbums: Boolean, library: List<Album>): Map<String, VinylEdge> {
        val records = HashMap<String, Record?>()
        val byId by lazy { library.associateBy { it.id } }
        fun record(id: String) = records.getOrPut(id) { (byId[id] ?: queue.takeIf { it.id == id })?.let(::Record) }

        /** [b] comes right after [a] on the same side of the same record. */
        fun runsOn(a: Track, b: Track): Boolean {
            val id = a.albumId ?: queue.id
            if (!asAlbums || id != (b.albumId ?: queue.id)) return false
            val record = record(id) ?: return false
            val at = record.places[a.uri] ?: return false
            return record.places[b.uri] == at + 1 && record.sides.startingAt(at + 1) == null
        }

        val out = HashMap<String, VinylEdge>(queue.tracks.size * 2)
        var ranOn = false
        queue.tracks.forEachIndexed { i, track ->
            val next = queue.tracks.getOrNull(i + 1)
            val runsOn = next != null && runsOn(track, next)
            val uri = track.uri
            // A favorite part starts and ends in the middle of its song.
            if (uri != null && !track.isPart) {
                val old = out[uri]
                out[uri] = VinylEdge(!ranOn || old?.starts == true, !runsOn || old?.stops == true)
            }
            ranOn = runsOn
        }
        return out
    }

    private class Record(album: Album) {
        val sides = Sides.of(album.tracks.map { it.disc })
        val places: Map<String?, Int> = album.tracks.withIndex().associate { (i, t) -> t.uri to i }
    }
}
