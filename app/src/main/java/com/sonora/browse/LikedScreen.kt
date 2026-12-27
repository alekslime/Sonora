package com.sonora.browse

import com.sonora.components.pressScale
import com.sonora.components.rememberPressScale
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import com.sonora.components.LocalChromeInset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.EmptyState
import com.sonora.components.FastScroller
import com.sonora.components.HeaderIconButton
import com.sonora.components.PageInset
import com.sonora.components.PlayShuffleButtons
import com.sonora.components.ScreenHeader
import com.sonora.components.SearchField
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.artistOf
import com.sonora.data.initialOf
import com.sonora.data.rememberAlbumArtwork
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/**
 * Liked tab: every hearted song across the library, resolved against
 * the current scan. Play or shuffle them all, tap one to play from it,
 * tap the heart (or swipe the row) to unlike.
 */
@Composable
fun LikedScreen(
    albums: List<Album>,
    onPlayQueue: (entry: LikedEntry, context: List<LikedEntry>) -> Unit,
    modifier: Modifier = Modifier,
    session: NowPlayingState? = null,
    onOpenLibrary: (() -> Unit)? = null,
    onShuffle: (context: List<LikedEntry>) -> Unit = {},
    onOpenAlbum: ((Album) -> Unit)? = null,
    onOpenArtist: ((String) -> Unit)? = null,
) {
    val colors = LocalSonoraColors.current
    var menuFor by remember { mutableStateOf<LikedEntry?>(null) }
    menuFor?.let { entry ->
        SongMenuSheet(
            entry = entry,
            onDismiss = { menuFor = null },
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
        )
    }
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    var query by rememberSaveable { mutableStateOf("") }
    var grid by rememberSaveable { mutableStateOf(false) }
    val likedKeys = LikedStore.liked
    val all = remember(likedKeys, albums) { LikedStore.resolve(likedKeys, albums) }
    val entries = remember(all, query) {
        if (query.isBlank()) {
            all
        } else {
            all.filter { entry ->
                entry.album.tracks[entry.trackIndex].title.contains(query, ignoreCase = true) ||
                    artistOf(entry).contains(query, ignoreCase = true) ||
                    entry.album.title.contains(query, ignoreCase = true)
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        ScreenHeader(
            title = tr(R.string.liked_songs),
            subtitle = when (all.size) {
                0 -> tr(R.string.nothing_yet)
                else -> trCount(R.plurals.songs, all.size)
            },
            actions = {
                if (all.isNotEmpty()) {
                    HeaderIconButton(
                        icon = if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        description = if (grid) tr(R.string.show_as_list) else tr(R.string.show_as_grid),
                        onClick = { grid = !grid },
                    )
                    PlayShuffleButtons(
                        onPlay = { entries.firstOrNull()?.let { onPlayQueue(it, entries) } },
                        onShuffle = { if (entries.isNotEmpty()) onShuffle(entries) },
                        enabled = entries.isNotEmpty(),
                    )
                }
            },
        )
        if (all.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Filled.FavoriteBorder,
                    title = tr(R.string.liked_empty),
                    message = tr(R.string.liked_empty_hint),
                    actionLabel = if (onOpenLibrary != null) tr(R.string.browse_library) else null,
                    onAction = onOpenLibrary,
                )
            }
            return
        }
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = tr(R.string.search_liked),
            modifier = Modifier.padding(horizontal = PageInset, vertical = 4.dp),
        )
        if (entries.isEmpty()) {
            EmptyState(icon = Icons.Filled.SearchOff, title = tr(R.string.no_matches), message = tr(R.string.nothing_matches, query))
            return
        }
        Spacer(Modifier.height(8.dp))
        if (grid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 20.dp + LocalChromeInset.current),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(entries, key = { LikedStore.keyFor(it.album, it.trackIndex) }) { entry ->
                    Box(Modifier.animateItem()) {
                        LikedTile(
                            entry = entry,
                            nowPlaying = LikedStore.keyFor(entry.album, entry.trackIndex) == sessionKey,
                            onPlay = { onPlayQueue(entry, entries) },
                            onMore = { menuFor = entry },
                        )
                    }
                }
            }
        } else {
            val listState = rememberLazyListState()
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 16.dp + LocalChromeInset.current),
                ) {
                    items(entries, key = { LikedStore.keyFor(it.album, it.trackIndex) }) { entry ->
                        Box(Modifier.animateItem()) {
                            val key = remember(entry) { LikedStore.keyFor(entry.album, entry.trackIndex) }
                            SongRow(
                                entry = entry,
                                onPlay = { onPlayQueue(entry, entries) },
                                liked = true,
                                onSwipeLike = { LikedStore.toggle(key) },
                                nowPlaying = key == sessionKey,
                                onMore = { menuFor = entry },
                            )
                        }
                    }
                }
                FastScroller(listState, sectionFor = { index ->
                    entries.getOrNull(index)?.let { initialOf(it.album.tracks[it.trackIndex].title) } ?: ""
                })
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LikedTile(entry: LikedEntry, nowPlaying: Boolean, onPlay: () -> Unit, onMore: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(entry.album, ArtSize.CARD)
    val track = entry.album.tracks[entry.trackIndex]
    val tick = rememberTapTick()
    val shape = RoundedCornerShape(12.dp)
    val press = rememberPressScale(0.97f)
    // Long-press opens the same song menu the list rows have.
    Column(
        Modifier
            .pressScale(press)
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                interactionSource = press.interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = tr(R.string.play_x, track.title),
                onLongClickLabel = tr(R.string.more_options_for, track.title),
                onLongClick = { tick(); onMore() },
            ) { tick(); onPlay() },
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            track.title,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = if (nowPlaying) colors.accent else colors.ivory,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            artistOf(entry),
            style = type.caption,
            color = colors.ivoryDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
