package com.sonora.browse

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonora.R
import com.sonora.components.EmptyState
import com.sonora.components.FastScroller
import com.sonora.components.HeaderIconButton
import com.sonora.components.LocalChromeInset
import com.sonora.components.PageInset
import com.sonora.components.PillTabs
import com.sonora.components.PlayShuffleButtons
import com.sonora.components.ScreenHeader
import com.sonora.components.SearchField
import com.sonora.components.SortMenu
import com.sonora.data.Album
import com.sonora.data.AlbumSort
import com.sonora.data.ArtistSort
import com.sonora.data.LibraryIndex
import com.sonora.data.LibraryLists
import com.sonora.data.LibrarySort
import com.sonora.data.PlaylistFiles
import com.sonora.data.SongSort
import com.sonora.data.artistOf
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.PlaylistsStore
import com.sonora.nowplaying.QueueSpec
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraMotion
import com.sonora.theme.content
import com.sonora.theme.field
import kotlinx.coroutines.launch

internal enum class LibraryPane(private val labelRes: Int) {
    TRACKS(R.string.songs),
    ALBUMS(R.string.albums),
    ARTISTS(R.string.artists),
    PLAYLISTS(R.string.playlists),
    FOLDERS(R.string.folders),
    ;

    // Read on use, not stored: the language can change while the app runs.
    val label: String get() = tr(labelRes)
}

/** What the file picker offers for playlists; file managers label .m3u files in several ways. */
private val M3U_TYPES = arrayOf(
    "audio/x-mpegurl", "audio/mpegurl", "application/x-mpegurl", "application/vnd.apple.mpegurl",
    "text/plain", "application/octet-stream",
)

