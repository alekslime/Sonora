package com.sonora.playback

import com.sonora.data.Album
import com.sonora.data.Track
import com.sonora.detail.Sides

/** Whether the record starts turning with a song, and stops with it. */
data class VinylEdge(val starts: Boolean, val stops: Boolean)

/**
 * Where the record starts and stops. A song on its own (shuffle, liked
 * songs, a playlist) does both. Songs that follow each other on an album
 * run on, wherever they are played from: the record only stops after the
 * last song of each side, and starts with the first. Pure.
 */
object VinylEdges {

    /** By song address, for everything in [queue]. */
    fun of(queue: Album, shuffled: Boolean, library: List<Album>): Map<String, VinylEdge> {
        val records = HashMap<String, Record?>()
        val byId by lazy { library.associateBy { it.id } }
        fun record(id: String) = records.getOrPut(id) { (byId[id] ?: queue.takeIf { it.id == id })?.let(::Record) }

        /** [b] comes right after [a] on the same side of the same record. */
        fun runsOn(a: Track, b: Track): Boolean {
            val id = a.albumId ?: queue.id
            if (shuffled || id != (b.albumId ?: queue.id)) return false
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
