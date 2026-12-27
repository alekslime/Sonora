package com.sonora.nowplaying

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album

/** Where an album was left: its song and the spot in it. */
data class ResumePoint(val trackIndex: Int, val positionMs: Long, val savedAt: Long)

/**
 * Resume where you stopped, per album: leaving an album part-way (for
 * another one) remembers the spot, and the album's page offers to carry
 * on from there. Finishing an album forgets it. Mixed queues (liked
 * songs, playlists, favorite parts) are not albums and are not kept.
 */
object AlbumResume {
    const val MIN_IN_MS = 60_000L
    const val MIN_LEFT_MS = 60_000L
    const val MAX_ALBUMS = 100
    private const val SEP = '\u001F'

    var points by mutableStateOf<Map<String, ResumePoint>>(emptyMap())
        private set

    fun replace(loaded: Map<String, ResumePoint>) {
        points = loaded
    }

    /** The spot to offer on [album]'s page, if it still fits the album. */
    fun pointFor(album: Album): ResumePoint? =
        points[album.id]?.takeIf { it.trackIndex in album.tracks.indices }

    /** [album] is being left at song [trackIndex], [positionMs] into it. */
    fun leave(album: Album, trackIndex: Int, positionMs: Long, now: Long = System.currentTimeMillis()) {
        points = left(points, album, trackIndex, positionMs, now)
    }

    fun forget(albumId: String) {
        points = points - albumId
    }

    internal fun left(
        current: Map<String, ResumePoint>,
        album: Album,
        trackIndex: Int,
        positionMs: Long,
        now: Long,
    ): Map<String, ResumePoint> {
        if (QueueIds.isQueue(album.id) || trackIndex !in album.tracks.indices) return current
        if (album.tracks.any { it.isPart }) return current
        val before = album.tracks.take(trackIndex).sumOf { it.durationMs.coerceAtLeast(0L) }
        val total = album.tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
        val heard = before + positionMs.coerceAtLeast(0L)
        return when {
            // Played to (nearly) the end: done with it.
            total - heard < MIN_LEFT_MS -> current - album.id
            // Barely started: keep any older spot.
            heard < MIN_IN_MS -> current
            else -> (current + (album.id to ResumePoint(trackIndex, positionMs, now)))
                .entries.sortedByDescending { it.value.savedAt }.take(MAX_ALBUMS)
                .associate { it.key to it.value }
        }
    }

    fun encode(map: Map<String, ResumePoint> = points): String =
        map.entries.joinToString("\n") { (id, p) -> "$id$SEP${p.trackIndex}$SEP${p.positionMs}$SEP${p.savedAt}" }

    fun decode(raw: String?): Map<String, ResumePoint> = raw.orEmpty().lineSequence().mapNotNull { line ->
        val parts = line.split(SEP)
        if (parts.size != 4 || parts[0].isEmpty()) return@mapNotNull null
        val index = parts[1].toIntOrNull() ?: return@mapNotNull null
        val position = parts[2].toLongOrNull() ?: return@mapNotNull null
        val at = parts[3].toLongOrNull() ?: return@mapNotNull null
        parts[0] to ResumePoint(index, position, at)
    }.toMap()
}
