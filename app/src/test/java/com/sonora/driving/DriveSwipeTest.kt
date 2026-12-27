package com.sonora.driving

import com.sonora.driving.DriveSwipe.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class DriveSwipeTest {
    private val w = 1080f
    @Test fun leftIsNext() = assertEquals(Result.NEXT, DriveSwipe.decide(-300f, 20f, w))
    @Test fun rightIsPrevious() = assertEquals(Result.PREVIOUS, DriveSwipe.decide(300f, -40f, w))
    @Test fun shortSwipesDoNothing() = assertEquals(Result.NONE, DriveSwipe.decide(-120f, 0f, w))
    @Test fun diagonalBrushesDoNothing() = assertEquals(Result.NONE, DriveSwipe.decide(-300f, 260f, w))
    @Test fun noWidthNoSwipe() = assertEquals(Result.NONE, DriveSwipe.decide(-300f, 0f, 0f))
}
