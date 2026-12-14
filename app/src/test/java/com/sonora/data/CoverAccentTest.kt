package com.sonora.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverAccentTest {

    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun grayscaleArtHasNoAccent() {
        val pixels = IntArray(64) { argb(120, 120, 120) }
        assertNull(vibrantFromPixels(pixels))
    }

    @Test
    fun nearBlackArtHasNoAccent() {
        val pixels = IntArray(64) { argb(10, 8, 12) }
        assertNull(vibrantFromPixels(pixels))
    }

    @Test
    fun vividBucketBeatsDullBackground() {
        // Mostly muted brown, a smaller vivid blue patch: blue should win.
        val pixels = IntArray(100) { i ->
            if (i < 30) argb(20, 60, 230) else argb(110, 90, 80)
        }
        val accent = vibrantFromPixels(pixels)
        assertNotNull(accent)
        assertTrue(accent!!.blue > accent.red)
        assertTrue(accent.blue > accent.green)
    }

    @Test
    fun accentIsLiftedToReadOnGlass() {
        val pixels = IntArray(32) { argb(90, 20, 20) }
        val accent = vibrantFromPixels(pixels)!!
        assertTrue(maxOf(accent.red, accent.green, accent.blue) > 0.85f)
    }
}
