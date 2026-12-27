package com.sonora.auto

import com.sonora.data.Album
import com.sonora.data.LibraryLists
import com.sonora.nowplaying.QueueSpecs
import com.sonora.nowplaying.buildQueueAlbum
import java.text.Normalizer

/** What the Assistant heard, with the parts it recognised. */
data class VoiceRequest(
    val query: String,
    val focus: Focus? = null,
    val artist: String? = null,
    val album: String? = null,
    val title: String? = null,
    val playlist: String? = null,
) {
    enum class Focus { ARTIST, ALBUM, SONG, PLAYLIST, ANY }

    companion object {
        /** MediaStore.EXTRA_MEDIA_FOCUS values. */
        fun focusOf(mime: String?): Focus? = when (mime) {
            "vnd.android.cursor.item/artist" -> Focus.ARTIST
            "vnd.android.cursor.item/album" -> Focus.ALBUM
            "vnd.android.cursor.item/audio" -> Focus.SONG
            "vnd.android.cursor.item/playlist" -> Focus.PLAYLIST
            "vnd.android.cursor.item/*" -> Focus.ANY
            else -> null
        }
    }
}

/**
 * Voice play ("play Lateralus on Spindle"): picks what to play from the
 * library, offline. Uses the Assistant's hints when it sends them and
 * falls back to matching the raw words. Pure.
 */
object VoiceSearch {

    private val LIKED_WORDS = setOf("liked", "liked songs", "likes", "favorites", "favourites", "my favorites", "my favourites", "my likes", "my liked songs", "hearted")

    fun find(req: VoiceRequest, src: AutoSource): AutoPlay? {
        val albums = src.albums.filter { it.isReal }
        if (albums.isEmpty()) return null
        val q = norm(req.query)
        val artistHint = req.artist?.let(::norm)?.takeIf { it.isNotEmpty() }
        val albumHint = req.album?.let(::norm)?.takeIf { it.isNotEmpty() }
        val titleHint = req.title?.let(::norm)?.takeIf { it.isNotEmpty() }
        val playlistHint = req.playlist?.let(::norm)?.takeIf { it.isNotEmpty() }

        // "Play music on Spindle": everything, shuffled.
        if (q.isEmpty() && artistHint == null && albumHint == null && titleHint == null && playlistHint == null) {
            return everything(albums)
        }
        return when (req.focus) {
            VoiceRequest.Focus.ARTIST -> artist(artistHint ?: q, src)
            VoiceRequest.Focus.ALBUM -> album(albumHint ?: q, artistHint, albums)
            VoiceRequest.Focus.SONG -> song(titleHint ?: q, artistHint, albumHint, albums)
            VoiceRequest.Focus.PLAYLIST -> playlist(playlistHint ?: q, src)
            else -> null
        } ?: guess(q, src, albums)
    }

    private fun guess(q: String, src: AutoSource, albums: List<Album>): AutoPlay? {
        if (q.isEmpty()) return everything(albums)
        playlist(q, src, exactOnly = true)?.let { return it }
        exactArtist(q, src)?.let { return it }
        albums.firstOrNull { norm(it.title) == q }?.let { return AutoPlay(it, 0) }
        LibraryLists.allSongs(albums).firstOrNull { norm(it.album.tracks[it.trackIndex].title) == q }?.let {
            return AutoPlay(it.album, it.trackIndex)
        }
        // "lateralus by tool", partial names.
        val parts = q.split(" by ", limit = 2)
        val what = parts[0].trim()
        val by = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
        album(what, by, albums, exact = false)?.let { return it }
        song(what, by, null, albums, exact = false)?.let { return it }
        return artist(q, src)
    }

    private fun everything(albums: List<Album>): AutoPlay? {
        val all = LibraryLists.allSongs(albums)
        if (all.isEmpty()) return null
        return AutoPlay(buildQueueAlbum(QueueSpecs.all(all.size), all), 0, shuffle = true)
    }

    private fun exactArtist(name: String, src: AutoSource): AutoPlay? {
        val a = LibraryLists.artists(src.albums).firstOrNull { norm(it.name) == name } ?: return null
        return AutoTree.resolve(AutoTree.artistId(a.name), src)?.copy(shuffle = true)
    }

    private fun artist(name: String, src: AutoSource): AutoPlay? {
        exactArtist(name, src)?.let { return it }
        if (name.length < 3) return null
        val a = LibraryLists.artists(src.albums).firstOrNull { norm(it.name).contains(name) } ?: return null
        return AutoTree.resolve(AutoTree.artistId(a.name), src)?.copy(shuffle = true)
    }

    private fun album(name: String, by: String?, albums: List<Album>, exact: Boolean = true): AutoPlay? {
        fun byOk(a: Album) = by == null || norm(a.artist).contains(by)
        albums.firstOrNull { norm(it.title) == name && byOk(it) }?.let { return AutoPlay(it, 0) }
        if (exact && name.length < 3) return null
        return albums.firstOrNull { norm(it.title).contains(name) && byOk(it) }?.let { AutoPlay(it, 0) }
    }

    private fun song(name: String, by: String?, on: String?, albums: List<Album>, exact: Boolean = true): AutoPlay? {
        val songs = LibraryLists.allSongs(albums)
        fun ok(e: com.sonora.nowplaying.LikedEntry): Boolean {
            val t = e.album.tracks[e.trackIndex]
            return (by == null || norm(t.artist ?: e.album.artist).contains(by)) && (on == null || norm(e.album.title).contains(on))
        }
        songs.firstOrNull { norm(it.album.tracks[it.trackIndex].title) == name && ok(it) }?.let { return AutoPlay(it.album, it.trackIndex) }
        if (exact && name.length < 3) return null
        return songs.firstOrNull { norm(it.album.tracks[it.trackIndex].title).contains(name) && ok(it) }
            ?.let { AutoPlay(it.album, it.trackIndex) }
    }

    private fun playlist(name: String, src: AutoSource, exactOnly: Boolean = false): AutoPlay? {
        val bare = name.removePrefix("my ").removeSuffix(" playlist").trim()
        if (name in LIKED_WORDS || bare in LIKED_WORDS) return AutoTree.resolve(AutoTree.LIKED, src)
        val p = src.playlists.firstOrNull { norm(it.name) == name || norm(it.name) == bare }
            ?: if (exactOnly) null else src.playlists.firstOrNull { bare.length >= 3 && norm(it.name).contains(bare) }
        return p?.let { AutoTree.resolve(AutoTree.playlistId(it.id), src) }
    }

    /** Lowercase, accents and punctuation gone, "the" dropped, single spaces. */
    fun norm(s: String): String {
        val plain = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        return plain.replace("æ", "ae").replace("&", " and ")
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ").trim()
            .removePrefix("the ").trim()
    }
}
