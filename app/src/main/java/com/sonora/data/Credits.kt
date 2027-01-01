package com.sonora.data

/**
 * Who an album belongs to, and who else is on it. One song with a guest
 * ("TOOL feat. Somebody") must not turn a whole record into a
 * compilation. Pure.
 */
object Credits {
    const val VARIOUS = "Various artists"
    private const val UNKNOWN = "Unknown artist"

    private val GUESTS = Regex(
        "(?:\\s+|\\s*[(\\[])(?:featuring|feat|ft)\\b\\.?\\s+(?![&,])(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val BETWEEN = Regex("\\s*[,;&]\\s*|\\s+/\\s+|\\s+(?:x|and|with|vs\\.?)\\s+", RegexOption.IGNORE_CASE)
    private val VARIOUS_KEYS = setOf("variousartists", "various", "va")

    /** "TOOL feat. Somebody" is TOOL's song; any other name stays as it is. */
    fun lead(artist: String): String = GUESTS.replace(artist, "").trim().ifEmpty { artist.trim() }

    /**
     * The artist an album is filed under: what its songs' album artist
     * tags say, else the performer of more than half of them (guests
     * aside), else [VARIOUS]. Spelled the way the songs spell it, so
     * Tidy up library, which fixes song artists, moves the album too.
     */
    fun albumArtist(rows: List<AudioRow>): String {
        val leads = rows.map { lead(it.artist).ifBlank { UNKNOWN } }
        val votes = rows.mapIndexed { i, row -> row.albumArtist?.trim()?.ifEmpty { null } ?: leads[i] }
        val keys = votes.map(::keyOf)
        val (key, count) = keys.distinct()
            .map { k ->
                val name = votes[keys.indexOf(k)]
                k to votes.indices.count { keys[it] == k || startsWithName(votes[it], name) }
            }
            .maxByOrNull { it.second } ?: return UNKNOWN
        if (key in VARIOUS_KEYS || count * 2 <= rows.size) return VARIOUS
        val spellings = leads.filter { keyOf(it) == key }.ifEmpty { votes.filter { keyOf(it) == key } }
        return spellings.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
    }

    /** Keys ([LibraryCheck.artistKey]) of everyone credited on a song, guests in its title included. */
    fun everyone(artist: String, title: String): Set<String> {
        val names = mutableListOf(artist, lead(artist))
        names += BETWEEN.split(lead(artist))
        for (text in listOf(artist, title)) {
            val guests = GUESTS.find(text)?.groupValues?.get(1)?.substringBefore(')')?.substringBefore(']') ?: continue
            names += guests
            names += BETWEEN.split(guests)
        }
        return names.mapTo(HashSet()) { LibraryCheck.artistKey(it) }.apply { remove("") }
    }

    /** "TOOL & Somebody" on a TOOL album. */
    private fun startsWithName(full: String, name: String): Boolean =
        full.length > name.length && full.startsWith(name, ignoreCase = true) &&
            BETWEEN.find(full, name.length)?.range?.first == name.length

    /** Names made only of symbols ("!!!") have no artist key; they stand for themselves. */
    private fun keyOf(name: String): String = LibraryCheck.artistKey(name).ifEmpty { name.lowercase() }
}
