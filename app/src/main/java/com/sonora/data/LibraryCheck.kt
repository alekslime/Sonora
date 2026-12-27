package com.sonora.data

import java.text.Normalizer

/** One artist written several ways, and the spelling to keep. */
data class ArtistSpellings(val keep: String, val others: List<String>, val songs: Int)

/** Copies of one song (by artist, title and length) in different files. */
data class DuplicateSong(val artist: String, val title: String, val copies: List<Pair<Album, Int>>)

/** A video-site rip and the tidy details for it. */
data class UntidySong(val album: Album, val trackIndex: Int, val edit: TagEdit)

/**
 * Library tidy-up: finds artists spelled several ways, video-site rips
 * with junk in their titles, and the same song in several files. Fixes
 * are [TagEdit]s (the files are never written, and any fix can be
 * undone in Edit details). Pure.
 */
object LibraryCheck {
    private val MARKS = Regex("\\p{Mn}+")
    private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
    const val SAME_LENGTH_MS = 3_000L

    /** "The Gojira", "GOJIRA" and "Gojira" are one artist. */
    fun artistKey(name: String): String {
        val plain = MARKS.replace(Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFD), "")
        return NOT_WORD.replace(plain.removePrefix("the "), "")
    }

    private fun songArtist(album: Album, index: Int) = album.tracks[index].artist ?: album.artist

    fun artistSpellings(albums: List<Album>): List<ArtistSpellings> {
        val counts = HashMap<String, Int>()
        for (album in albums) for (i in album.tracks.indices) {
            val name = songArtist(album, i).trim()
            if (name.isNotEmpty()) counts.merge(name, 1, Int::plus)
        }
        return counts.entries
            .groupBy { artistKey(it.key) }
            .filter { (key, names) -> key.isNotEmpty() && names.size > 1 }
            .map { (_, names) ->
                // The most used spelling wins; on a tie, the one not in all capitals.
                val ordered = names.sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.value }
                        .thenBy { it.key == it.key.uppercase() }
                        .thenBy { it.key },
                )
                ArtistSpellings(ordered.first().key, ordered.drop(1).map { it.key }, names.sumOf { it.value })
            }
            .sortedByDescending { it.songs }
    }

    /** Edits that rename every song by one of [spellings]' other names to the kept one. */
    fun mergeEdits(albums: List<Album>, spellings: ArtistSpellings, current: Map<String, TagEdit>): Map<String, TagEdit> {
        val others = spellings.others.toSet()
        val out = HashMap<String, TagEdit>()
        for (album in albums) for (i in album.tracks.indices) {
            val uri = album.tracks[i].uri ?: continue
            if (songArtist(album, i).trim() !in others) continue
            out[uri] = (current[uri] ?: TagEdit()).copy(artist = spellings.keep)
        }
        return out
    }

    fun untidy(albums: List<Album>): List<UntidySong> = albums.flatMap { album ->
        album.tracks.indices.mapNotNull { i ->
            val t = album.tracks[i]
            if (t.uri == null) return@mapNotNull null
            TagCleanup.suggest(t.title, songArtist(album, i), album.title)?.let { UntidySong(album, i, it) }
        }
    }

    /** Edits applying every [songs] suggestion over what is already edited. */
    fun tidyEdits(songs: List<UntidySong>, current: Map<String, TagEdit>): Map<String, TagEdit> =
        songs.mapNotNull { s ->
            val uri = s.album.tracks[s.trackIndex].uri ?: return@mapNotNull null
            val old = current[uri] ?: TagEdit()
            uri to old.copy(title = s.edit.title ?: old.title, artist = s.edit.artist ?: old.artist)
        }.toMap()

    fun duplicates(albums: List<Album>): List<DuplicateSong> {
        val byName = HashMap<String, MutableList<Pair<Album, Int>>>()
        for (album in albums) for (i in album.tracks.indices) {
            val t = album.tracks[i]
            if (t.uri == null) continue
            val title = TagCleanup.suggest(t.title, songArtist(album, i), album.title)?.title ?: t.title
            val key = artistKey(songArtist(album, i)) + "\u0000" + artistKey(title)
            byName.getOrPut(key) { mutableListOf() } += album to i
        }
        return byName.values.filter { it.size > 1 }.flatMap { copies ->
            // Same name but clearly different lengths (a live take, an edit) are not copies.
            val sorted = copies.sortedBy { (a, i) -> a.tracks[i].durationMs }
            val groups = mutableListOf<MutableList<Pair<Album, Int>>>()
            for (c in sorted) {
                val last = groups.lastOrNull()?.last()
                if (last != null && c.first.tracks[c.second].durationMs - last.first.tracks[last.second].durationMs <= SAME_LENGTH_MS) {
                    groups.last() += c
                } else {
                    groups += mutableListOf(c)
                }
            }
            groups.filter { g -> g.size > 1 && g.map { (a, i) -> a.tracks[i].uri }.distinct().size > 1 }
        }.map { g ->
            val (a, i) = g.first()
            DuplicateSong(songArtist(a, i), a.tracks[i].title, g)
        }.sortedBy { it.artist.lowercase() + it.title.lowercase() }
    }
}
