package com.sonora.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SidesTest {
    @Test fun evenAlbumSplitsInHalf() {
        assertEquals(listOf("A1", "A2", "A3", "A4", "B1", "B2", "B3", "B4"), (0 until 8).map { Sides.code(it, 8) })
    }

    @Test fun oddAlbumPutsTheExtraOnSideA() {
        assertEquals(listOf("A1", "A2", "A3", "A4", "A5", "A6", "A7", "B1", "B2", "B3", "B4", "B5", "B6"), (0 until 13).map { Sides.code(it, 13) })
    }

    @Test fun sideHeadersSitAtTheStartAndTheSplit() {
        assertEquals(listOf("A", null, null, null, "B", null, null), (0 until 7).map { Sides.sideStartingAt(it, 7) })
    }

    @Test fun singlesAndEpsKeepPlainNumbers() {
        assertNull(Sides.code(0, 3))
        assertNull(Sides.sideStartingAt(0, 3))
    }

    @Test fun outOfRangeIsNull() {
        assertNull(Sides.code(8, 8))
        assertNull(Sides.code(-1, 8))
    }
}
