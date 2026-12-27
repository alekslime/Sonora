package com.sonora.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ListenTrackerTest {
    private var now = 0L
    private val listened = mutableListOf<Pair<String, Long>>()
    private val played = mutableListOf<String>()
    private lateinit var tracker: ListenTracker

    @Before
    fun setUp() {
        now = 1_000L
        listened.clear()
        played.clear()
        tracker = ListenTracker(
            clock = { now },
            onListen = { _, key, ms -> listened += key to ms },
            onPlay = { _, key -> played += key },
        )
    }

    /** Plays for [ms] with position updates every second. */
    private fun play(ms: Long) {
        var left = ms
        while (left > 0) {
            val step = minOf(1_000L, left)
            now += step
            left -= step
            tracker.tick()
        }
    }

    private fun total(key: String) = listened.filter { it.first == key }.sumOf { it.second }

    @Test
    fun skippedSongCountsItsSecondsButNoPlay() {
        tracker.start("a", "Artist", 300_000L)
        tracker.setPlaying(true)
        play(5_000L)
        tracker.start("b", "Artist", 300_000L)
        assertEquals(5_000L, total("a"))
        assertEquals(emptyList<String>(), played)
    }

    @Test
    fun songIsPlayedAfterThirtySecondsOnce() {
        tracker.start("a", "Artist", 300_000L)
        tracker.setPlaying(true)
        play(29_000L)
        assertEquals(emptyList<String>(), played)
        play(2_000L)
        play(60_000L)
        assertEquals(listOf("a"), played)
    }

    @Test
    fun shortSongIsPlayedAtHalfItsLength() {
        tracker.start("a", "Artist", 40_000L)
        tracker.setPlaying(true)
        play(20_000L)
        assertEquals(listOf("a"), played)
    }

    @Test
    fun pausedTimeDoesNotCount() {
        tracker.start("a", "Artist", 300_000L)
        tracker.setPlaying(true)
        play(10_000L)
        tracker.setPlaying(false)
        now += 600_000L
        tracker.tick()
        tracker.setPlaying(true)
        play(10_000L)
        tracker.stop()
        assertEquals(20_000L, total("a"))
    }

    @Test
    fun aLongGapIsNotMusic() {
        tracker.start("a", "Artist", 300_000L)
        tracker.setPlaying(true)
        now += 3_600_000L
        tracker.tick()
        tracker.stop()
        assertEquals(ListenTracker.MAX_GAP_MS, total("a"))
    }

    @Test
    fun timeIsHandedOutInSlices() {
        tracker.start("a", "Artist", 600_000L)
        tracker.setPlaying(true)
        play(16_000L)
        // One 15 s slice out; the last second waits for the next slice or a pause.
        assertEquals(listOf("a" to 15_000L), listened)
        tracker.setPlaying(false)
        assertEquals(16_000L, total("a"))
    }

    @Test
    fun replayingTheSameSongCountsAgain() {
        tracker.start("a", "Artist", 60_000L)
        tracker.setPlaying(true)
        play(60_000L)
        tracker.start("a", "Artist", 60_000L)
        play(60_000L)
        assertEquals(listOf("a", "a"), played)
        tracker.stop()
        assertEquals(120_000L, total("a"))
    }

    @Test
    fun statsKeepRealTimePerSong() {
        ListeningStats.reset()
        ListeningStats.addListening("k1", 90_000L)
        ListeningStats.addListening("k2", 30_000L)
        ListeningStats.addListening("k1", 10_000L)
        ListeningStats.recordPlay("Artist", "k1")
        assertEquals(130_000L, ListeningStats.totalMs)
        assertEquals(1, ListeningStats.totalPlays)
        assertEquals(listOf("k1" to 100_000L, "k2" to 30_000L), ListeningStats.topByTime(5))
        val year = java.time.LocalDate.now().year
        assertEquals(130_000L, ListeningStats.years[year]?.ms)
        assertEquals(1, ListeningStats.years[year]?.plays)
        val round = ListeningStats.decodeTrackMs(ListeningStats.encodeTrackMs())
        assertEquals(ListeningStats.trackMs, round)
        assertEquals(null, ListeningStats.decodeTrackMs("k1\u001Fnope"))
        assertEquals("45s", ListeningStats.formatListen(45_000L))
        assertEquals("1h 2m", ListeningStats.formatListen(3_720_000L))
        ListeningStats.reset()
    }
}