/**
 * Library tab: search on top, then Songs / Albums / Artists /
 * Playlists. Each pane has one quiet toolbar line (count + sort) so
 * the list starts high on the screen. Song taps play the visible list
 * as the queue; swipe a song to like it. Pull down to rescan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    albums: List<Album>,
    onOpenAlbum: (Album) -> Unit,
    modifier: Modifier = Modifier,
    demo: Boolean = false,
    onExitDemo: (() -> Unit)? = null,
    onPlaySong: (entry: LikedEntry, context: List<LikedEntry>) -> Unit = { _, _ -> },
    onShuffleSongs: (context: List<LikedEntry>) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onOpenPlaylist: (String) -> Unit = {},
    onOpenFavoriteParts: () -> Unit = {},
    onOpenSmart: (String) -> Unit = {},
    onPlayFolder: (entry: LikedEntry, context: List<LikedEntry>, spec: QueueSpec, shuffle: Boolean) -> Unit = { _, _, _, _ -> },
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    session: NowPlayingState? = null,
    onOpenSettings: (() -> Unit)? = null,
    /** Bumped by the search button: show songs and focus the field. */
    searchRequest: Int = 0,
) {
    val colors = LocalSonoraColors.current
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(AlbumSort.TITLE) }
    var songSort by rememberSaveable { mutableStateOf(SongSort.TITLE) }
    var artistSort by rememberSaveable { mutableStateOf(ArtistSort.NAME) }
    var grid by rememberSaveable { mutableStateOf(true) }
    var pane by rememberSaveable { mutableStateOf(LibraryPane.TRACKS) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var smartEditing by rememberSaveable { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<LikedEntry?>(null) }
    val context = LocalContext.current
    val importScope = rememberCoroutineScope()
    val importPlaylist = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importScope.launch {
            val result = runCatching { PlaylistFiles.import(context, uri, albums) }.getOrNull()
            val message = if (result == null) {
                tr(R.string.playlist_import_none)
            } else {
                tr(R.string.playlist_import_added, result.matched, result.lines, result.playlist.name)
            }
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            result?.let { onOpenPlaylist(it.playlist.id) }
        }
    }
    // While a query is typed the tabs gain tr(R.string.search_top) (null): grouped results
    // across the library. Picking a tab narrows to that pane.
    var searchPane by rememberSaveable { mutableStateOf<LibraryPane?>(null) }
    val searching = query.isNotBlank()
    LaunchedEffect(searching) { if (!searching) searchPane = null }
    val shown: LibraryPane? = if (searching) searchPane else pane
    val songCount = remember(albums) { LibraryIndex.of(albums).entries.size }

    // Derived lists are memoised per input: typing, sorting or a track
    // change used to re-filter and re-sort the whole library on every
    // recomposition, for all four panes at once.
    val visibleAlbums = remember(albums, query, sort) {
        albums
            .filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true)
            }
            .let { LibrarySort.albums(it, sort) }
    }
    val visibleSongs = remember(albums, query, songSort) {
        LibraryLists.allSongs(albums).filter {
            query.isBlank() ||
                it.album.tracks[it.trackIndex].title.contains(query, ignoreCase = true) ||
                artistOf(it).contains(query, ignoreCase = true) ||
                it.album.title.contains(query, ignoreCase = true)
        }.let { LibrarySort.songs(it, songSort) }
    }
    val visibleArtists = remember(albums, query, artistSort) {
        LibraryLists.artists(albums).filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true)
        }.let { LibrarySort.artists(it, artistSort) }
    }
    val allPlaylists = PlaylistsStore.lists
    val playlists = remember(allPlaylists, query) {
        allPlaylists.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchRequest) {
        if (searchRequest > 0) {
            searchPane = null
            runCatching { searchFocus.requestFocus() }
        }
    }
    val tracksState = rememberLazyListState()
    val albumsState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsState = rememberLazyListState()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = tr(R.string.library),
                subtitle = if (demo) {
                    tr(R.string.demo_library) + " · " + trCount(R.plurals.albums, albums.size)
                } else {
                    trCount(R.plurals.albums, albums.size) + " · " + trCount(R.plurals.songs, songCount)
                },
                actions = {
                    if (demo && onExitDemo != null) {
                        DemoExitChip(onExitDemo)
                    }
                    if (onOpenSettings != null) {
                        HeaderIconButton(
                            icon = Icons.Filled.Settings,
                            description = tr(R.string.settings),
                            onClick = onOpenSettings,
                        )
                    }
                },
            )
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = tr(R.string.search_library_hint),
                modifier = Modifier.padding(horizontal = PageInset, vertical = 4.dp),
                focusRequester = searchFocus,
            )
            Spacer(Modifier.height(8.dp))
            if (searching) {
                PillTabs(
                    // Folders have no search results; six tabs would not fit either.
                    entries = listOf<LibraryPane?>(null) + LibraryPane.entries.filter { it != LibraryPane.FOLDERS },
                    selected = searchPane,
                    label = { it?.label ?: tr(R.string.search_top) },
                    onSelect = { picked ->
                        searchPane = picked
                        if (picked != null) pane = picked
                    },
                )
            } else {
                PillTabs(
                    entries = LibraryPane.entries,
                    selected = pane,
                    label = { it.label },
                    onSelect = { pane = it },
                )
            }
            Spacer(Modifier.height(4.dp))

            // Panes slide toward the tab you picked, like the pill above them.
            AnimatedContent(
                targetState = shown,
                transitionSpec = {
                    val dir = if ((targetState?.ordinal ?: -1) >= (initialState?.ordinal ?: -1)) 1 else -1
                    ContentTransform(
                        targetContentEnter = slideInHorizontally(SonoraMotion.pageSpring()) { dir * it / 12 } +
                            fadeIn(tween(SonoraMotion.TAB_MILLIS + 40, delayMillis = 20)),
                        initialContentExit = slideOutHorizontally(SonoraMotion.pageSpring()) { -dir * it / 18 } +
                            fadeOut(tween(SonoraMotion.TAB_MILLIS)),
                    )
                },
                label = "library-pane",
                modifier = Modifier.fillMaxSize(),
            ) { target ->
                // Each pane stacks a toolbar over its list: give it its own column
                // (AnimatedContent lays children out in a box).
                Column(Modifier.fillMaxSize()) {
                    when (target) {
                        null -> GroupedResults(
                            query = query,
                            songs = visibleSongs,
                            albums = visibleAlbums,
                            artists = visibleArtists,
                            playlists = playlists,
                            library = albums,
                            sessionKey = sessionKey,
                            onPlaySong = onPlaySong,
                            onMore = { menuFor = it },
                            onOpenAlbum = onOpenAlbum,
                            onOpenArtist = onOpenArtist,
                            onOpenPlaylist = onOpenPlaylist,
                            onSeeAll = { target ->
                                searchPane = target
                                pane = target
                            },
                        )
                        LibraryPane.TRACKS -> {
                            PaneToolbar(count = countLabel(visibleSongs.size, R.plurals.songs)) {
                                SortMenu(SongSort.entries, songSort, { it.label }, { songSort = it })
                                if (visibleSongs.isNotEmpty()) {
                                    PlayShuffleButtons(
                                        onPlay = { onPlaySong(visibleSongs.first(), visibleSongs) },
                                        onShuffle = { onShuffleSongs(visibleSongs) },
                                    )
                                }
                            }
                            if (visibleSongs.isEmpty()) {
                                NoMatches(query, tr(R.string.songs_empty))
                            } else {
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    LazyColumn(
                                        state = tracksState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 16.dp + LocalChromeInset.current),
                                    ) {
                                        items(
                                            visibleSongs,
                                            key = { entry -> "${entry.album.id}#${entry.trackIndex}" },
                                            contentType = { "song" },
                                        ) { entry ->
                                            Box(Modifier.animateItem()) {
                                                val key = remember(entry) { LikedStore.keyFor(entry.album, entry.trackIndex) }
                                                SongRow(
                                                    entry = entry,
                                                    onPlay = { onPlaySong(entry, visibleSongs) },
                                                    liked = LikedStore.isLiked(key),
                                                    onSwipeLike = { LikedStore.toggle(key) },
                                                    nowPlaying = key == sessionKey,
                                                    onMore = { menuFor = entry },
                                                )
                                            }
                                        }
                                    }
                                    FastScroller(tracksState, sectionFor = { index ->
                                        visibleSongs.getOrNull(index)?.let { song ->
                                            LibrarySort.songSection(song, songSort)
                                        } ?: ""
                                    })
                                }
                            }
                        }
                        LibraryPane.ALBUMS -> {
                            PaneToolbar(count = countLabel(visibleAlbums.size, R.plurals.albums)) {
                                SortMenu(AlbumSort.entries, sort, { it.label }, { sort = it })
                                HeaderIconButton(
                                    icon = if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                    description = if (grid) tr(R.string.show_as_list) else tr(R.string.show_as_grid),
                                    onClick = { grid = !grid },
                                    tint = colors.ivoryDim,
                                )
                            }
                            if (visibleAlbums.isEmpty()) {
                                NoMatches(query, tr(R.string.albums_empty))
                            } else if (grid) {
                                Box(Modifier.fillMaxSize()) {
                                LazyVerticalGrid(
                                    state = albumsGridState,
                                    columns = GridCells.Adaptive(150.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = PageInset, end = PageInset, top = 4.dp, bottom = 20.dp + LocalChromeInset.current),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    items(visibleAlbums, key = { it.id }, contentType = { "album" }) { album ->
                                        Box(Modifier.animateItem()) {
                                            AlbumTile(album = album, onOpen = { onOpenAlbum(album) })
                                        }
                                    }
                                }
                                FastScroller(gridState = albumsGridState, sectionFor = {
                                    visibleAlbums.getOrNull(it)?.let { album -> LibrarySort.albumSection(album, sort) } ?: ""
                                })
                                }
                            } else {
                                Box(Modifier.fillMaxSize()) {
                                    LazyColumn(
                                        state = albumsState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 16.dp + LocalChromeInset.current),
                                    ) {
                                        items(visibleAlbums, key = { it.id }, contentType = { "album" }) { album ->
                                            Box(Modifier.animateItem()) {
                                                AlbumRow(album = album, onOpen = { onOpenAlbum(album) })
                                            }
                                        }
                                    }
                                    FastScroller(albumsState, sectionFor = {
                                        visibleAlbums.getOrNull(it)?.let { album -> LibrarySort.albumSection(album, sort) } ?: ""
                                    })
                                }
                            }
                        }
                        LibraryPane.ARTISTS -> {
                            PaneToolbar(count = countLabel(visibleArtists.size, R.plurals.artists)) {
                                SortMenu(ArtistSort.entries, artistSort, { it.label }, { artistSort = it })
                            }
                            if (visibleArtists.isEmpty()) {
                                NoMatches(query, tr(R.string.artists_empty))
                            } else {
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    LazyColumn(
                                        state = artistsState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 16.dp + LocalChromeInset.current),
                                    ) {
                                        items(visibleArtists, key = { it.name }, contentType = { "artist" }) { artist ->
                                            Box(Modifier.animateItem()) {
                                                ArtistRow(
                                                    name = artist.name,
                                                    subtitle = countLabel(artist.songCount, R.plurals.songs) + " · " +
                                                        countLabel(artist.albums.size, R.plurals.albums),
                                                    album = artist.albums.first(),
                                                    onOpen = { onOpenArtist(artist.name) },
                                                )
                                            }
                                        }
                                    }
                                    FastScroller(artistsState, sectionFor = {
                                        visibleArtists.getOrNull(it)?.let { artist ->
                                            LibrarySort.artistSection(artist, artistSort)
                                        } ?: ""
                                    })
                                }
                            }
                        }
                        LibraryPane.FOLDERS -> FoldersPane(
                            albums = albums,
                            sessionKey = sessionKey,
                            onPlay = onPlayFolder,
                            onMore = { menuFor = it },
                        )
                        LibraryPane.PLAYLISTS -> {
                            PaneToolbar(count = countLabel(playlists.size, R.plurals.playlists)) {}
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 16.dp + LocalChromeInset.current),
                            ) {
                                item(key = "new") {
                                    NewPlaylistRow(onClick = { naming = true })
                                }
                                if (!demo) {
                                    item(key = "import") {
                                        ActionRow(Icons.Filled.FileOpen, tr(R.string.playlist_import)) {
                                            importPlaylist.launch(M3U_TYPES)
                                        }
                                    }
                                    item(key = "parts") {
                                        ActionRow(Icons.Filled.Star, tr(R.string.favorite_parts), onClick = onOpenFavoriteParts)
                                    }
                                    item(key = "new-smart") {
                                        ActionRow(Icons.Filled.AutoAwesome, tr(R.string.new_smart_playlist)) { smartEditing = true }
                                    }
                                    items(com.sonora.nowplaying.SmartPlaylistsStore.lists, key = { "smart-" + it.id }) { smart ->
                                        Box(Modifier.animateItem()) {
                                            SmartPlaylistRow(smart, albums) { onOpenSmart(smart.id) }
                                        }
                                    }
                                }
                                if (playlists.isEmpty()) {
                                    item(key = "empty") {
                                        EmptyState(
                                            icon = Icons.AutoMirrored.Filled.QueueMusic,
                                            title = if (query.isBlank()) tr(R.string.playlists_empty) else tr(R.string.no_matches),
                                            message = if (query.isBlank()) {
                                                tr(R.string.playlists_empty_hint)
                                            } else {
                                                tr(R.string.playlists_no_match, query)
                                            },
                                        )
                                    }
                                }
                                items(playlists, key = { it.id }) { playlist ->
                                    Box(Modifier.animateItem()) {
                                        PlaylistRow(
                                            playlist = playlist,
                                            albums = albums,
                                            onOpen = { onOpenPlaylist(playlist.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    menuFor?.let { entry ->
        SongMenuSheet(
            entry = entry,
            onDismiss = { menuFor = null },
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
        )
    }
    if (smartEditing) {
        com.sonora.components.GlassSheet(onDismiss = { smartEditing = false }, expanded = true) {
            SmartPlaylistEditor(initial = null, albums = albums, onDone = { smartEditing = false })
        }
    }
    if (naming) {
        NewPlaylistDialog(
            onConfirm = { PlaylistsStore.create(it); naming = false },
            onDismiss = { naming = false },
        )
    }
}

internal fun countLabel(n: Int, @androidx.annotation.PluralsRes id: Int) = trCount(id, n)

@Composable
private fun DemoExitChip(onExitDemo: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Text(
        tr(R.string.use_my_music),
        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = colors.ivory,
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.content.copy(alpha = 0.10f))
            .clickable(role = Role.Button, onClickLabel = tr(R.string.use_my_music_library), onClick = onExitDemo)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}
