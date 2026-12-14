package com.sonora.nowplaying

import kotlin.math.abs

/** What a released cover drag should do. */
enum class CoverSwipeOutcome { NEXT, PREV, RESTART, SETTLE }

/**
 * Pure policy for the Now Playing cover swipe. Left throws to the next
 * track, right to the previous one (or restarts the song when [prev]
 * would only restart). Short slow drags settle back.
 */
object CoverSwipe {
    /** Drag distance, as a fraction of the cover width, that always commits. */
    const val DISTANCE_FRACTION = 0.28f

    /** A flick faster than this commits after only [FLING_MIN_FRACTION] of travel. */
    const val FLING_PX_PER_S = 900f
    const val FLING_MIN_FRACTION = 0.06f

    fun decide(
        dx: Float,
        velocityX: Float,
        width: Float,
        canNext: Boolean,
        prevChangesTrack: Boolean,
    ): CoverSwipeOutcome {
        if (width <= 0f) return CoverSwipeOutcome.SETTLE
        val far = abs(dx) >= width * DISTANCE_FRACTION
        val flung = abs(velocityX) >= FLING_PX_PER_S &&
            abs(dx) >= width * FLING_MIN_FRACTION &&
            (velocityX > 0f) == (dx > 0f)
        if (!far && !flung) return CoverSwipeOutcome.SETTLE
        return if (dx < 0f) {
            if (canNext) CoverSwipeOutcome.NEXT else CoverSwipeOutcome.SETTLE
        } else {
            if (prevChangesTrack) CoverSwipeOutcome.PREV else CoverSwipeOutcome.RESTART
        }
    }
}
