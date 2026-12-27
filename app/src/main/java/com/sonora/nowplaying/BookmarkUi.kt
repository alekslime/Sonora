package com.sonora.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.R
import com.sonora.components.EmptyState
import com.sonora.data.toMinSec
import com.sonora.i18n.tr
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraShapes
import com.sonora.theme.field

/** "1:23" for a moment, "1:23 – 2:05" for a part. */
fun Bookmark.timeLabel(): String =
    endMs?.let { tr(R.string.time_range, startMs.toMinSec(), it.toMinSec()) } ?: startMs.toMinSec()

/**
 * One bookmark: a star for a favorite part, a bookmark for a moment, its
 * name (or time) and, with [songLine], the song it belongs to. Tapping
 * plays it; ⋯ offers play-the-part, rename and remove.
 */
@Composable
fun BookmarkRow(
    bookmark: Bookmark,
    onPlay: () -> Unit,
    onPlayPart: (() -> Unit)?,
    onRename: () -> Unit,
    modifier: Modifier = Modifier,
    songLine: String? = null,
    ink: Color? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val main = ink ?: colors.ivory
    val title = bookmark.label.ifBlank { bookmark.timeLabel() }
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClickLabel = tr(R.string.play_from_here), onClick = onPlay)
            .padding(start = 24.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (bookmark.isPart) Icons.Filled.Star else Icons.Filled.Bookmark,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = main,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val second = listOfNotNull(
                bookmark.timeLabel().takeIf { bookmark.label.isNotBlank() },
                songLine,
            ).joinToString(" · ")
            if (second.isNotEmpty()) {
                Text(second, style = type.caption, color = main.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = tr(R.string.bookmark_menu, title), tint = main.copy(alpha = 0.7f))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = colors.charcoal) {
            if (onPlayPart != null) {
                DropdownMenuItem(
                    text = { Text(tr(R.string.play_part), color = colors.ivory) },
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, null, tint = colors.ivoryDim) },
                    onClick = { menu = false; onPlayPart() },
                )
            }
            DropdownMenuItem(text = { Text(tr(R.string.rename), color = colors.ivory) }, onClick = { menu = false; onRename() })
            DropdownMenuItem(
                text = { Text(tr(R.string.remove), color = colors.coral) },
                onClick = { menu = false; BookmarkStore.remove(bookmark.id) },
            )
        }
    }
}

@Composable
fun RenameBookmarkDialog(bookmark: Bookmark, onDismiss: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    var draft by rememberSaveable(bookmark.id) { mutableStateOf(bookmark.label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.charcoal,
        title = { Text(bookmark.timeLabel(), style = type.title, color = colors.ivory) },
        text = {
            TextField(
                value = draft,
                onValueChange = { draft = it.take(60) },
                placeholder = { Text(tr(R.string.bookmark_name), style = type.body) },
                singleLine = true,
                shape = SonoraShapes.small,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.field,
                    unfocusedContainerColor = colors.field,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = colors.ivory,
                    unfocusedTextColor = colors.ivory,
                    cursorColor = colors.ivory,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = { BookmarkStore.rename(bookmark.id, draft); onDismiss() }) {
                Text(tr(R.string.save), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(R.string.cancel), style = type.body, color = colors.ivoryDim) }
        },
    )
}

/**
 * The playing song's bookmarks, in a sheet over the player. Tapping one
 * jumps there in the song that is playing; ⋯ can play a part on its own.
 */
@Composable
fun SongBookmarksSheet(
    key: String,
    onSeek: (Long) -> Unit,
    onPlayPart: ((Bookmark) -> Unit)? = null,
) {
    val type = LocalSonoraTypography.current
    val colors = LocalSonoraColors.current
    val marks = BookmarkStore.items.filter { it.key == key }.sortedBy { it.startMs }
    var renaming by remember { mutableStateOf<Bookmark?>(null) }
    Column(Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text(
            tr(R.string.song_bookmarks),
            style = type.title.copy(fontWeight = FontWeight.Bold),
            color = colors.ivory,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
        )
        if (marks.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Bookmark,
                title = tr(R.string.bookmarks_none),
                message = tr(R.string.bookmarks_none_hint),
            )
        }
        marks.forEach { b ->
            BookmarkRow(
                bookmark = b,
                onPlay = { onSeek(b.startMs) },
                onPlayPart = if (b.isPart && onPlayPart != null) ({ onPlayPart(b) }) else null,
                onRename = { renaming = b },
            )
        }
    }
    renaming?.let { RenameBookmarkDialog(it, onDismiss = { renaming = null }) }
}
