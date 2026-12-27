package com.sonora.auto

import com.sonora.data.Album
import com.sonora.data.LibraryIndex
import com.sonora.data.LibraryLists
import com.sonora.data.LibrarySort
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.Playlist
import com.sonora.nowplaying.QueueSpecs
import com.sonora.nowplaying.buildQueueAlbum
import java.net.URLDecoder
import java.net.URLEncoder

/** One row in the car's browser: a folder, a playable list, or a song. */
data class AutoNode(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val browsable: Boolean = false,
    val playable: Boolean = false,
    /** The album whose cover represents this row, if any. */
    val artAlbum: Album? = null,
    /** Shown as a grid of covers rather than a list (album shelves). */
    val grid: Boolean = false,
)

/** What a pick in the car plays: a queue album and where to start. */
data class AutoPlay(val album: Album, val index: Int, val shuffle: Boolean = false)

/** Everything the tree reads, captured at once so a browse is consistent. */
data class AutoSource(
    val albums: List<Album>,
    val liked: Set<String>,
    val history: List<String>,
    val playlists: List<Playlist>,
)

/**
 * The Android Auto browse tree. Root tabs: Recent, Albums, Artists,
 * Playlists (Liked songs first). Ids are plain strings so the car can
 * hand them back later; every function here is pure.
 */
object AutoTree {
    const val ROOT = "root"
    const val RECENT = "recent"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val PLAYLISTS = "playlists"
    const val LIKED = "liked"
    const val SHUFFLE_ALL = "shuffle-all"
    private const val ALBUM = "album:"
    private const val ARTIST = "artist:"
    private const val PLAYLIST = "playlist:"
    private const val TRACK = "t|"

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

    fun albumId(album: Album) = ALBUM + enc(album.id)
    fun artistId(name: String) = ARTIST + enc(name)
    fun playlistId(id: String) = PLAYLIST + enc(id)
    fun trackId(container: String, index: Int) = "$TRACK$index|$container"

    fun root(): List<AutoNode> = listOf(
        AutoNode(RECENT, "Recent", browsable = true),
        AutoNode(ALBUMS, "Albums", browsable = true, grid = true),
        AutoNode(ARTISTS, "Artists", browsable = true),
        AutoNode(PLAYLISTS, "Playlists", browsable = true),
    )

    const val HINT = "hint"

    /** What the car shows under [parent]: never a blank screen. */
    fun shown(parent: String, src: AutoSource): List<AutoNode> {
        if (parent == ROOT) return root()
        if (src.albums.none { it.isReal }) {
            return listOf(AutoNode(HINT, "No music found", "Open Spindle on your phone and allow access to your music"))
        }
        val rows = children(parent, src)
        if (rows.isEmpty() && parent == RECENT) {
            return listOf(AutoNode(HINT, "Nothing played yet", "Songs you play show up here"))
        }
        return rows
    }

    fun children(parent: String, src: AutoSource): List<AutoNode> = when {
        parent == ROOT -> root()
        parent == ALBUMS -> albumRows(LibrarySort.albums(src.albums, com.sonora.data.AlbumSort.TITLE))
        parent == ARTISTS -> LibraryLists.artists(src.albums).map { a ->
            AutoNode(
                artistId(a.name), a.name,
                subtitle = plural(a.albums.size, "album") + " · " + plural(a.songCount, "song"),
                browsable = true, playable = true, artAlbum = a.albums.firstOrNull(),
            )
        }
        parent == PLAYLISTS -> buildList {
            val likedCount = LibraryIndex.of(src.albums).resolveInLibraryOrder(src.liked).size
            add(AutoNode(LIKED, "Liked songs", plural(likedCount, "song"), browsable = true, playable = likedCount > 0))
            src.playlists.forEach { p ->
                val songs = LibraryIndex.of(src.albums).resolveOrdered(p.keys)
                add(
                    AutoNode(
                        playlistId(p.id), p.name, plural(songs.size, "song"),
                        browsable = true, playable = songs.isNotEmpty(), artAlbum = songs.firstOrNull()?.album,
                    ),
                )
            }
        }
        parent.startsWith(ARTIST) -> {
            val name = dec(parent.removePrefix(ARTIST))
            val artist = LibraryLists.artists(src.albums).firstOrNull { it.name == name }
            if (artist == null) emptyList() else buildList {
                add(AutoNode(SHUFFLE_ALL + "|" + parent, "Shuffle ${artist.name}", plural(artist.songCount, "song"), playable = true, artAlbum = artist.albums.firstOrNull()))
                addAll(albumRows(artist.albums))
            }
        }
        else -> queueFor(parent, src)?.let { q -> trackRows(parent, q, src) } ?: emptyList()
    }

    /** What playing [id] means: a song in its list, a whole list, or a shuffle. */
    fun resolve(id: String, src: AutoSource): AutoPlay? {
        if (id.startsWith(TRACK)) {
            val rest = id.removePrefix(TRACK)
            val bar = rest.indexOf('|').takeIf { it > 0 } ?: return null
            val index = rest.substring(0, bar).toIntOrNull() ?: return null
            val queue = queueFor(rest.substring(bar + 1), src) ?: return null
            return if (index in queue.tracks.indices) AutoPlay(queue, index) else null
        }
        if (id.startsWith("$SHUFFLE_ALL|")) {
            val queue = queueFor(id.removePrefix("$SHUFFLE_ALL|"), src) ?: return null
            return AutoPlay(queue, 0, shuffle = true)
        }
        val queue = queueFor(id, src) ?: return null
        return AutoPlay(queue, 0)
    }

