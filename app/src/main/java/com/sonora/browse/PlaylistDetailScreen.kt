package com.sonora.browse

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.GlassScene
import com.sonora.data.rememberAlbumAccent
import com.sonora.components.EmptyState
import com.sonora.components.HeaderIconButton
import com.sonora.components.PageInset
import com.sonora.components.PillButton
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.LibraryIndex
import com.sonora.data.rememberAlbumArtwork
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.Playlist
import com.sonora.nowplaying.PlaylistsStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.field

/**
 * Playlist page: a cover mosaic from its first songs, name, optional
 * description (editable), Play / Shuffle, the songs in playlist order
 * with per-row remove, and a delete action that asks first.
 */
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    albums: List<Album>,
    onBack: () -> Unit,
    onPlayAll: (songs: List<LikedEntry>) -> Unit,
    onShuffle: (songs: List<LikedEntry>) -> Unit,
    onPlaySong: (entry: LikedEntry, context: List<LikedEntry>) -> Unit,
    onRemove: (key: String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    session: NowPlayingState? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val songs = remember(playlist.keys, albums) { LibraryIndex.of(albums).resolveOrdered(playlist.keys) }
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    val coverAlbum = songs.firstOrNull()?.album
    val accent = coverAlbum?.let { rememberAlbumAccent(it) }
    GlassScene(album = coverAlbum, accent = accent, modifier = modifier) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "bar") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                Spacer(Modifier.weight(1f))
                HeaderIconButton(Icons.Filled.Edit, "Edit description", { editing = true })
                HeaderIconButton(Icons.Filled.DeleteOutline, "Delete playlist", { confirmDelete = true })
            }
        }
        item(key = "hero") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PageInset),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Mosaic(songs = songs, modifier = Modifier.size(200.dp))
                Spacer(Modifier.height(18.dp))
                Text(
                    playlist.name,
                    style = type.display,
                    color = colors.ivory,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                val duration = songs.sumOf { it.album.tracks[it.trackIndex].durationMs }
                Text(
                    (if (songs.size == 1) "1 song" else "${songs.size} songs") +
                        if (songs.isNotEmpty()) " · ${com.sonora.detail.humanDuration(duration)}" else "",
                    style = type.caption,
                    color = colors.ivoryDim,
                )
                if (playlist.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(playlist.description, style = type.body, color = colors.ivoryDim)
                }
            }
        }
        if (songs.isNotEmpty()) {
            item(key = "actions") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInset, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("Play", { onPlayAll(songs) }, Modifier.weight(1f), icon = Icons.Filled.PlayArrow)
                    PillButton("Shuffle", { onShuffle(songs) }, Modifier.weight(1f), icon = Icons.Filled.Shuffle, primary = false)
                }
            }
        } else {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    message = "This playlist is empty. While a song plays, tap Save in the player to add it here.",
                )
            }
        }
        items(songs, key = { LikedStore.keyFor(it.album, it.trackIndex) }) { song ->
            val key = remember(song) { LikedStore.keyFor(song.album, song.trackIndex) }
            val title = song.album.tracks[song.trackIndex].title
            SongRow(
                entry = song,
                onPlay = { onPlaySong(song, songs) },
                modifier = Modifier.padding(horizontal = PageInset),
                liked = LikedStore.isLiked(key),
                onSwipeLike = { LikedStore.toggle(key) },
                nowPlaying = key == sessionKey,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Remove $title from playlist") { onRemove(key) }
                        .semantics { contentDescription = "Remove $title from playlist" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = colors.ivoryFaint, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.charcoal,
            title = { Text("Delete \"${playlist.name}\"?", style = type.title, color = colors.ivory) },
            text = {
                Text(
                    "The playlist goes away; the songs stay in your library.",
                    style = type.body,
                    color = colors.ivoryDim,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("Delete", style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", style = type.body, color = colors.ivoryDim)
                }
            },
        )
    }
    if (editing) {
        var draft by rememberSaveable { mutableStateOf(playlist.description) }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = colors.charcoal,
            title = { Text("Description", style = type.title, color = colors.ivory) },
            text = {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("What's this playlist for?", style = type.body) },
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
                TextButton(onClick = {
                    PlaylistsStore.setDescription(playlist.id, draft)
                    editing = false
                }) {
                    Text("Save", style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.amber)
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) {
                    Text("Cancel", style = type.body, color = colors.ivoryDim)
                }
            },
        )
    }
}

/** 2x2 cover mosaic of the first distinct albums; one cover if fewer. */
@Composable
private fun Mosaic(songs: List<LikedEntry>, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val shape = RoundedCornerShape(16.dp)
    val covers = remember(songs) { songs.map { it.album }.distinctBy { it.id }.take(4) }
    Box(modifier.clip(shape).background(colors.field), contentAlignment = Alignment.Center) {
        when {
            covers.isEmpty() -> Icon(
                Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = colors.ivoryFaint,
                modifier = Modifier.size(56.dp),
            )
            covers.size < 4 -> {
                val art = rememberAlbumArtwork(covers.first(), ArtSize.CARD)
                CoverArt(art, "", Modifier.fillMaxSize())
            }
            else -> Column(Modifier.fillMaxSize()) {
                for (row in 0 until 2) {
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        for (col in 0 until 2) {
                            val art = rememberAlbumArtwork(covers[row * 2 + col], ArtSize.THUMB)
                            CoverArt(art, "", Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }
    }
}
