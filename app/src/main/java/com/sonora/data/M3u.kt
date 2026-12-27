package com.sonora.data

/** One song in a playlist file. */
data class M3uEntry(
    /** The path or URL line as written. */
    val location: String,
    val title: String? = null,
    val artist: String? = null,
    val durationSec: Int? = null,
) {
    /** The file name part, like "Schism.mp3". */
    val fileName: String get() = location.replace('\\', '/').substringAfterLast('/').trim()
}

/** A song on the phone that a playlist line can point at. */
data class M3uCandidate(val key: String, val fileName: String?, val path: String?, val title: String, val artist: String)

/**
 * .m3u / .m3u8 playlists: read, write, and match to the library. Lines
 * are matched by full path, then file name, then artist and title from
 * the #EXTINF line, so files made on a PC still find the songs. Pure.
 */
object M3u {

    fun parse(text: String): List<M3uEntry> {
        val out = ArrayList<M3uEntry>()
        var info: Triple<Int?, String?, String?>? = null
        for (raw in text.removePrefix("\uFEFF").lines()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val body = line.substringAfter(':', "")
                    val seconds = body.substringBefore(',').trim().substringBefore(' ').toIntOrNull()?.takeIf { it >= 0 }
                    val label = body.substringAfter(',', "").trim()
                    val dash = label.indexOf(" - ")
                    info = if (dash > 0) {
                        Triple(seconds, label.substring(dash + 3).trim(), label.substring(0, dash).trim())
                    } else {
                        Triple(seconds, label.ifBlank { null }, null)
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    out += M3uEntry(line, title = info?.second, artist = info?.third, durationSec = info?.first)
                    info = null
                }
            }
        }
        return out
    }

    fun write(entries: List<M3uEntry>): String = buildString {
        append("#EXTM3U\n")
        for (e in entries) {
            val label = listOfNotNull(e.artist?.takeIf { it.isNotBlank() }, e.title?.takeIf { it.isNotBlank() }).joinToString(" - ")
            append("#EXTINF:").append(e.durationSec ?: -1).append(',').append(label.replace('\n', ' ')).append('\n')
            append(e.location).append('\n')
        }
    }

    /** Library keys for each line that matched, in playlist order; misses are dropped. */
    fun match(entries: List<M3uEntry>, songs: List<M3uCandidate>): List<String> {
        val byPath = HashMap<String, String>()
        val byName = HashMap<String, String>()
        val byTags = HashMap<String, String>()
        val byTitle = HashMap<String, MutableList<String>>()
        for (s in songs) {
            s.path?.let { byPath.putIfAbsent(normPath(it), s.key) }
            s.fileName?.let { byName.putIfAbsent(it.lowercase(), s.key) }
            byTags.putIfAbsent(tag(s.artist) + "|" + tag(s.title), s.key)
            byTitle.getOrPut(tag(s.title)) { mutableListOf() } += s.key
        }
        return entries.mapNotNull { e ->
            byPath[normPath(e.location)]
                ?: byPath.entries.firstOrNull { (p, _) -> normPath(e.location).endsWith("/$p") || p.endsWith("/" + normPath(e.location)) }?.value
                ?: byName[e.fileName.lowercase()]
                ?: e.title?.let { t -> e.artist?.let { a -> byTags[tag(a) + "|" + tag(t)] } }
                ?: e.title?.let { t -> byTitle[tag(t)]?.singleOrNull() }
                ?: byTitle[tag(e.fileName.substringBeforeLast('.'))]?.singleOrNull()
        }
    }

    private fun normPath(p: String) = p.replace('\\', '/').removePrefix("file://").trim('/').lowercase()
    private fun tag(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** A file name for [name]: no characters Android or Windows refuse. */
    fun fileNameFor(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().ifBlank { "Playlist" } + ".m3u8"
}
