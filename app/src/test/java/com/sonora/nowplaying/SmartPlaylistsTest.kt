package com.sonora.nowplaying

import com.sonora.data.Album
import com.sonora.data.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SmartPlaylistsTest {
    private val today = LocalDate.of(2026, 12, 27)
    private val lateralus = Album(
        "a1", "Lateralus", "Tool", 2001, "",
        listOf(Track(1, "Schism", 403_000L, uri = "u1"), Track(2, "Parabola", 363_000L, uri = "u2"), Track(3, "Lateralus", 564_000L, uri = "u3")),
        1L, addedAt = 1_000_000L, // 104 days before Magma
    )
    private val magma = Album(
        "a2", "Magma", "Gojira", 2016, "",
        listOf(Track(1, "Stranded", 271_000L, uri = "u4"), Track(2, "Silvera", 213_000L, uri = "u5")),
        2L, addedAt = 10_000_000L,
    )
    private val library = listOf(lateralus, magma).flatMap { a -> a.tracks.indices.map { LikedEntry(a, it) } }
    private fun key(a: Album, i: Int) = LikedStore.keyFor(a, i)
    private val facts = SmartFacts(
        plays = mapOf(key(lateralus, 0) to 9, key(magma, 0) to 2),
        heardMs = mapOf(key(lateralus, 0) to 3_600_000L),
        lastDay = mapOf(key(lateralus, 0) to "2026-12-26", key(magma, 0) to "2026-09-01"),
        liked = setOf(key(magma, 0), key(lateralus, 1)),
        today = today,
        nowSeconds = 10_000_000L + 10 * 86_400L,
    )
    private fun titles(p: SmartPlaylist) = SmartRules.songs(p, library, facts).map { it.album.tracks[it.trackIndex].title }

    @Test
    fun textAndNumberRules() {
        assertEquals(listOf("Schism", "Parabola", "Lateralus"), titles(SmartPlaylist("x", "Tool", listOf(SmartRule(SmartField.ARTIST, SmartOp.IS, "tool")), sort = SmartSort.ARTIST)))
        assertEquals(listOf("Schism", "Stranded"), titles(SmartPlaylist("x", "Played", listOf(SmartRule(SmartField.PLAYS, SmartOp.AT_LEAST, "1")), sort = SmartSort.MOST_PLAYED)))
        assertEquals(listOf("Lateralus"), titles(SmartPlaylist("x", "Long", listOf(SmartRule(SmartField.LENGTH_MINUTES, SmartOp.AT_LEAST, "9")))))
        assertEquals(listOf("Stranded", "Silvera"), titles(SmartPlaylist("x", "New", listOf(SmartRule(SmartField.ADDED_DAYS, SmartOp.AT_MOST, "30")), sort = SmartSort.ARTIST)))
    }

    @Test
    fun forgottenFavoritesNeedsBothRules() {
        val forgotten = SmartPlaylist(
            "x", "Forgotten",
            listOf(SmartRule(SmartField.LIKED, SmartOp.YES), SmartRule(SmartField.LAST_PLAYED_DAYS, SmartOp.AT_LEAST, "60")),
            sort = SmartSort.LONGEST_UNPLAYED,
        )
        // Parabola is liked and never played (counts as long ago); Stranded is liked, last played in September.
        assertEquals(listOf("Parabola", "Stranded"), titles(forgotten))
        // Any rule: the two liked ones, plus the never-played Lateralus and Silvera.
        assertEquals(setOf("Parabola", "Stranded", "Lateralus", "Silvera"), titles(forgotten.copy(matchAll = false)).toSet())
    }

    @Test
    fun brokenRulesAreIgnoredAndLimitApplies() {
        val p = SmartPlaylist("x", "All", listOf(SmartRule(SmartField.YEAR, SmartOp.AT_LEAST, "")), sort = SmartSort.TITLE, limit = 2)
        assertEquals(listOf("Lateralus", "Parabola"), titles(p))
    }

    @Test
    fun randomIsSteadyForASeed() {
        val p = SmartPlaylist("x", "Shuffle", emptyList())
        assertEquals(SmartRules.songs(p, library, facts, seed = 7), SmartRules.songs(p, library, facts, seed = 7))
    }

    @Test
    fun savedPlaylistsRoundTripAndSurviveUnknownRules() {
        val p = SmartPlaylist("id1", "Mix", listOf(SmartRule(SmartField.FOLDER, SmartOp.CONTAINS, "Metal")), matchAll = false, sort = SmartSort.YEAR, limit = 50)
        assertEquals(listOf(p), SmartPlaylistsStore.decode(SmartPlaylistsStore.encode(listOf(p))))
        val future = """[{"id":"id2","name":"X","rules":[{"f":"MOOD","o":"IS","v":"sad"},{"f":"LIKED","o":"YES","v":""}]}]"""
        val back = SmartPlaylistsStore.decode(future).single()
        assertEquals(listOf(SmartRule(SmartField.LIKED, SmartOp.YES, "")), back.rules)
        assertTrue(SmartPlaylistsStore.decode("not json").isEmpty())
    }

    @Test
    fun lastPlayedDaysAreSavedWithTheTimes() {
        ListeningStats.reset()
        ListeningStats.addListening("k1", 60_000L)
        ListeningStats.recordPlay("Tool", "k1")
        val (times, days) = ListeningStats.decodeTrack(ListeningStats.encodeTrackMs())!!
        assertEquals(mapOf("k1" to 60_000L), times)
        assertEquals(mapOf("k1" to LocalDate.now().toString()), days)
        assertEquals(mapOf("old" to 5L), ListeningStats.decodeTrackMs("old\u001F5"))
        ListeningStats.reset()
    }
}
