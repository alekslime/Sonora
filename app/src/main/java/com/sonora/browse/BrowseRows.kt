package com.sonora.browse

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.R
import com.sonora.components.CoverArt
import com.sonora.components.EmptyState
import com.sonora.components.PageInset
import com.sonora.components.pressScale
import com.sonora.components.rememberPressScale
import com.sonora.components.rememberTapTick
import com.sonora.components.sharedAlbumArt
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.LibraryIndex
import com.sonora.data.rememberAlbumArtwork
import com.sonora.i18n.tr
import com.sonora.nowplaying.Playlist
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraShapes
import com.sonora.theme.content
import com.sonora.theme.field

internal val TileShape = RoundedCornerShape(18.dp)

/** Count on the left, pane controls on the right; one line. */
@Composable
internal fun PaneToolbar(count: String, controls: @Composable () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = PageInset, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            count,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ivoryDim,
            modifier = Modifier.weight(1f),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            controls()
        }
    }
}

@Composable
internal fun NoMatches(query: String, emptyMessage: String) {
    if (query.isBlank()) {
        EmptyState(icon = Icons.Filled.LibraryMusic, title = tr(R.string.nothing_here_yet), message = emptyMessage)
    } else {
        EmptyState(
            icon = Icons.Filled.SearchOff,
            title = tr(R.string.no_matches),
            message = tr(R.string.search_no_match, query),
        )
    }
}

@Composable
internal fun NewPlaylistRow(onClick: () -> Unit) = ActionRow(Icons.Filled.Add, tr(R.string.new_playlist), onClick)

@Composable
internal fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(TileShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.content.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.ivory, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.ivory)
    }
}

@Composable
internal fun PlaylistRow(playlist: Playlist, albums: List<Album>, onOpen: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val first = remember(playlist.keys, albums) {
        playlist.keys.firstNotNullOfOrNull { LibraryIndex.of(albums).entryFor(it) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(TileShape)
            .clickable(role = Role.Button, onClickLabel = tr(R.string.open_x, playlist.name), onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (first != null) {
            val art = rememberAlbumArtwork(first.album, ArtSize.THUMB)
            CoverArt(art, "", Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
        } else {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.field),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, tint = colors.ivoryDim, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                playlist.name,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                countLabel(playlist.keys.size, R.plurals.songs),
                style = type.caption,
                color = colors.ivoryDim,
            )
        }
    }
}

@Composable
internal fun NewPlaylistDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    var draft by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.charcoal,
        title = { Text(tr(R.string.new_playlist), style = type.title, color = colors.ivory) },
        text = {
            TextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(tr(R.string.playlist_name), style = type.body) },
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
            TextButton(onClick = { onConfirm(draft) }, enabled = draft.isNotBlank()) {
                Text(tr(R.string.create), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr(R.string.cancel), style = type.body, color = colors.ivoryDim)
            }
        },
    )
}

@Composable
internal fun ArtistRow(name: String, subtitle: String, album: Album, onOpen: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.THUMB)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(TileShape)
            .clickable(role = Role.Button, onClickLabel = tr(R.string.open_x, name), onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(art = art, fallbackLetter = "", modifier = Modifier.size(48.dp).clip(CircleShape))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(subtitle, style = type.caption, color = colors.ivoryDim, maxLines = 1)
        }
    }
}

@Composable
internal fun AlbumRow(album: Album, onOpen: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.THUMB)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(TileShape)
            .clickable(role = Role.Button, onClickLabel = tr(R.string.open_x, album.title), onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(art = art, fallbackLetter = "", modifier = Modifier.sharedAlbumArt(album.id, RoundedCornerShape(8.dp)).size(56.dp).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                album.title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (album.year > 0) "${album.artist} · ${album.year}" else album.artist,
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Grid tile: square cover, title, artist. Shared with Home. */
@Composable
fun AlbumTile(album: Album, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.CARD)
    val tick = rememberTapTick()
    val press = rememberPressScale()
    Column(
        modifier
            .pressScale(press)
            .clip(TileShape)
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = tr(R.string.open_x, album.title)) { tick(); onOpen() },
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            modifier = Modifier
                .sharedAlbumArt(album.id, TileShape)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(TileShape),
        )
        Spacer(Modifier.height(8.dp))
        // Two lines for titles: album names were cut to "Afterglow S…".
        Text(
            album.title,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ivory,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            listOfNotNull(album.artist, album.year.takeIf { it > 0 }?.toString()).joinToString(" · "),
            style = type.caption,
            color = colors.ivoryDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
