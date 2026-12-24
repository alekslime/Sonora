package com.sonora.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LetterboxCropTest {
    private val black = 0xFF000000.toInt()
    private val art = 0xFFC08050.toInt()

    private fun image(w: Int, h: Int, paint: (x: Int, y: Int) -> Int) =
        IntArray(w * h) { paint(it % w, it / w) }

    @Test
    fun plainCoverIsKept() {
        assertNull(letterboxCrop(image(100, 100) { _, _ -> art }, 100, 100))
    }

    @Test
    fun allBlackIsKept() {
        assertNull(letterboxCrop(image(100, 100) { _, _ -> black }, 100, 100))
    }

    @Test
    fun letterboxIsTrimmed() {
        val px = image(100, 100) { _, y -> if (y < 12 || y >= 88) black else art }
        assertArrayEquals(intArrayOf(0, 13, 100, 87), letterboxCrop(px, 100, 100))
    }

    @Test
    fun pillarboxIsTrimmed() {
        val px = image(200, 100) { x, _ -> if (x < 30 || x >= 170) black else art }
        assertArrayEquals(intArrayOf(31, 0, 169, 100), letterboxCrop(px, 200, 100))
    }

    @Test
    fun oneSidedDarkSkyIsKept() {
        val px = image(100, 100) { _, y -> if (y < 30) black else art }
        assertNull(letterboxCrop(px, 100, 100))
    }

    @Test
    fun noisyBarsStillCount() {
        // A stray bright pixel in a bar (a channel logo, JPEG noise) is tolerated.
        val px = image(100, 100) { x, y -> if ((y < 10 || y >= 90) && !(x == 50 && y == 3)) black else art }
        assertArrayEquals(intArrayOf(0, 11, 100, 89), letterboxCrop(px, 100, 100))
    }

    @Test
    fun thinBarsAreTrimmed() {
        val px = image(400, 400) { _, y -> if (y < 6 || y >= 394) black else art }
        assertArrayEquals(intArrayOf(0, 8, 400, 392), letterboxCrop(px, 400, 400))
    }
}
