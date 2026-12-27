package com.sonora.browse

import com.sonora.data.M3u
import com.sonora.data.PlaylistFiles
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.filled.SaveAlt
import com.sonora.detail.heroSize
import com.sonora.detail.heroOverlayScroll
import com.sonora.detail.heroParallax
import com.sonora.detail.ArtPageTopBar
import androidx.compose.foundation.lazy.rememberLazyListState
import com.sonora.detail.heroFade
import com.sonora.detail.ArtTrackRow
import com.sonora.detail.ArtPageActions
import com.sonora.detail.ArtPageBackButton
import com.sonora.detail.ArtPageScene
import com.sonora.nowplaying.PlusSheet
import com.sonora.components.rememberTapTick
import com.sonora.components.SheetRow
import com.sonora.components.SheetGroup
import com.sonora.components.GlassCircleButton
import com.sonora.components.GlassSheet
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.sp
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
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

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
    onOpenAlbum: ((Album) -> Unit)? = null,
    onOpenArtist: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    session: NowPlayingState? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val songs = remember(playlist.keys, albums) { LibraryIndex.of(albums).resolveOrdered(playlist.keys) }
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    val tick = rememberTapTick()
    val coverAlbum = songs.firstOrNull()?.album
    val context = LocalContext.current
    val exportScope = rememberCoroutineScope()
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        if (uri != null) exportScope.launch {
            val message = runCatching { PlaylistFiles.export(context, uri, playlist, albums) }
                .fold({ tr(R.string.playlist_file_saved, trCount(R.plurals.songs, it)) }, { tr(R.string.playlist_file_failed) })
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    val accent = coverAlbum?.let { rememberAlbumAccent(it) }
    ArtPageScene(album = coverAlbum, accent = accent, modifier = modifier) {
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
        ) {
            item(key = "hero") {
                // Sleeve hero, as on album pages: the mosaic with a record
                // sliding out, the name in label type beneath.
                val screen = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
                val coverSize = (screen * 0.56f).coerceAtMost(300.dp)
                val playingHere = session?.isPlaying == true && sessionKey != null && sessionKey in playlist.keys
                Column(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 60.dp)
                        .heroOverlayScroll(listState),
                ) {
                    com.sonora.components.RecordSleeve(
                        size = coverSize,
                        peek = 0.5f,
                        spinning = playingHere,
                        corner = coverSize * 0.035f,
                        shadow = true,
                        modifier = Modifier.padding(start = 24.dp),
                    ) {
                        Mosaic(songs = songs, shape = RectangleShape, modifier = Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        playlist.name.uppercase(),
                        style = type.display.copy(fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp),
                        color = com.sonora.detail.PageInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    val duration = songs.sumOf { it.album.tracks[it.trackIndex].durationMs }
                    Text(
                        tr(R.string.playlist) + " · " + trCount(R.plurals.songs, songs.size) +
                            if (songs.isNotEmpty()) " · ${com.sonora.detail.humanDuration(duration)}" else "",
                        style = type.caption,
                        color = com.sonora.detail.PageInk.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                    )
                }
            }
            if (songs.isNotEmpty()) {
                item(key = "actions") {
                    ArtPageActions(
                        onPlay = { onPlayAll(songs) },
                        leadingIcon = Icons.Filled.Shuffle,
                        leadingDescription = tr(R.string.shuffle_playlist),
                        onLeading = { onShuffle(songs) },
                        trailingIcon = Icons.Filled.Edit,
                        trailingDescription = tr(R.string.edit_description),
                        onTrailing = { editing = true },
                        horizontalArrangement = Arrangement.Start,
                        gap = 12.dp,
                        modifier = Modifier.padding(start = 24.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
            }
            if (playlist.description.isNotBlank()) {
                item(key = "desc") {
                    Text(
                        playlist.description,
                        style = type.body,
                        color = com.sonora.detail.PageInk.copy(alpha = 0.75f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClickLabel = tr(R.string.edit_description)) { tick(); editing = true }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    )
                }
            }
            if (songs.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        title = tr(R.string.playlist_empty),
                        message = tr(R.string.playlist_empty_hint),
                    )
                }
            } else {
                item(key = "gap") { Spacer(Modifier.height(8.dp)) }
            }
            itemsIndexed(songs, key = { _, song -> LikedStore.keyFor(song.album, song.trackIndex) }) { index, song ->
                Box(Modifier.animateItem()) {
                    val key = LikedStore.keyFor(song.album, song.trackIndex)
                    val thumb = rememberAlbumArtwork(song.album, ArtSize.THUMB)
                    ArtTrackRow(
                        title = song.album.tracks[song.trackIndex].title,
                        subtitle = listOf(song.album.tracks[song.trackIndex].artist ?: song.album.artist, song.album.title).joinToString(" · "),
                        nowPlaying = key == sessionKey,
                        onPlay = { onPlaySong(song, songs) },
                        onMore = { menuFor = key },
                        divider = index < songs.lastIndex,
                        leading = {
                            CoverArt(
                                art = thumb,
                                fallbackLetter = "",
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        },
                    )
                }
            }
        }
        ArtPageTopBar(listState, playlist.name, accent)
        ArtPageBackButton(onBack)
        GlassCircleButton(
            onClick = { confirmDelete = true },
            description = tr(R.string.delete_playlist),
            size = 44.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 16.dp, top = 8.dp),
        ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = com.sonora.detail.PageInk, modifier = Modifier.size(22.dp))
        }
        if (songs.isNotEmpty()) {
            // .m3u for other players and computers.
            GlassCircleButton(
                onClick = { exportFile.launch(M3u.fileNameFor(playlist.name)) },
                description = tr(R.string.save_playlist_file),
                size = 44.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 70.dp, top = 8.dp),
            ) {
                Icon(Icons.Filled.SaveAlt, contentDescription = null, tint = com.sonora.detail.PageInk, modifier = Modifier.size(22.dp))
            }
        }
        menuFor?.let { key ->
            songs.firstOrNull { LikedStore.keyFor(it.album, it.trackIndex) == key }?.let { song ->
                SongMenuSheet(
                    entry = song,
                    onDismiss = { menuFor = null },
                    onOpenAlbum = onOpenAlbum,
                    onOpenArtist = onOpenArtist,
                    extra = {
                        SheetGroup {
                            SheetRow(
                                icon = Icons.Filled.RemoveCircleOutline,
                                title = tr(R.string.remove_from_x, playlist.name),
                                onClick = {
                                    menuFor = null
                                    onRemove(key)
                                },
                                destructive = true,
                            )
                        }
                    },
                )
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.charcoal,
            title = { Text(tr(R.string.delete_playlist_q, playlist.name), style = type.title, color = colors.ivory) },
            text = {
                Text(
                    tr(R.string.delete_playlist_body),
                    style = type.body,
                    color = colors.ivoryDim,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(tr(R.string.delete), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(tr(R.string.cancel), style = type.body, color = colors.ivoryDim)
                }
            },
        )
    }
    if (editing) {
        var draft by rememberSaveable { mutableStateOf(playlist.description) }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = colors.charcoal,
            title = { Text(tr(R.string.description), style = type.title, color = colors.ivory) },
            text = {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(tr(R.string.description_hint), style = type.body) },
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
                    Text(tr(R.string.save), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) {
                    Text(tr(R.string.cancel), style = type.body, color = colors.ivoryDim)
                }
            },
        )
    }
}

/** 2x2 cover mosaic of the first distinct albums; one cover if fewer. */
@Composable
internal fun Mosaic(
    songs: List<LikedEntry>,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
) {
    val colors = LocalSonoraColors.current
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
                val art = rememberAlbumArtwork(covers.first(), ArtSize.HERO)
                CoverArt(art, "", Modifier.fillMaxSize())
            }
            else -> Column(Modifier.fillMaxSize()) {
                for (row in 0 until 2) {
                    Row(Modifier.weight(1f).fillMaxWidth()) {
                        for (col in 0 until 2) {
                            val art = rememberAlbumArtwork(covers[row * 2 + col], ArtSize.CARD)
                            CoverArt(art, "", Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }
    }
}
