package com.sonora.nowplaying

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Top-artist row. */
data class ArtistCount(val name: String, val plays: Int)

/** Render-ready lifetime totals. */
data class StatsSummary(
    val totalPlays: Int,
    val totalMs: Long,
    val topArtists: List<ArtistCount>,
    val topTrackKey: String?,
)

/** One calendar year's counters, for the year in music. */
data class YearCounts(
    val plays: Int = 0,
    val ms: Long = 0L,
    val artists: Map<String, Int> = emptyMap(),
    val tracks: Map<String, Int> = emptyMap(),
)

/** Decoded store contents including the per-day play counts. */
data class StatsData(
    val plays: Int,
    val ms: Long,
    val artists: Map<String, Int>,
    val tracks: Map<String, Int>,
    val dayPlays: Map<String, Int> = emptyMap(),
)

/**
 * M12 lifetime listening counters. Recorded alongside history on
 * every play; maps are capped so storage stays flat. Persisted
 * through [com.sonora.data.SonoraPrefs]; codec and summary are pure.
 */
object ListeningStats {

    const val MAX_ARTISTS = 100
    /** Songs whose plays and time are kept; enough that "never played" means it. */
    const val MAX_TRACKS = 2000
    const val MAX_DAYS = 365
    const val MAX_YEARS = 5
    const val MAX_YEAR_ARTISTS = 60
    const val MAX_YEAR_TRACKS = 120

    var totalPlays by mutableStateOf(0)
        private set

    var totalMs by mutableLongStateOf(0L)
        private set

    var artistPlays by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    var trackPlays by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    /** Plays per day ("YYYY-MM-DD"), capped for storage. */
    var dayPlays by mutableStateOf<Map<String, Int>>(emptyMap())
        private set

    /** Real time heard per song key ([ListenTracker]), capped like [trackPlays]. */
    var trackMs by mutableStateOf<Map<String, Long>>(emptyMap())
        private set

    /** Day ("YYYY-MM-DD") each song was last really played, for smart playlists. */
    var trackLastDay by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    /** Counters per calendar year, newest [MAX_YEARS] kept. Started with the year in music. */
    var years by mutableStateOf<Map<Int, YearCounts>>(emptyMap())
        private set

    fun replaceYears(counts: Map<Int, YearCounts>) {
        years = counts.entries.sortedByDescending { it.key }.take(MAX_YEARS).associate { it.key to it.value }
    }

    fun replace(
        plays: Int,
        ms: Long,
        artists: Map<String, Int>,
        tracks: Map<String, Int>,
        days: Map<String, Int> = emptyMap(),
    ) {
        totalPlays = plays.coerceAtLeast(0)
        totalMs = ms.coerceAtLeast(0L)
        artistPlays = cap(artists, MAX_ARTISTS)
        trackPlays = cap(tracks, MAX_TRACKS)
        dayPlays = cap(days, MAX_DAYS)
    }

    /**
     * Plays per day over the last [days], oldest-first, aligned to the
     * current calendar date.
     */
    fun playsByDay(days: Int = 7): List<Int> {
        val key = dayKey()
        return List(days) { i ->
            dayPlays[key.minusDays(i)] ?: 0
        }.asReversed()
    }

    /**
     * Plays per week for the last [weeks] weeks (oldest-first): each
     * entry sums the seven days of that week.
     */
    fun playsByWeek(weeks: Int = 6): List<Int> {
        val today = java.time.LocalDate.now()
        val out = mutableListOf<Int>()
        for (w in 0 until weeks) {
            val anchor = today.minusDays((w * 7).toLong())
            var sum = 0
            for (d in 0 until 7) {
                sum += dayPlays[anchor.minusDays(d.toLong()).toString()] ?: 0
            }
            out += sum
        }
        return out.asReversed()
    }

    fun replaceTrackMs(times: Map<String, Long>, lastDays: Map<String, String> = trackLastDay) {
        trackMs = capMs(times.filterValues { it > 0L })
        trackLastDay = capDays(lastDays)
    }

    fun reset() {
        totalPlays = 0
        totalMs = 0L
        trackMs = emptyMap()
        trackLastDay = emptyMap()
        artistPlays = emptyMap()
        trackPlays = emptyMap()
        dayPlays = emptyMap()
        years = emptyMap()
    }

