package com.sonora.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SidesTest {
    private fun codes(vararg discs: Int) = Sides.of(discs.toList()).let { s -> discs.indices.map { s.code(it) } }
    private fun starts(vararg discs: Int) = Sides.of(discs.toList()).let { s -> discs.indices.map { s.startingAt(it) } }

    @Test fun evenAlbumSplitsInHalf() {
        assertEquals(listOf("A1", "A2", "A3", "A4", "B1", "B2", "B3", "B4"), codes(*IntArray(8)))
    }

    @Test fun oddAlbumPutsTheExtraOnSideA() {
        assertEquals(listOf("A1", "A2", "A3", "B1", "B2"), codes(*IntArray(5)))
    }

    @Test fun sideHeadersSitAtTheStartAndTheSplit() {
        assertEquals(listOf("A", null, null, null, "B", null, null), starts(*IntArray(7)))
    }

    @Test fun secondDiscGetsSidesCAndD() {
        assertEquals(listOf("A1", "A2", "B1", "C1", "C2", "D1", "D2"), codes(1, 1, 1, 2, 2, 2, 2))
        assertEquals(listOf("A", null, "B", "C", null, "D", null), starts(1, 1, 1, 2, 2, 2, 2))
    }

    @Test fun oneSongDiscHasOneSideAndTheNextStaysOnItsOwnRecord() {
        assertEquals(listOf("A1", "A2", "B1", "C1", "E1", "F1"), codes(1, 1, 1, 2, 3, 3))
    }

    @Test fun songsWithoutADiscCountAsTheFirst() {
        assertEquals(listOf("A1", "A2", "B1", "C1", "D1"), codes(0, 1, 0, 2, 2))
    }

    @Test fun onlyTheSecondDiscOnThePhoneStartsAtA() {
        assertEquals(listOf("A1", "A2", "B1", "B2"), codes(2, 2, 2, 2))
    }

    @Test fun boxSetsGoPastZ() {
        val discs = (1..14).flatMap { listOf(it, it) }.toIntArray()
        assertEquals(listOf("Y1", "Z1", "AA1", "AB1"), codes(*discs).takeLast(4))
    }

    @Test fun singlesAndEpsKeepPlainNumbers() {
        assertEquals(listOf(null, null, null), codes(0, 0, 0))
        assertEquals(listOf(null, null, null), starts(0, 0, 0))
    }

    @Test fun outOfRangeIsNull() {
        assertNull(Sides.of(List(8) { 0 }).code(8))
        assertNull(Sides.of(List(8) { 0 }).code(-1))
    }
}
