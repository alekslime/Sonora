package com.sonora.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** A correction to a song's details; null fields keep what the file says. */
data class TagEdit(val title: String? = null, val artist: String? = null, val album: String? = null) {
    val isEmpty: Boolean get() = title == null && artist == null && album == null
}

/**
 * Song details fixed inside Spindle. The files are never written: edits
 * are kept by the song's address and laid over every scan, so they are
 * safe and can always be undone. Pure.
 */
object TagEdits {
    private const val FIELD = '\u001F'

    /** Rows with their edits applied; a new album name groups with others of that name. */
    fun apply(rows: List<AudioRow>, edits: Map<String, TagEdit>): List<AudioRow> {
        if (edits.isEmpty()) return rows
        return rows.map { row ->
            val e = edits[row.uri] ?: return@map row
            row.copy(
                title = e.title ?: row.title,
                artist = e.artist ?: row.artist,
                album = e.album ?: row.album,
                // Filed under the album artist, so a guest's song stays with its album.
                albumId = e.album?.let { albumIdFor(it, e.artist ?: row.albumArtist?.ifBlank { null } ?: Credits.lead(row.artist)) } ?: row.albumId,
                // A corrected artist outranks the file's album artist tag.
                albumArtist = if (e.artist != null) null else row.albumArtist,
            )
        }
    }

    /** Negative, so it never meets a MediaStore album id; stable for the same name and artist. */
    fun albumIdFor(album: String, artist: String): Long {
        val h = (album.trim().lowercase() + "\u0000" + artist.trim().lowercase()).hashCode().toLong()
        return -(h and 0x7FFFFFFFL) - 1L
    }

    fun encode(edits: Map<String, TagEdit>): String = edits.toSortedMap().entries
        .filterNot { it.value.isEmpty }
        .joinToString("\n") { (uri, e) -> listOf(uri, e.title.orEmpty(), e.artist.orEmpty(), e.album.orEmpty()).joinToString(FIELD.toString()) { scrub(it) } }

    fun decode(raw: String?): Map<String, TagEdit> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("\n").mapNotNull { line ->
            val f = line.split(FIELD)
            if (f.size != 4 || f[0].isBlank()) return@mapNotNull null
            val e = TagEdit(f[1].ifEmpty { null }, f[2].ifEmpty { null }, f[3].ifEmpty { null })
            if (e.isEmpty) null else f[0] to e
        }.toMap()
    }

    private fun scrub(s: String) = s.replace(FIELD, ' ').replace('\n', ' ')
}

/**
 * Suggests tidy details for songs ripped from video sites: drops
 * "(Official Video)" and friends, the " - Topic" and "VEVO" channel tails,
 * and splits "Artist - Title" titles when the artist is a channel name or
 * missing. Pure.
 */
object TagCleanup {
    private val JUNK = Regex(
        "\\s*[(\\[](?:official\\s+)?(?:music\\s+)?(?:video|audio|lyrics?(?:\\s+video)?|visuali[sz]er|hd|hq|4k|full\\s+album|explicit|remaster(?:ed)?(?:\\s+\\d{4})?|\\d{4}\\s+remaster(?:ed)?)[)\\]]",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING = Regex("\\s*(?:\\||//).*$")
    private val UNKNOWN = setOf("", "<unknown>", "unknown artist", "unknown")

    fun suggest(title: String, artist: String, album: String): TagEdit? {
        var t = TRAILING.replace(JUNK.replace(title, ""), "").trim()
        var a = cleanArtist(artist)
        val channel = artist.trim().lowercase().let { it in UNKNOWN || it.endsWith(" - topic") || it.endsWith("vevo") || it.endsWith("official") }
        val dash = t.indexOf(" - ")
        if (dash > 0) {
            val left = t.substring(0, dash).trim()
            val right = t.substring(dash + 3).trim()
            if (right.isNotEmpty() && (channel || left.equals(a, ignoreCase = true))) {
                a = left
                t = right
            }
        }
        val edit = TagEdit(
            title = t.takeIf { it.isNotEmpty() && it != title },
            artist = a.takeIf { it.isNotEmpty() && it != artist },
            album = null,
        )
        return edit.takeUnless { it.isEmpty }
    }

    private fun cleanArtist(artist: String): String {
        var a = artist.trim()
        a = a.replace(Regex("\\s*-\\s*topic$", RegexOption.IGNORE_CASE), "")
        a = a.replace(Regex("(?<=\\p{L})VEVO$"), "")
        a = a.replace(Regex("\\s+official$", RegexOption.IGNORE_CASE), "")
        return a.trim()
    }
}

/** The edits in force, shared by the scanner and the edit sheet. */
object TagEditStore {
    var edits by mutableStateOf<Map<String, TagEdit>>(emptyMap())
        private set

    private val _changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Fires after an edit, so the library is scanned again with it. */
    val changed: SharedFlow<Unit> = _changed.asSharedFlow()

    fun replace(all: Map<String, TagEdit>) {
        edits = all
    }

    /** Replaces everything (a restore) and scans again. */
    fun restore(all: Map<String, TagEdit>) {
        edits = all
        _changed.tryEmit(Unit)
    }

    /** Several edits at once (a tidy-up), then one scan. */
    fun setAll(changes: Map<String, TagEdit>) {
        if (changes.isEmpty()) return
        edits = (edits + changes).filterValues { !it.isEmpty }
        _changed.tryEmit(Unit)
    }

    /** Sets (or with an empty edit, removes) the edit for the song at [uri]. */
    fun set(uri: String, edit: TagEdit) {
        edits = if (edit.isEmpty) edits - uri else edits + (uri to edit)
        _changed.tryEmit(Unit)
    }
}
