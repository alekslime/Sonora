package com.sonora.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.R
import com.sonora.components.EmptyState
import com.sonora.components.LocalChromeInset
import com.sonora.components.PageInset
import com.sonora.components.PlayShuffleButtons
import com.sonora.data.Album
import com.sonora.data.FolderNode
import com.sonora.data.FolderTree
import com.sonora.i18n.tr
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.QueueSpec
import com.sonora.nowplaying.QueueSpecs
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography

/**
 * The library as folders on the phone. Tap a folder to go in, back to come
 * out; songs play with everything in the folder (and below it) as the queue.
 */
@Composable
internal fun ColumnScope.FoldersPane(
    albums: List<Album>,
    sessionKey: String?,
    onPlay: (entry: LikedEntry, context: List<LikedEntry>, spec: QueueSpec, shuffle: Boolean) -> Unit,
    onMore: (LikedEntry) -> Unit,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tree = remember(albums) { FolderTree.build(albums) }
    // The folders walked into, newest last; a String so it survives rotation.
    var trail by rememberSaveable { mutableStateOf("") }
    val stack = trail.split('\n').filter { it.isNotEmpty() }
    val node = stack.lastOrNull()?.let { FolderTree.find(tree, it) } ?: tree
    fun up() {
        trail = stack.dropLast(1).joinToString("\n")
    }
    BackHandler(enabled = stack.isNotEmpty()) { up() }
    val atTop = node === tree
    val spec = QueueSpecs.folder(node.path, node.name, node.totalSongs)

    PaneToolbar(
        count = if (atTop) countLabel(node.children.size, R.plurals.folders) else countLabel(node.totalSongs, R.plurals.songs),
    ) {
        if (!atTop && node.totalSongs > 0) {
            PlayShuffleButtons(
                onPlay = { onPlay(node.allSongs.first(), node.allSongs, spec, false) },
                onShuffle = { onPlay(node.allSongs.random(), node.allSongs, spec, true) },
            )
        }
    }
    if (tree.children.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.Folder,
            title = tr(R.string.folders_empty),
            message = tr(R.string.folders_empty_hint),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(start = PageInset, end = PageInset, bottom = 16.dp + LocalChromeInset.current),
    ) {
        if (!atTop) {
            item(key = "up") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(TileShape)
                        .clickable(role = Role.Button, onClickLabel = tr(R.string.folder_up)) { up() }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        node.name,
                        style = type.title,
                        color = colors.ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        items(node.children, key = { "f:" + it.path }, contentType = { "folder" }) { child ->
            FolderRow(child) { trail = (stack + child.path).joinToString("\n") }
        }
        items(node.songs, key = { "s:${it.album.id}#${it.trackIndex}" }, contentType = { "song" }) { entry ->
            val key = remember(entry) { LikedStore.keyFor(entry.album, entry.trackIndex) }
            SongRow(
                entry = entry,
                onPlay = { onPlay(entry, node.allSongs, spec, false) },
                liked = LikedStore.isLiked(key),
                onSwipeLike = { LikedStore.toggle(key) },
                nowPlaying = key == sessionKey,
                onMore = { onMore(entry) },
            )
        }
    }
}

@Composable
private fun FolderRow(folder: FolderNode, onOpen: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(TileShape)
            .clickable(role = Role.Button, onClickLabel = tr(R.string.open_x, folder.name), onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(colors.charcoal),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Folder, contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                folder.name,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val inside = buildList {
                add(countLabel(folder.totalSongs, R.plurals.songs))
                if (folder.children.isNotEmpty()) add(countLabel(folder.children.size, R.plurals.folders))
                if (folder.within.isNotEmpty()) add(tr(R.string.folder_within, folder.within))
            }.joinToString(" · ")
            Text(inside, style = type.caption, color = colors.ivoryDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
