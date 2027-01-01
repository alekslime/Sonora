package com.sonora.detail

/**
 * Album tracks laid out like the back of a record sleeve, numbered A1,
 * A2… B1, B2… Each disc is a record with two sides: disc 1 is A and B,
 * disc 2 is C and D, and so on. A side takes half its disc's songs (the
 * odd one out goes first). Albums under [MIN_TRACKS] songs (singles and
 * EPs) keep plain numbers. Pure.
 */
class Sides private constructor(private val codes: List<String>, private val starts: Map<Int, String>) {

    /** "A1", "C3"… for the track at [index]; null when sides are off. */
    fun code(index: Int): String? = codes.getOrNull(index)

    /** The side that starts at [index], if one does. */
    fun startingAt(index: Int): String? = starts[index]

    companion object {
        const val MIN_TRACKS = 4

        /** [discs]: each track's disc in album order, 0 where the file doesn't say (taken as disc 1). */
        fun of(discs: List<Int>): Sides {
            if (discs.size < MIN_TRACKS) return Sides(emptyList(), emptyMap())
            val codes = ArrayList<String>(discs.size)
            val starts = HashMap<Int, String>()
            discs.groupingBy { it.coerceAtLeast(1) }.eachCount().toSortedMap().values.forEachIndexed { record, count ->
                val first = (count + 1) / 2
                for ((half, songs) in listOf(first, count - first).withIndex()) {
                    if (songs == 0) continue
                    val side = letter(record * 2 + half)
                    starts[codes.size] = side
                    for (n in 1..songs) codes += "$side$n"
                }
            }
            return Sides(codes, starts)
        }

        /** 0 is A, 25 is Z, 26 is AA (a box set). */
        private fun letter(n: Int): String =
            (if (n >= 26) letter(n / 26 - 1) else "") + ('A' + n % 26)
    }
}
