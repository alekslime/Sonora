package com.sonora.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.R
import com.sonora.components.EmptyState
import com.sonora.components.LocalChromeInset
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.LibraryIndex
import com.sonora.detail.ArtPageBackButton
import com.sonora.detail.ArtPageScene
import com.sonora.detail.ArtPageTopBar
import com.sonora.detail.ArtSectionTitle
import com.sonora.detail.PageInk
import com.sonora.detail.PageInkDeep
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.nowplaying.Bookmark
import com.sonora.nowplaying.BookmarkRow
import com.sonora.nowplaying.BookmarkStore
import com.sonora.nowplaying.RenameBookmarkDialog
import com.sonora.theme.LocalSonoraTypography

/**
 * Every bookmark in the library: favorite parts first (play them all back
 * to back, or one on its own), then moments (each plays its song from
 * there). Newest first within each.
 */
@Composable
fun FavoritePartsScreen(
    albums: List<Album>,
    onBack: () -> Unit,
    onPlayParts: (parts: List<Bookmark>, start: Int) -> Unit,
    onPlayMoment: (Bookmark) -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = LocalSonoraTypography.current
    val index = remember(albums) { LibraryIndex.of(albums) }
    val all = BookmarkStore.items.filter { index.entryFor(it.key) != null }.sortedByDescending { it.createdAt }
    val parts = all.filter { it.isPart }
    val moments = all.filterNot { it.isPart }
    val cover = all.firstOrNull()?.let { index.entryFor(it.key)?.album }
    var renaming by remember { mutableStateOf<Bookmark?>(null) }
    val tick = rememberTapTick()
    fun songLine(b: Bookmark): String? = index.entryFor(b.key)?.let { e ->
        val track = e.album.tracks[e.trackIndex]
        "${track.title} · ${track.artist ?: e.album.artist}"
    }
    ArtPageScene(album = cover, accent = null, modifier = modifier) {
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
        ) {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 72.dp, start = 24.dp, end = 24.dp)) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = PageInk, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(14.dp))
                    Text(
                        tr(R.string.favorite_parts).uppercase(),
                        style = type.display.copy(fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp),
                        color = PageInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            trCount(R.plurals.parts_n, parts.size),
                            trCount(R.plurals.bookmarks_n, moments.size).takeIf { moments.isNotEmpty() },
                        ).joinToString(" · "),
                        style = type.caption,
                        color = PageInk.copy(alpha = 0.6f),
                    )
                }
            }
            if (parts.isNotEmpty()) {
                item(key = "play") {
                    Row(
                        Modifier
                            .padding(start = 24.dp, top = 18.dp, bottom = 6.dp)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(PageInk)
                            .clickable(role = Role.Button) { tick(); onPlayParts(parts.reversed(), 0) }
                            .padding(horizontal = 22.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PageInkDeep, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(R.string.play_favorite_parts), style = type.title.copy(fontSize = 16.sp), color = PageInkDeep)
                    }
                }
            }
            if (all.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Filled.Star,
                        title = tr(R.string.bookmarks_none),
                        message = tr(R.string.bookmarks_none_hint),
                    )
                }
            }
            if (parts.isNotEmpty()) {
                item(key = "parts-title") { ArtSectionTitle(tr(R.string.favorite_parts), Modifier.padding(top = 12.dp)) }
                items(parts, key = { it.id }) { b ->
                    BookmarkRow(
                        bookmark = b,
                        onPlay = { onPlayParts(listOf(b), 0) },
                        onPlayPart = null,
                        onRename = { renaming = b },
                        songLine = songLine(b),
                        ink = PageInk,
                    )
                }
            }
            if (moments.isNotEmpty()) {
                item(key = "moments-title") { ArtSectionTitle(tr(R.string.moments), Modifier.padding(top = 12.dp)) }
                items(moments, key = { it.id }) { b ->
                    BookmarkRow(
                        bookmark = b,
                        onPlay = { onPlayMoment(b) },
                        onPlayPart = null,
                        onRename = { renaming = b },
                        songLine = songLine(b),
                        ink = PageInk,
                    )
                }
            }
        }
        ArtPageTopBar(listState, tr(R.string.favorite_parts), null)
        ArtPageBackButton(onBack)
    }
    renaming?.let { RenameBookmarkDialog(it, onDismiss = { renaming = null }) }
}
