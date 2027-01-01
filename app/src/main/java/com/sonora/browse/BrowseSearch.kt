package com.sonora.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sonora.R
import com.sonora.components.LocalChromeInset
import com.sonora.components.PageInset
import com.sonora.components.SectionTitle
import com.sonora.data.Album
import com.sonora.data.ArtistEntry
import com.sonora.data.artistOf
import com.sonora.i18n.tr
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.Playlist

/**
 * Match rank for search: whole-text prefix first, then a word that
 * starts with the query, then anywhere. Stable sorts keep the pane's
 * own order inside each rank.
 */
private fun matchRank(text: String, query: String): Int {
    val q = query.trim()
    return when {
        text.startsWith(q, ignoreCase = true) -> 0
        text.split(' ', '-', '(', '/').any { it.startsWith(q, ignoreCase = true) } -> 1
        else -> 2
    }
}

/**
 * tr(R.string.search_top) search results: a few of the best songs, albums, artists and
 * playlists for the query, each section with See all into its pane.
 */
@Composable
internal fun GroupedResults(
    query: String,
    songs: List<LikedEntry>,
    albums: List<Album>,
    artists: List<ArtistEntry>,
    playlists: List<Playlist>,
    library: List<Album>,
    sessionKey: String?,
    onPlaySong: (LikedEntry, List<LikedEntry>) -> Unit,
    onMore: (LikedEntry) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onSeeAll: (LibraryPane) -> Unit,
) {
    val topSongs = remember(songs, query) {
        songs.sortedBy { matchRank(it.album.tracks[it.trackIndex].title, query) }
    }
    val topAlbums = remember(albums, query) { albums.sortedBy { matchRank(it.title, query) } }
    val topArtists = remember(artists, query) { artists.sortedBy { matchRank(it.name, query) } }
    if (songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty()) {
        NoMatches(query, "")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp + LocalChromeInset.current),
    ) {
        fun header(key: String, title: String, total: Int, shownCount: Int, pane: LibraryPane) {
            item(key = "h-$key") {
                Spacer(Modifier.height(12.dp))
                SectionTitle(
                    title,
                    action = if (total > shownCount) tr(R.string.see_all_n, total) else null,
                    onAction = { onSeeAll(pane) },
                )
                Spacer(Modifier.height(2.dp))
            }
        }
        val rowPad = Modifier.padding(horizontal = PageInset)
        if (topArtists.isNotEmpty()) {
            val shownArtists = topArtists.take(3)
            header("artists", tr(R.string.artists), topArtists.size, shownArtists.size, LibraryPane.ARTISTS)
            items(shownArtists, key = { "a-${it.name}" }) { artist ->
                Box(Modifier.animateItem()) {
                    Box(rowPad) {
                        ArtistRow(
                            name = artist.name,
                            subtitle = countLabel(artist.songCount, R.plurals.songs),
                            album = artist.albums.first(),
                            onOpen = { onOpenArtist(artist.name) },
                        )
                    }
                }
            }
        }
        if (topSongs.isNotEmpty()) {
            val shownSongs = topSongs.take(5)
            header("songs", tr(R.string.songs), topSongs.size, shownSongs.size, LibraryPane.TRACKS)
            items(shownSongs, key = { "s-${it.album.id}#${it.trackIndex}" }) { entry ->
                Box(Modifier.animateItem()) {
                    val key = remember(entry) { LikedStore.keyFor(entry.album, entry.trackIndex) }
                    SongRow(
                        entry = entry,
                        onPlay = { onPlaySong(entry, topSongs) },
                        modifier = rowPad,
                        liked = LikedStore.isLiked(key),
                        nowPlaying = key == sessionKey,
                        subtitle = "${artistOf(entry)} · ${entry.album.title}",
                        onMore = { onMore(entry) },
                    )
                }
            }
        }
        if (topAlbums.isNotEmpty()) {
            val shownAlbums = topAlbums.take(4)
            header("albums", tr(R.string.albums), topAlbums.size, shownAlbums.size, LibraryPane.ALBUMS)
            items(shownAlbums, key = { "al-${it.id}" }) { album ->
                Box(Modifier.animateItem()) {
                    Box(rowPad) { AlbumRow(album = album, onOpen = { onOpenAlbum(album) }) }
                }
            }
        }
        if (playlists.isNotEmpty()) {
            val shownLists = playlists.take(3)
            header("playlists", tr(R.string.playlists), playlists.size, shownLists.size, LibraryPane.PLAYLISTS)
            items(shownLists, key = { "p-${it.id}" }) { playlist ->
                Box(Modifier.animateItem()) {
                    Box(rowPad) {
                        PlaylistRow(playlist = playlist, albums = library, onOpen = { onOpenPlaylist(playlist.id) })
                    }
                }
            }
        }
    }
}
