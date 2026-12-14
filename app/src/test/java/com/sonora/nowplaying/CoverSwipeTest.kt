package com.sonora.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

class CoverSwipeTest {

    private val w = 1000f

    private fun decide(dx: Float, v: Float = 0f, canNext: Boolean = true, prevChanges: Boolean = true) =
        CoverSwipe.decide(dx, v, w, canNext, prevChanges)

    @Test
    fun shortSlowDragSettles() {
        assertEquals(CoverSwipeOutcome.SETTLE, decide(-100f))
        assertEquals(CoverSwipeOutcome.SETTLE, decide(100f))
    }

    @Test
    fun longDragCommitsInItsDirection() {
        assertEquals(CoverSwipeOutcome.NEXT, decide(-300f))
        assertEquals(CoverSwipeOutcome.PREV, decide(300f))
    }

    @Test
    fun flickCommitsAfterLittleTravel() {
        assertEquals(CoverSwipeOutcome.NEXT, decide(-80f, v = -1500f))
        assertEquals(CoverSwipeOutcome.PREV, decide(80f, v = 1500f))
    }

    @Test
    fun flickAgainstTheDragDoesNotCommit() {
        assertEquals(CoverSwipeOutcome.SETTLE, decide(-80f, v = 1500f))
    }

    @Test
    fun tinyDragWithFlickStillSettles() {
        assertEquals(CoverSwipeOutcome.SETTLE, decide(-20f, v = -2000f))
    }

    @Test
    fun noNextTrackSettlesInsteadOfThrowing() {
        assertEquals(CoverSwipeOutcome.SETTLE, decide(-400f, canNext = false))
    }

    @Test
    fun rightSwipeRestartsWhenPrevOnlyRestarts() {
        assertEquals(CoverSwipeOutcome.RESTART, decide(400f, prevChanges = false))
    }

    @Test
    fun zeroWidthIsSafe() {
        assertEquals(CoverSwipeOutcome.SETTLE, CoverSwipe.decide(-50f, -2000f, 0f, true, true))
    }
}