    /** The playable album behind a container id. */
    fun queueFor(container: String, src: AutoSource): Album? {
        val index = LibraryIndex.of(src.albums)
        fun queue(spec: com.sonora.nowplaying.QueueSpec, entries: List<LikedEntry>) =
            entries.takeIf { it.isNotEmpty() }?.let { buildQueueAlbum(spec, it) }
        return when {
            container == RECENT -> {
                val entries = index.resolveOrdered(src.history)
                queue(QueueSpecs.recent(entries.size), entries)
            }
            container == LIKED -> {
                val entries = index.resolveInLibraryOrder(src.liked)
                queue(QueueSpecs.liked(entries.size), entries)
            }
            container.startsWith(ALBUM) -> {
                val albumId = dec(container.removePrefix(ALBUM))
                src.albums.firstOrNull { it.id == albumId }?.takeIf { it.isReal }
            }
            container.startsWith(PLAYLIST) -> {
                val pid = dec(container.removePrefix(PLAYLIST))
                val p = src.playlists.firstOrNull { it.id == pid } ?: return null
                val entries = index.resolveOrdered(p.keys)
                queue(QueueSpecs.playlist(p.id, p.name, entries.size), entries)
            }
            container.startsWith(ARTIST) -> {
                val name = dec(container.removePrefix(ARTIST))
                val artist = LibraryLists.artists(src.albums).firstOrNull { it.name == name } ?: return null
                val entries = LibraryLists.artistSongs(artist)
                queue(QueueSpecs.artist(artist.name, entries.size), entries)
            }
            else -> null
        }
    }

    /**
     * Voice search ("play Lateralus on Spindle"): an artist, an album or a
     * song, best match first; a blank query means "play something", which
     * shuffles the whole library.
     */
    fun search(query: String, src: AutoSource): AutoPlay? {
        val q = norm(query)
        val albums = src.albums.filter { it.isReal }
        if (q.isEmpty()) {
            val all = LibraryLists.allSongs(albums)
            return all.takeIf { it.isNotEmpty() }?.let { AutoPlay(buildQueueAlbum(QueueSpecs.all(it.size), it), 0, shuffle = true) }
        }
        val artists = LibraryLists.artists(albums)
        artists.firstOrNull { norm(it.name) == q }?.let { return resolve(artistId(it.name), src)?.copy(shuffle = true) }
        albums.firstOrNull { norm(it.title) == q }?.let { return AutoPlay(it, 0) }
        LibraryLists.allSongs(albums).firstOrNull { norm(it.album.tracks[it.trackIndex].title) == q }?.let {
            return AutoPlay(it.album, it.trackIndex)
        }
        // Looser: "lateralus by tool", partial names.
        val parts = q.split(" by ", limit = 2)
        val what = parts[0].trim()
        val by = parts.getOrNull(1)?.trim()
        fun artistOk(a: String) = by == null || norm(a).contains(by)
        albums.firstOrNull { norm(it.title).contains(what) && artistOk(it.artist) }?.let { return AutoPlay(it, 0) }
        LibraryLists.allSongs(albums).firstOrNull {
            val t = it.album.tracks[it.trackIndex]
            norm(t.title).contains(what) && artistOk(t.artist ?: it.album.artist)
        }?.let { return AutoPlay(it.album, it.trackIndex) }
        artists.firstOrNull { norm(it.name).contains(q) }?.let { return resolve(artistId(it.name), src)?.copy(shuffle = true) }
        return null
    }

    /** Typed search in the car: matching artists, then albums, then songs. */
    fun searchRows(query: String, src: AutoSource, limit: Int = 60): List<AutoNode> {
        val q = norm(query)
        if (q.isEmpty()) return emptyList()
        val albums = src.albums.filter { it.isReal }
        val artists = LibraryLists.artists(albums).filter { norm(it.name).contains(q) }.map { a ->
            AutoNode(artistId(a.name), a.name, plural(a.songCount, "song"), browsable = true, playable = true, artAlbum = a.albums.firstOrNull())
        }
        val albumRows = albumRows(albums.filter { norm(it.title).contains(q) || norm(it.artist).contains(q) })
        val songs = albums.flatMap { album ->
            album.tracks.mapIndexedNotNull { i, t ->
                if (!norm(t.title).contains(q)) return@mapIndexedNotNull null
                AutoNode(trackId(albumId(album), i), t.title, t.artist ?: album.artist, playable = true, artAlbum = album)
            }
        }
        return (artists + albumRows + songs).take(limit)
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), "").replace(Regex("\\s+"), " ").trim()

    private fun albumRows(albums: List<Album>) = albums.filter { it.isReal }.map {
        AutoNode(albumId(it), it.title, it.artist, browsable = true, playable = true, artAlbum = it)
    }

    /** Songs keep their own album's cover, also inside mixed lists. */
    private fun trackRows(container: String, queue: Album, src: AutoSource): List<AutoNode> {
        val index = LibraryIndex.of(src.albums)
        return queue.tracks.mapIndexed { i, t ->
            val home = t.originKey?.let { index.entryFor(it)?.album } ?: queue
            AutoNode(trackId(container, i), t.title, t.artist ?: home.artist, playable = true, artAlbum = home)
        }
    }

    private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
}
