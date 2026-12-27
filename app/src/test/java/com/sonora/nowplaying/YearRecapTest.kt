package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class YearRecapTest {
    private val lateralus = Album("a1", "Lateralus", "TOOL", 2001, "", listOf(
        Track(1, "Schism", 400_000L, uri = "u1"), Track(2, "Parabola", 360_000L, uri = "u2"),
    ), artSeed = 1L)
    private val mars = Album("a2", "From Mars to Sirius", "Gojira", 2005, "", listOf(Track(1, "Backbone", 250_000L, uri = "u3")), artSeed = 2L)
    private val library = listOf(lateralus, mars)
    private val today = LocalDate.of(2026, 12, 27)

    private fun lifetime(days: Map<String, Int>) = StatsData(
        plays = 9, ms = 3_000_000L,
        artists = mapOf("TOOL" to 7, "Gojira" to 2),
        tracks = mapOf("u1" to 4, "u2" to 3, "u3" to 2),
        dayPlays = days,
    )

    @Test fun firstYearUsesTheLifetimeTotals() {
        val r = YearRecapBuilder.build(2026, YearCounts(plays = 1), lifetime(mapOf("2026-12-20" to 4, "2026-12-21" to 2, "2026-12-22" to 3, "2026-12-25" to 0)), library, today)!!
        assertEquals(9, r.plays)
        assertEquals("TOOL", r.topArtists.first().name)
        assertEquals("Schism", r.topSongs.first().entry.album.tracks[r.topSongs.first().entry.trackIndex].title)
        assertEquals("Lateralus" to 7, r.topAlbum!!.first.title to r.topAlbum!!.second)
        assertEquals(3, r.daysListened)
        assertEquals(LocalDate.of(2026, 12, 20) to 4, r.busiestDay)
        assertEquals(3, r.longestStreak)
        assertTrue(r.soFar)
    }

    @Test fun laterYearsUseTheirOwnCounters() {
        val days = mapOf("2026-12-30" to 2, "2027-01-02" to 1)
        val counts = YearCounts(plays = 1, ms = 250_000L, artists = mapOf("Gojira" to 1), tracks = mapOf("u3" to 1))
        val r = YearRecapBuilder.build(2027, counts, lifetime(days), library, LocalDate.of(2027, 1, 3))!!
        assertEquals(1, r.plays)
        assertEquals("Gojira", r.topArtists.single().name)
        assertEquals(1, r.daysListened)
    }

    @Test fun noListeningNoRecap() {
        assertNull(YearRecapBuilder.build(2026, null, StatsData(0, 0L, emptyMap(), emptyMap()), library, today))
    }

    @Test fun streaks() {
        val d = { s: String -> LocalDate.parse(s) }
        assertEquals(0, YearRecapBuilder.longestStreak(emptyList()))
        assertEquals(2, YearRecapBuilder.longestStreak(listOf(d("2026-01-01"), d("2026-01-02"), d("2026-01-05"))))
        assertEquals(3, YearRecapBuilder.longestStreak(listOf(d("2026-12-31"), d("2026-12-29"), d("2026-12-30"))))
    }
}
