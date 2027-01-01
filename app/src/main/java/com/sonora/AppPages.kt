package com.sonora

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sonora.browse.ArtistDetailScreen
import com.sonora.browse.FavoritePartsScreen
import com.sonora.browse.PlaylistDetailScreen
import com.sonora.data.Album
import com.sonora.data.LibraryIndex
import com.sonora.detail.AlbumDetailScreen
import com.sonora.i18n.tr
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.PlaylistsStore
import com.sonora.nowplaying.QueueSpec
import com.sonora.nowplaying.QueueSpecs
import kotlin.random.Random

/** What a page opened on top of the tabs can ask of the app. */
internal class PageActions(
    val push: (Destination) -> Unit,
    val pop: () -> Unit,
    /** Closes the given page, unless something else is on top by now. */
    val leave: (Destination) -> Unit,
    val playQueue: (entry: LikedEntry, context: List<LikedEntry>, spec: QueueSpec, shuffle: Boolean) -> Unit,
    val playAlbum: (album: Album, trackIndex: Int, positionMs: Long, shuffle: Boolean) -> Unit,
)

/** For a page whose artist, playlist or album no longer exists. */
@Composable
private fun LeaveGonePage(page: Destination, pages: PageActions) = LaunchedEffect(page) { pages.leave(page) }

@Composable
internal fun ArtistRoute(
    destination: Destination.ArtistPage,
    albums: List<Album>,
    pages: PageActions,
    session: NowPlayingState?,
) {
    val entry = LibraryIndex.of(albums).artistByName[destination.name]
    if (entry == null) {
        LeaveGonePage(destination, pages)
    } else {
        val spec = QueueSpecs.artist(entry.name, entry.songCount)
        ArtistDetailScreen(
            entry = entry,
            onBack = pages.pop,
            onPlayAll = { pages.playQueue(it.first(), it, spec, false) },
            onShuffle = { pages.playQueue(it.first(), it, spec, true) },
            onPlaySong = { song, context -> pages.playQueue(song, context, spec, false) },
            session = session,
            onOpenAlbum = { pages.push(Destination.Detail(it.id)) },
            appearsOn = remember(entry) { LibraryIndex.of(albums).appearsOn(entry.name) },
        )
    }
}

@Composable
internal fun SmartPlaylistRoute(
    destination: Destination.SmartPage,
    albums: List<Album>,
    pages: PageActions,
    session: NowPlayingState?,
) {
    val smart = com.sonora.nowplaying.SmartPlaylistsStore.lists.firstOrNull { it.id == destination.id }
    if (smart == null) {
        LeaveGonePage(destination, pages)
    } else {
        var editingSmart by remember(smart.id) { mutableStateOf(false) }
        var smartMenu by remember(smart.id) { mutableStateOf<LikedEntry?>(null) }
        com.sonora.browse.SmartPlaylistScreen(
            playlist = smart,
            albums = albums,
            onBack = pages.pop,
            onPlay = { entry, songs, shuffle ->
                pages.playQueue(entry, songs, QueueSpecs.smart(smart.id, smart.name, songs.size), shuffle)
            },
            onMore = { smartMenu = it },
            onEdit = { editingSmart = true },
            onDelete = {
                com.sonora.nowplaying.SmartPlaylistsStore.delete(smart.id)
                pages.pop()
            },
            session = session,
        )
        if (editingSmart) {
            com.sonora.components.GlassSheet(onDismiss = { editingSmart = false }, expanded = true) {
                com.sonora.browse.SmartPlaylistEditor(smart, albums) { editingSmart = false }
            }
        }
        smartMenu?.let { entry ->
            com.sonora.browse.SongMenuSheet(
                entry = entry,
                onDismiss = { smartMenu = null },
                onOpenAlbum = { pages.push(Destination.Detail(it.id)) },
                onOpenArtist = { pages.push(Destination.ArtistPage(it)) },
            )
        }
    }
}

@Composable
internal fun FavoritePartsRoute(
    albums: List<Album>,
    pages: PageActions,
) {
    FavoritePartsScreen(
        albums = albums,
        onBack = pages.pop,
        onPlayParts = { parts, start ->
            val id = if (parts.size == 1) {
                com.sonora.nowplaying.FavoriteParts.queueOne(parts[0].id)
            } else {
                com.sonora.nowplaying.FavoriteParts.QUEUE_ALL
            }
            val album = com.sonora.nowplaying.FavoriteParts.album(
                id,
                tr(R.string.favorite_parts),
                com.sonora.nowplaying.FavoriteParts.resolve(parts, albums),
            )
            if (album != null && album.isReal) {
                pages.playAlbum(album, start, 0L, false)
            }
        },
        onPlayMoment = { mark ->
            val entry = LibraryIndex.of(albums).entryFor(mark.key)
            if (entry != null && entry.album.isReal) {
                pages.playAlbum(entry.album, entry.trackIndex, mark.startMs, false)
            }
        },
    )
}

@Composable
internal fun PlaylistRoute(
    destination: Destination.PlaylistPage,
    albums: List<Album>,
    pages: PageActions,
    session: NowPlayingState?,
) {
    val playlist = PlaylistsStore.lists.firstOrNull { it.id == destination.id }
    if (playlist == null) {
        LeaveGonePage(destination, pages)
    } else {
        val songs = LikedStore.resolveOrdered(playlist.keys, albums)
        val spec = QueueSpecs.playlist(playlist.id, playlist.name, songs.size)
        PlaylistDetailScreen(
            playlist = playlist,
            albums = albums,
            onBack = pages.pop,
            onPlayAll = { pages.playQueue(it.first(), it, spec, false) },
            onShuffle = { pages.playQueue(it.first(), it, spec, true) },
            onPlaySong = { song, context -> pages.playQueue(song, context, spec, false) },
            onRemove = { PlaylistsStore.removeTrack(playlist.id, it) },
            onDelete = {
                PlaylistsStore.delete(playlist.id)
                pages.pop()
            },
            session = session,
            onOpenAlbum = { pages.push(Destination.Detail(it.id)) },
            onOpenArtist = { pages.push(Destination.ArtistPage(it)) },
        )
    }
}

@Composable
internal fun AlbumRoute(
    destination: Destination.Detail,
    album: Album?,
    albums: List<Album>,
    pages: PageActions,
    session: NowPlayingState?,
) {
    // Its files were deleted, or an edit moved its songs to another album.
    if (album == null) LeaveGonePage(destination, pages) else AlbumDetailScreen(
        album = album,
        session = session,
        onOpenArtist = { name ->
            if (LibraryIndex.of(albums).artistByName[name] != null) {
                pages.push(Destination.ArtistPage(name))
            }
        },
        onBack = pages.pop,
        onPlayAlbum = { shuffle ->
            val start = if (shuffle) Random.nextInt(album.tracks.size) else 0
            pages.playAlbum(album, start, 0L, shuffle)
        },
        onPlayTrack = { index -> pages.playAlbum(album, index, 0L, false) },
        onResume = if (!album.isReal) null else { index, positionMs -> pages.playAlbum(album, index, positionMs, false) },
    )
}
