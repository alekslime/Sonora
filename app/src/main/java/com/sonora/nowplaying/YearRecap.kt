package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.LibraryIndex
import java.time.LocalDate

/** A song in the recap with its play count. */
data class RecapSong(val entry: LikedEntry, val plays: Int)

/** A year in music, ready to show. */
data class YearRecap(
    val year: Int,
    val plays: Int,
    val ms: Long,
    val daysListened: Int,
    val topArtists: List<ArtistCount>,
    val topSongs: List<RecapSong>,
    /** The album whose songs were played most, with those plays. */
    val topAlbum: Pair<Album, Int>?,
    val busiestDay: Pair<LocalDate, Int>?,
    /** Most days in a row with at least one play. */
    val longestStreak: Int,
    /** True while the year is still going. */
    val soFar: Boolean,
)

/**
 * Builds the year in music from the counters. The per-year counters
 * started with this feature; before that only lifetime totals exist, so
 * when every recorded day falls inside [year] the lifetime totals stand in
 * (they are that year's listening). Pure.
 */
object YearRecapBuilder {

    fun build(
        year: Int,
        counts: YearCounts?,
        lifetime: StatsData,
        library: List<Album>,
        today: LocalDate = LocalDate.now(),
    ): YearRecap? {
        val days = lifetime.dayPlays.mapNotNull { (k, n) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { it to n } }
            .filter { it.first.year == year && it.second > 0 }
        val lifetimeIsThisYear = lifetime.dayPlays.keys.all { it.startsWith("$year-") } && lifetime.plays > (counts?.plays ?: 0)
        val source = if (lifetimeIsThisYear) YearCounts(lifetime.plays, lifetime.ms, lifetime.artists, lifetime.tracks) else counts
        if (source == null || source.plays <= 0) return null

        val index = LibraryIndex.of(library)
        val songs = source.tracks.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .mapNotNull { (key, n) -> index.entryFor(key)?.let { RecapSong(it, n) } }
        val albumPlays = HashMap<String, Int>()
        songs.forEach { albumPlays.merge(it.entry.album.id, it.plays, Int::plus) }
        val topAlbum = albumPlays.maxByOrNull { it.value }?.let { (id, n) -> songs.first { it.entry.album.id == id }.entry.album to n }

        return YearRecap(
            year = year,
            plays = source.plays,
            ms = source.ms,
            daysListened = days.size,
            topArtists = source.artists.entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(5).map { ArtistCount(it.key, it.value) },
            topSongs = songs.take(5),
            topAlbum = topAlbum,
            busiestDay = days.maxWithOrNull(compareBy<Pair<LocalDate, Int>> { it.second }.thenBy { it.first }),
            longestStreak = longestStreak(days.map { it.first }),
            soFar = year == today.year,
        )
    }

    fun longestStreak(days: List<LocalDate>): Int {
        val sorted = days.distinct().sorted()
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in sorted) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = maxOf(best, run)
            prev = d
        }
        return best
    }
}
