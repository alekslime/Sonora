package com.sonora.nowplaying

/** One lyric line: millisecond offset since track start + text. */
data class LyricLine(val startMs: Int, val text: String)

/**
 * Lyrics for one song. [synced] lines carry real start times; unsynced
 * lyrics keep their order with startMs 0 and are shown as plain text.
 */
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean, val source: String)

/**
 * LRC parsing. Handles several stamps on one line ("[00:12.00][01:30.5]x"),
 * minutes past 99, two- or three-digit fractions, the [offset:+/-ms] tag
 * and enhanced-LRC word stamps (<00:12.34>, dropped). Text that has no
 * time stamps at all comes back as unsynced lines.
 */
object LrcParser {
    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val wordStamp = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
    private val offsetTag = Regex("""^\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val metaTag = Regex("""^\[[a-zA-Z#]+:.*]$""")

    fun parse(raw: String, source: String = "lrc"): Lyrics? {
        val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        var offset = 0
        val timed = ArrayList<LyricLine>()
        val plain = ArrayList<String>()
        for (rawLine in text.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                plain += ""
                continue
            }
            val offsetMatch = offsetTag.find(line)
            if (offsetMatch != null) {
                offset = offsetMatch.groupValues[1].toIntOrNull() ?: 0
                continue
            }
            val stamps = ArrayList<Int>()
            var rest = line
            while (true) {
                val m = stamp.matchAt(rest, 0) ?: break
                val min = m.groupValues[1].toInt()
                val sec = m.groupValues[2].toInt()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0
                    1 -> frac.toInt() * 100
                    2 -> frac.toInt() * 10
                    else -> frac.take(3).toInt()
                }
                stamps += (min * 60 + sec) * 1000 + ms
                rest = rest.substring(m.value.length)
            }
            if (stamps.isNotEmpty()) {
                val words = rest.replace(wordStamp, "").trim()
                stamps.forEach { timed += LyricLine(it, words) }
            } else if (!metaTag.matches(line)) {
                plain += line
            }
        }
        if (timed.isNotEmpty()) {
            // The offset tag moves lyrics earlier when positive.
            val lines = timed
                .map { it.copy(startMs = (it.startMs - offset).coerceAtLeast(0)) }
                .sortedBy { it.startMs }
            // Blank stamped lines are pauses; keep them only between words.
            val trimmed = lines.dropWhile { it.text.isBlank() }.dropLastWhile { it.text.isBlank() }
            return if (trimmed.isEmpty()) null else Lyrics(trimmed, synced = true, source = source)
        }
        val body = plain.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        if (body.isEmpty()) return null
        return Lyrics(body.map { LyricLine(0, it) }, synced = false, source = source)
    }
}