    /** One play plus a song's full length: the demo clock, and tests. */
    fun record(artist: String, key: String, durationMs: Long) {
        recordPlay(artist, key)
        addListening(key, durationMs)
    }

    /** Real time heard, from [ListenTracker]: lifetime, this year and this song. */
    fun addListening(key: String, ms: Long) {
        if (ms <= 0L) return
        totalMs += ms
        trackMs = capMs(trackMs + (key to (trackMs[key] ?: 0L) + ms))
        val year = java.time.LocalDate.now().year
        val y = years[year] ?: YearCounts()
        replaceYears(years + (year to y.copy(ms = y.ms + ms)))
    }

    /** A song that was really heard ([ListenTracker] decides when). */
    fun recordPlay(artist: String, key: String) {
        totalPlays += 1
        val today = dayKey()
        trackLastDay = capDays(trackLastDay + (key to today))
        dayPlays = cap(dayPlays + (today to (dayPlays[today] ?: 0) + 1), MAX_DAYS)
        artistPlays = cap(artistPlays + (artist to (artistPlays[artist] ?: 0) + 1), MAX_ARTISTS)
        trackPlays = cap(trackPlays + (key to (trackPlays[key] ?: 0) + 1), MAX_TRACKS)
        val year = java.time.LocalDate.now().year
        val y = years[year] ?: YearCounts()
        replaceYears(
            years + (
                year to YearCounts(
                    plays = y.plays + 1,
                    ms = y.ms,
                    artists = cap(y.artists + (artist to (y.artists[artist] ?: 0) + 1), MAX_YEAR_ARTISTS),
                    tracks = cap(y.tracks + (key to (y.tracks[key] ?: 0) + 1), MAX_YEAR_TRACKS),
                )
            ),
        )
    }

    /** Year counters in their own store encoding (kept apart so older versions still read the rest). */
    fun encodeYears(counts: Map<Int, YearCounts> = years): String = buildList {
        counts.toSortedMap().forEach { (year, c) ->
            add("y$FIELD$year$FIELD${c.plays}$FIELD${c.ms}")
            c.artists.forEach { (name, n) -> add("ya$FIELD$year$FIELD${scrub(name)}$FIELD$n") }
            c.tracks.forEach { (key, n) -> add("yt$FIELD$year$FIELD${scrub(key)}$FIELD$n") }
        }
    }.joinToString("\n")

