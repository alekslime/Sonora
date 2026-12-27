package com.sonora.driving

/** A swipe anywhere on the driving screen: left for next, right for previous. Pure. */
object DriveSwipe {
    enum class Result { NEXT, PREVIOUS, NONE }

    /** Fraction of the screen width a swipe must travel. */
    const val DISTANCE = 0.18f

    fun decide(dx: Float, dy: Float, widthPx: Float): Result {
        if (widthPx <= 0f) return Result.NONE
        // Mostly sideways, so a sloppy vertical brush on a bumpy road is ignored.
        if (kotlin.math.abs(dx) < kotlin.math.abs(dy) * 1.5f) return Result.NONE
        return when {
            dx <= -widthPx * DISTANCE -> Result.NEXT
            dx >= widthPx * DISTANCE -> Result.PREVIOUS
            else -> Result.NONE
        }
    }
}
