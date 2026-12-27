package com.sonora.nowplaying

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import com.sonora.data.Track
import java.util.UUID

/**
 * A spot in a song worth coming back to: a moment ([endMs] null), or a
 * favorite part from [startMs] to [endMs]. [key] is the song's library key
 * ([LikedStore.keyFor]), so bookmarks survive rescans like likes do.
 */
data class Bookmark(
    val id: String,
    val key: String,
    val startMs: Long,
    val endMs: Long? = null,
    val label: String = "",
    val createdAt: Long = 0L,
) {
    val isPart: Boolean get() = endMs != null
}

/** Bookmarks and favorite parts, plus the part being marked right now. */
object BookmarkStore {
    /** Shortest favorite part: anything less is a slip of the finger. */
    const val MIN_PART_MS = 2_000L
    private const val FIELD = '\u001F'

    var items by mutableStateOf<List<Bookmark>>(emptyList())
        private set

    /** A favorite part whose start is set and whose end is not yet: (song key, start). */
    var marking by mutableStateOf<Pair<String, Long>?>(null)
        private set

    fun replace(list: List<Bookmark>) {
        items = list.distinctBy { it.id }
    }

    fun forKey(key: String): List<Bookmark> = items.filter { it.key == key }.sortedBy { it.startMs }

    fun addMoment(key: String, atMs: Long, now: Long = System.currentTimeMillis()): Bookmark {
        val mark = Bookmark(UUID.randomUUID().toString(), key, atMs.coerceAtLeast(0L), null, "", now)
        items = items + mark
        return mark
    }

    fun startPart(key: String, atMs: Long) {
        marking = key to atMs.coerceAtLeast(0L)
    }

    fun cancelPart() {
        marking = null
    }

    /**
     * Ends the part being marked at [atMs] on song [key]. Null (and still
     * marking) when it is another song or too short; the ends may come in
     * either order.
     */
    fun endPart(key: String, atMs: Long, now: Long = System.currentTimeMillis()): Bookmark? {
        val (markKey, from) = marking ?: return null
        if (markKey != key) return null
        val start = minOf(from, atMs).coerceAtLeast(0L)
        val end = maxOf(from, atMs)
        if (end - start < MIN_PART_MS) return null
        val part = Bookmark(UUID.randomUUID().toString(), key, start, end, "", now)
        items = items + part
        marking = null
        return part
    }

    fun rename(id: String, label: String) {
        items = items.map { if (it.id == id) it.copy(label = label.trim()) else it }
    }

    fun remove(id: String) {
        items = items.filterNot { it.id == id }
    }

    fun encode(list: List<Bookmark> = items): String = list.joinToString("\n") { b ->
        listOf(b.id, b.key, b.startMs, b.endMs ?: -1L, b.createdAt, scrub(b.label)).joinToString(FIELD.toString())
    }

    /** Empty when blank; malformed lines are skipped so one bad line loses nothing else. */
    fun decode(raw: String?): List<Bookmark> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split("\n").mapNotNull { line ->
            val f = line.split(FIELD)
            if (f.size != 6) return@mapNotNull null
            val start = f[2].toLongOrNull() ?: return@mapNotNull null
            val end = f[3].toLongOrNull() ?: return@mapNotNull null
            if (f[0].isBlank() || f[1].isBlank() || start < 0L) return@mapNotNull null
            Bookmark(f[0], f[1], start, end.takeIf { it > start }, f[5], f[4].toLongOrNull() ?: 0L)
        }
    }

    private fun scrub(text: String) = text.replace(FIELD, ' ').replace('\n', ' ')
}

/**
 * Favorite parts as a queue: each part becomes a queue track that carries
 * its bounds ([Track.partStartMs], [Track.partEndMs]); the orchestrator
 * starts each at its start and moves on at its end.
 */
object FavoriteParts {
    const val QUEUE_ALL = "queue/parts/all"

    /** Queue title; the app sets the translated one. */
    @Volatile var title = "Favorite parts"
    fun queueOne(id: String) = "queue/parts/one/$id"

    /** Parts in library order (by song, then by start), resolved against [albums]. */
    fun resolve(parts: List<Bookmark>, albums: List<Album>): List<Pair<Bookmark, LikedEntry>> {
        val index = com.sonora.data.LibraryIndex.of(albums)
        return parts.filter { it.isPart }
            .mapNotNull { b -> index.entryFor(b.key)?.let { b to it } }
    }

    fun album(id: String, title: String, parts: List<Pair<Bookmark, LikedEntry>>): Album? {
        val first = parts.firstOrNull() ?: return null
        return Album(
            id = id,
            title = title,
            artist = "",
            year = 0,
            label = "Spindle",
            tracks = parts.mapIndexed { i, (b, entry) ->
                val track = entry.album.tracks[entry.trackIndex]
                Track(
                    number = i + 1,
                    title = b.label.ifBlank { track.title },
                    durationMs = track.durationMs,
                    uri = track.uri,
                    originKey = b.key,
                    artist = track.artist ?: entry.album.artist,
                    albumId = entry.album.id,
                    partStartMs = b.startMs,
                    partEndMs = b.endMs ?: 0L,
                )
            },
            artSeed = first.second.album.artSeed,
            artUri = first.second.album.artUri,
        )
    }

    /** Queue rebuild after process death; null when the parts are gone. */
    fun rebuild(id: String, albums: List<Album>, title: String): Album? = when {
        id == QUEUE_ALL -> album(id, title, resolve(BookmarkStore.items.sortedBy { it.createdAt }, albums))
        id.startsWith("queue/parts/one/") -> {
            val bid = id.removePrefix("queue/parts/one/")
            album(id, title, resolve(BookmarkStore.items.filter { it.id == bid }, albums))
        }
        else -> null
    }
}
