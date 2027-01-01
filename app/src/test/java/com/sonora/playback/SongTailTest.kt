package com.sonora.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongTailTest {
    private fun blocks(seconds: Double, level: Float) = List((seconds * 1_000_000 / SongTail.BLOCK_US).toInt()) { level }

    @Test fun trailingSilenceIsNotTheSong() {
        assertEquals(112_000_000L, SongTail.audibleEndUs(100_000_000L, blocks(12.0, 0.2f) + blocks(3.0, 0f)))
    }

    @Test fun aSongUpToTheLastMomentEndsThere() {
        assertEquals(15_000_000L, SongTail.audibleEndUs(0L, blocks(15.0, 0.2f)))
    }

    @Test fun aFadeOutStopsWhileItIsHeardButLosesLittle() {
        // Quiet but audible for 2 s: stop before it.
        assertEquals(10_000_000L, SongTail.audibleEndUs(0L, blocks(10.0, 0.2f) + blocks(2.0, 0.01f)))
        // Quiet for 5 s: keep all but the last 3.
        assertEquals(12_000_000L, SongTail.audibleEndUs(0L, blocks(10.0, 0.2f) + blocks(5.0, 0.01f)))
    }

    @Test fun silenceHasNoEnd() {
        assertNull(SongTail.audibleEndUs(0L, blocks(15.0, 0f)))
        assertNull(SongTail.audibleEndUs(0L, emptyList()))
    }
}
