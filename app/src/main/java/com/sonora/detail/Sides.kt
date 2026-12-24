package com.sonora.detail

/**
 * Album tracks laid out like the back of a record sleeve: side A takes
 * the first half (the odd one out when the count is odd), side B the
 * rest, numbered A1, A2… B1, B2… Albums under [MIN_TRACKS] songs (singles
 * and EPs) keep plain numbers. Pure.
 */
object Sides {
    const val MIN_TRACKS = 4

    fun enabled(count: Int): Boolean = count >= MIN_TRACKS

    /** Index of the first side B track. */
    fun splitAt(count: Int): Int = (count + 1) / 2

    /** "A1", "B3"… for the track at [index]; null when sides are off. */
    fun code(index: Int, count: Int): String? {
        if (!enabled(count) || index !in 0 until count) return null
        val split = splitAt(count)
        return if (index < split) "A${index + 1}" else "B${index - split + 1}"
    }

    /** The side that starts at [index], if one does ("A" at 0, "B" at the split). */
    fun sideStartingAt(index: Int, count: Int): String? = when {
        !enabled(count) -> null
        index == 0 -> "A"
        index == splitAt(count) -> "B"
        else -> null
    }
}