    /** Empty when blank; null when malformed. */
    fun decodeYears(raw: String?): Map<Int, YearCounts>? {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val out = HashMap<Int, YearCounts>()
            for (line in raw.split("\n")) {
                if (line.isBlank()) continue
                val f = line.split(FIELD)
                val year = f.getOrNull(1)?.toInt() ?: return null
                val cur = out[year] ?: YearCounts()
                out[year] = when (f[0]) {
                    "y" -> if (f.size == 4) cur.copy(plays = f[2].toInt(), ms = f[3].toLong()) else return null
                    "ya" -> if (f.size == 4) cur.copy(artists = cur.artists + (f[2] to f[3].toInt())) else return null
                    "yt" -> if (f.size == 4) cur.copy(tracks = cur.tracks + (f[2] to f[3].toInt())) else return null
                    else -> return null
                }
            }
            out
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** "YYYY-MM-DD" of the local current date. */
    fun dayKey(): String = java.time.LocalDate.now().toString()

    /** A [java.time.LocalDate] that is [daysAgo] days back. */
    private fun String.minusDays(daysAgo: Int): String =
        java.time.LocalDate.parse(this).minusDays(daysAgo.toLong()).toString()

    fun summary(): StatsSummary {
        val artists = artistPlays.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(3)
            .map { ArtistCount(it.key, it.value) }
        val topTrack = trackPlays.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .firstOrNull()?.key
        return StatsSummary(totalPlays, totalMs, artists, topTrack)
    }

    /** 7384000 -> "2h 3m"; under an hour -> "45m"; silent -> "0m". */
    fun formatDuration(ms: Long): String {
        val minutes = (ms.coerceAtLeast(0L) / 60_000L).toInt()
        if (minutes < 60) return "${minutes}m"
        return "${minutes / 60}h ${minutes % 60}m"
    }

    /** Per-song time: "45s" under a minute, else like [formatDuration]. */
    fun formatListen(ms: Long): String =
        if (ms in 0L until 60_000L) "${ms / 1000L}s" else formatDuration(ms)

    private fun cap(counts: Map<String, Int>, max: Int): Map<String, Int> {
        if (counts.size <= max) return counts
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(max)
            .associate { it.key to it.value }
    }

    private fun capMs(times: Map<String, Long>): Map<String, Long> {
        if (times.size <= MAX_TRACKS) return times
        return times.entries
            .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(MAX_TRACKS)
            .associate { it.key to it.value }
    }

    private fun capDays(days: Map<String, String>): Map<String, String> {
        if (days.size <= MAX_TRACKS) return days
        return days.entries.sortedByDescending { it.value }.take(MAX_TRACKS).associate { it.key to it.value }
    }

    /** Songs by real time heard, most first. */
    fun topByTime(count: Int): List<Pair<String, Long>> = trackMs.entries
        .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
        .take(count)
        .map { it.key to it.value }

    /** Per-song time and last-played day in their own store encoding: "key␟ms[␟day]". */
    fun encodeTrackMs(times: Map<String, Long> = trackMs, lastDays: Map<String, String> = trackLastDay): String =
        (times.keys + lastDays.keys).joinToString("\n") { key ->
            val day = lastDays[key]
            "${scrub(key)}$FIELD${times[key] ?: 0L}" + if (day != null) "$FIELD$day" else ""
        }

    /** Empty when blank; null when malformed. */
    fun decodeTrackMs(raw: String?): Map<String, Long>? = decodeTrack(raw)?.first

    /** Times and last-played days; null when malformed. */
    fun decodeTrack(raw: String?): Pair<Map<String, Long>, Map<String, String>>? {
        if (raw.isNullOrBlank()) return emptyMap<String, Long>() to emptyMap()
        val times = HashMap<String, Long>()
        val days = HashMap<String, String>()
        return try {
            for (line in raw.split("\n")) {
                if (line.isBlank()) continue
                val f = line.split(FIELD)
                if (f.size != 2 && f.size != 3) return null
                val ms = f[1].toLong()
                if (ms < 0L) return null
                if (ms > 0L) times[f[0]] = ms
                if (f.size == 3 && f[2].length == 10) days[f[0]] = f[2]
            }
            times to days
        } catch (_: NumberFormatException) {
            null
        }
    }

    private const val FIELD = '\u001F'

    fun encode(): String {
        val lines = mutableListOf("$totalPlays,$totalMs")
        artistPlays.forEach { (name, count) -> lines += "a$FIELD${scrub(name)}$FIELD$count" }
        trackPlays.forEach { (key, count) -> lines += "t$FIELD${scrub(key)}$FIELD$count" }
        dayPlays.forEach { (key, count) -> lines += "d$FIELD$key$FIELD$count" }
        return lines.joinToString("\n")
    }

    /** Null when blank or malformed, so callers fall back to zeros. */
    fun decode(raw: String?): StatsData? {
        if (raw.isNullOrBlank()) return null
        return try {
            val lines = raw.split("\n")
            val totals = lines[0].split(",")
            if (totals.size != 2) return null
            val artists = mutableMapOf<String, Int>()
            val tracks = mutableMapOf<String, Int>()
            val days = mutableMapOf<String, Int>()
            lines.drop(1).forEach { line ->
                if (line.isBlank()) return@forEach
                val fields = line.split(FIELD)
                if (fields.size != 3) return null
                val count = fields[2].toInt()
                if (count < 0) return null
                when (fields[0]) {
                    "a" -> artists[fields[1]] = count
                    "t" -> tracks[fields[1]] = count
                    "d" -> days[fields[1]] = count
                    else -> return null
                }
            }
            StatsData(totals[0].toInt(), totals[1].toLong(), artists, tracks, days)
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun scrub(text: String): String {
        return text.replace(FIELD, ' ').replace('\n', ' ')
    }
}
