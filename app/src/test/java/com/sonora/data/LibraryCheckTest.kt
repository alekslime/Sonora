package com.sonora.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryCheckTest {
    private fun album(id: String, artist: String, vararg songs: Pair<String, Long>, trackArtist: String? = null) =
        Album(id, "Album $id", artist, 2020, "", songs.mapIndexed { i, (t, d) -> Track(i + 1, t, d, uri = "$id/$i", artist = trackArtist, folder = "Music/$id") }, 1L)

    @Test
    fun artistKeyIgnoresCaseAccentsPunctuationAndThe() {
        assertEquals(LibraryCheck.artistKey("Gojira"), LibraryCheck.artistKey("GOJIRA"))
        assertEquals(LibraryCheck.artistKey("Motörhead"), LibraryCheck.artistKey("Motorhead"))
        assertEquals(LibraryCheck.artistKey("AC/DC"), LibraryCheck.artistKey("ACDC"))
        assertEquals(LibraryCheck.artistKey("The Offspring"), LibraryCheck.artistKey("Offspring"))
        assertTrue(LibraryCheck.artistKey("Tool") != LibraryCheck.artistKey("Toto"))
    }

    @Test
    fun spellingsKeepTheMostUsedName() {
        val albums = listOf(
            album("a", "Gojira", "Stranded" to 271_000L, "Silvera" to 213_000L),
            album("b", "GOJIRA", "Amazonia" to 300_000L),
            album("c", "Tool", "Schism" to 403_000L),
        )
        val found = LibraryCheck.artistSpellings(albums).single()
        assertEquals("Gojira", found.keep)
        assertEquals(listOf("GOJIRA"), found.others)
        assertEquals(3, found.songs)
        val edits = LibraryCheck.mergeEdits(albums, found, mapOf("b/0" to TagEdit(title = "Amazonia (Edit)")))
        assertEquals(mapOf("b/0" to TagEdit(title = "Amazonia (Edit)", artist = "Gojira")), edits)
    }

    @Test
    fun duplicatesNeedTheSameLength() {
        val albums = listOf(
            album("a", "Tool", "Schism" to 403_000L, "Parabola" to 363_000L),
            album("b", "TOOL", "Schism (Official Video)" to 405_000L),
            album("c", "Tool", "Schism" to 520_000L), // a live take
        )
        val d = LibraryCheck.duplicates(albums).single()
        assertEquals(listOf("a/0", "b/0"), d.copies.map { (alb, i) -> alb.tracks[i].uri })
    }

    @Test
    fun videoTitlesAreCleanedOverExistingEdits() {
        val albums = listOf(album("v", "SteveVaiVEVO", "Steve Vai - For The Love Of God (Official Video)" to 360_000L))
        val untidy = LibraryCheck.untidy(albums)
        assertEquals(1, untidy.size)
        val edits = LibraryCheck.tidyEdits(untidy, emptyMap())
        assertEquals(TagEdit(title = "For The Love Of God", artist = "Steve Vai"), edits["v/0"])
    }
}
