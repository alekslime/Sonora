package com.sonora.nowplaying

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcLibTest {
    private fun record(synced: String?, plain: String?, duration: Double = 200.0, instrumental: Boolean = false) =
        JSONObject().apply {
            put("duration", duration)
            put("instrumental", instrumental)
            put("syncedLyrics", synced ?: JSONObject.NULL)
            put("plainLyrics", plain ?: JSONObject.NULL)
        }

    @Test
    fun syncedWinsOverPlain() {
        assertEquals(LrcLib.Answer.Found("[00:01.00]a", synced = true), LrcLib.parseRecord(record("[00:01.00]a", "a")))
        assertEquals(LrcLib.Answer.Found("a\nb", synced = false), LrcLib.parseRecord(record(null, "a\nb")))
        assertEquals(LrcLib.Answer.Missing, LrcLib.parseRecord(record(null, "  ")))
        assertEquals(LrcLib.Answer.Instrumental, LrcLib.parseRecord(record(null, null, instrumental = true)))
    }

    @Test
    fun searchPicksMatchingLengthAndPrefersSynced() {
        val hits = JSONArray().apply {
            put(record(null, "plain close", duration = 201.0))
            put(record("[00:01.00]far", null, duration = 260.0))
            put(record("[00:01.00]synced near", null, duration = 197.0))
        }
        assertEquals(LrcLib.Answer.Found("[00:01.00]synced near", synced = true), LrcLib.pickFromSearch(hits, 200))
        val onlyFar = JSONArray().apply { put(record("[00:01.00]far", null, duration = 260.0)) }
        assertEquals(LrcLib.Answer.Missing, LrcLib.pickFromSearch(onlyFar, 200))
        assertEquals(LrcLib.Answer.Found("[00:01.00]far", synced = true), LrcLib.pickFromSearch(onlyFar, null))
    }

    @Test
    fun plainTitleDropsVersionNoise() {
        assertEquals("Schism", LrcLib.plainTitle("Schism (Remastered 2011)"))
        assertEquals("Lateralus", LrcLib.plainTitle("Lateralus [Live]"))
        assertEquals("Sober", LrcLib.plainTitle("Sober - 2007 Remaster"))
        assertEquals("Forty Six & 2", LrcLib.plainTitle("Forty Six & 2"))
        assertEquals("(-) Ions", LrcLib.plainTitle("(-) Ions"))
    }

    @Test
    fun urlsEncodeNames() {
        val url = LrcLib.getUrl("AC/DC", "T.N.T.", "High Voltage", 214)
        assertTrue(url, url.contains("artist_name=AC%2FDC") && url.contains("duration=214"))
    }

    @Test
    fun savedAnswersRoundTrip() {
        val now = 1_000_000_000L
        val found = LyricsOnline.decode(LyricsOnline.encode(LrcLib.Answer.Found("[00:01.00]hi", true), now), now)
        assertTrue(found is LyricsResult.Found && found.lyrics.synced && found.lyrics.source == "online")
        assertEquals(LyricsResult.Instrumental, LyricsOnline.decode(LyricsOnline.encode(LrcLib.Answer.Instrumental, now), now))
        val none = LyricsOnline.encode(LrcLib.Answer.Missing, now)
        assertEquals(LyricsResult.NotFound, LyricsOnline.decode(none, now + 1_000L))
        assertNull(LyricsOnline.decode(none, now + LyricsOnline.RETRY_MISSING_MS + 1L))
    }

    @Test
    fun cacheKeyIgnoresCaseAndVersionNoise() {
        assertEquals(LyricsOnline.keyFor("Tool", "Schism"), LyricsOnline.keyFor("TOOL", "schism (Remastered)"))
        assertNotEquals(LyricsOnline.keyFor("Tool", "Schism"), LyricsOnline.keyFor("Tool", "Parabola"))
    }
}
