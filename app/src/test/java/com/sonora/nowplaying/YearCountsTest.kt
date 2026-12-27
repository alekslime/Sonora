package com.sonora.nowplaying

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YearCountsTest {
    @After fun clean() = ListeningStats.reset()

    @Test fun playsCountTowardThisYear() {
        ListeningStats.reset()
        ListeningStats.record("TOOL", "k1", 400_000L)
        ListeningStats.record("TOOL", "k2", 300_000L)
        ListeningStats.record("Gojira", "k1", 400_000L)
        val year = ListeningStats.years.getValue(java.time.LocalDate.now().year)
        assertEquals(3, year.plays)
        assertEquals(1_100_000L, year.ms)
        assertEquals(mapOf("TOOL" to 2, "Gojira" to 1), year.artists)
        assertEquals(2, year.tracks["k1"])
    }

    @Test fun encodingRoundTrips() {
        val years = mapOf(
            2025 to YearCounts(10, 3_000_000L, mapOf("TOOL" to 7), mapOf("content://1" to 4)),
            2026 to YearCounts(2, 500_000L, mapOf("Gojira" to 2), emptyMap()),
        )
        assertEquals(years, ListeningStats.decodeYears(ListeningStats.encodeYears(years)))
    }

    @Test fun blankIsNoneAndJunkIsRejected() {
        assertEquals(emptyMap<Int, YearCounts>(), ListeningStats.decodeYears(null))
        assertNull(ListeningStats.decodeYears("y\u001Fnope\u001F1\u001F2"))
    }

    @Test fun onlyTheNewestYearsAreKept() {
        ListeningStats.replaceYears((2015..2026).associateWith { YearCounts(plays = it) })
        assertEquals((2022..2026).toSet(), ListeningStats.years.keys)
    }
}
