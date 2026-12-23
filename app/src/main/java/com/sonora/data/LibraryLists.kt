package com.sonora.data

import com.sonora.nowplaying.LikedEntry

/**
 * M12 library-wide lists derived from the scan. Pure.
 */
object LibraryLists {

    /** Every track in the library, sorted by title. Cached per scan. */
    fun allSongs(albums: List<Album>): List<LikedEntry> = LibraryIndex.of(albums).songsByTitle

    /** Artists A-Z with their albums in library order. Cached per scan. */
    fun artists(albums: List<Album>): List<ArtistEntry> = LibraryIndex.of(albums).artists

    /** An artist's songs in album/track order. */
    fun artistSongs(entry: ArtistEntry): List<LikedEntry> {
        return entry.albums.flatMap { album ->
            album.tracks.indices.map { LikedEntry(album, it) }
        }
    }
}

/** Album ordering for the Library Albums pane. */
enum class AlbumSort(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    YEAR("Year"),
    RECENT("Recently added"),
}

/** Track ordering for the Library Tracks pane. */
enum class SongSort(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    LONGEST("Longest"),
}

/** Artist ordering for the Library Artists pane. */
enum class ArtistSort(val label: String) {
    NAME("A-Z"),
    SONGS("Most songs"),
}

/** Performing artist of a track: its own tag, else the album artist. */
fun artistOf(entry: LikedEntry): String {
    return entry.album.tracks[entry.trackIndex].artist ?: entry.album.artist
}

/** Sort key: case-insensitive so "apple" never lands after "Zebra". */
private fun String.key(): String = lowercase()

/** Section letter for rails and bubbles; digits and symbols share "#". */
fun initialOf(text: String): String {
    val c = text.trim().firstOrNull() ?: return "#"
    return if (c.isLetter()) c.uppercase() else "#"
}

object LibrarySort {

    fun albums(albums: List<Album>, sort: AlbumSort): List<Album> = when (sort) {
        AlbumSort.TITLE -> albums.sortedWith(compareBy({ it.title.key() }, { it.artist.key() }))
        AlbumSort.ARTIST -> albums.sortedWith(
            compareBy({ it.artist.key() }, { it.year }, { it.title.key() }),
        )
        // Newest first; unknown years (0) sink to the bottom.
        AlbumSort.YEAR -> albums.sortedWith(
            compareByDescending<Album> { it.year }.thenBy { it.title.key() },
        )
        AlbumSort.RECENT -> recentlyAdded(albums)
    }

    /** Newest additions first; ties (one import) keep title order. */
    fun recentlyAdded(albums: List<Album>): List<Album> = albums.sortedWith(
        compareByDescending<Album> { it.addedAt }.thenBy { it.title.key() },
    )

    fun songs(entries: List<LikedEntry>, sort: SongSort): List<LikedEntry> = when (sort) {
        SongSort.TITLE -> entries.sortedBy { it.album.tracks[it.trackIndex].title.key() }
        SongSort.ARTIST -> entries.sortedWith(
            compareBy(
                { artistOf(it).key() },
                { it.album.title.key() },
                { it.album.tracks[it.trackIndex].number },
            ),
        )
        SongSort.ALBUM -> entries.sortedWith(
            compareBy({ it.album.title.key() }, { it.album.tracks[it.trackIndex].number }),
        )
        SongSort.LONGEST -> entries.sortedByDescending { it.album.tracks[it.trackIndex].durationMs }
    }

    fun artists(entries: List<ArtistEntry>, sort: ArtistSort): List<ArtistEntry> = when (sort) {
        ArtistSort.NAME -> entries.sortedBy { it.name.key() }
        ArtistSort.SONGS -> entries.sortedWith(
            compareByDescending<ArtistEntry> { it.songCount }.thenBy { it.name.key() },
        )
    }

    /** Fast-scroller bubble text for an album under the active sort. */
    fun albumSection(album: Album, sort: AlbumSort): String = when (sort) {
        AlbumSort.TITLE -> initialOf(album.title)
        AlbumSort.ARTIST -> initialOf(album.artist)
        AlbumSort.YEAR -> if (album.year > 0) "${album.year / 10 * 10}s" else "----"
        AlbumSort.RECENT -> addedSection(album.addedAt)
    }

    /** "This week", "This month", or "Mar 2025" for the scroller bubble. */
    private fun addedSection(addedAt: Long): String {
        if (addedAt <= 0L) return "----"
        val days = (System.currentTimeMillis() / 1000 - addedAt) / 86_400L
        return when {
            days < 7 -> "This week"
            days < 31 -> "This month"
            else -> java.time.Instant.ofEpochSecond(addedAt)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy"))
        }
    }

    fun songSection(entry: LikedEntry, sort: SongSort): String = when (sort) {
        SongSort.TITLE -> initialOf(entry.album.tracks[entry.trackIndex].title)
        SongSort.ARTIST -> initialOf(artistOf(entry))
        SongSort.ALBUM -> initialOf(entry.album.title)
        SongSort.LONGEST -> "${entry.album.tracks[entry.trackIndex].durationMs / 60_000L}+ min"
    }

    fun artistSection(entry: ArtistEntry, sort: ArtistSort): String = when (sort) {
        ArtistSort.NAME -> initialOf(entry.name)
        ArtistSort.SONGS -> "${entry.songCount} songs"
    }
}

/** An artist with their albums; cover art comes from the first album. */
data class ArtistEntry(
    val name: String,
    val albums: List<Album>,
    val songCount: Int,
)
