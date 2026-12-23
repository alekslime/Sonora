package com.sonora.detail

import androidx.compose.foundation.lazy.rememberLazyListState
import com.sonora.browse.SongMenuSheet
import com.sonora.nowplaying.LikedEntry
import com.sonora.components.GlassSheet
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.GlassCard
import com.sonora.components.GlassScene
import com.sonora.components.PageInset
import com.sonora.components.PillButton
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.Track
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.rememberAlbumArtwork
import com.sonora.data.toMinSec
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography

/**
 * Album page on its own cover: the art runs edge to edge from the top
 * and melts into its blur, the title block sits on the fade, then a
 * white Play pill between Shuffle and Like-album glass circles and the
 * plain numbered track list, each song with a ⋯ menu (like, playlists).
 */
@Composable
fun AlbumDetailScreen(
    album: Album,
    onBack: () -> Unit,
    onPlayAlbum: (shuffle: Boolean) -> Unit,
    onPlayTrack: (Int) -> Unit,
    modifier: Modifier = Modifier,
    session: NowPlayingState? = null,
    onOpenArtist: ((String) -> Unit)? = null,
) {
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    val accent = rememberAlbumAccent(album)
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
    val type = LocalSonoraTypography.current
    var menuFor by rememberSaveable { mutableStateOf<Int?>(null) }
    val keys = remember(album.id) { album.tracks.indices.map { LikedStore.keyFor(album, it) } }
    val allLiked = keys.isNotEmpty() && keys.all { LikedStore.isLiked(it) }

    ArtPageScene(album = album, accent = accent, modifier = modifier) {
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
        ) {
            item(key = "hero") {
                ArtPageHero(
                    art = art,
                    description = "Cover art for ${album.title}",
                    modifier = Modifier.aspectRatio(0.92f),
                    fadeFrom = 0.5f,
                    listState = listState,
                    sharedAlbumId = album.id,
                ) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            album.title,
                            style = type.headline,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val canOpenArtist = onOpenArtist != null && album.artist != "Various artists"
                        Text(
                            album.artist,
                            style = type.body.copy(fontSize = 19.sp, fontWeight = FontWeight.Medium),
                            color = accent?.let { lerp(it, Color.White, 0.55f) } ?: Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (canOpenArtist) {
                                        Modifier.clickable(role = Role.Button, onClickLabel = "Open ${album.artist}") {
                                            onOpenArtist?.invoke(album.artist)
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                        Text(
                            listOfNotNull(
                                album.year.takeIf { it > 0 }?.toString(),
                                summaryLine(album),
                            ).joinToString(" · "),
                            style = type.caption,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            }
            item(key = "actions") {
                ArtPageActions(
                    onPlay = { onPlayAlbum(false) },
                    leadingIcon = Icons.Filled.Shuffle,
                    leadingDescription = "Shuffle album",
                    onLeading = { onPlayAlbum(true) },
                    trailingIcon = if (allLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    trailingDescription = if (allLiked) "Unlike every song" else "Like every song",
                    onTrailing = {
                        val target = !allLiked
                        keys.forEach { if (LikedStore.isLiked(it) != target) LikedStore.toggle(it) }
                    },
                    trailingTint = if (allLiked) LocalSonoraColors.current.energy else Color.White,
                    trailingPop = allLiked,
                    modifier = Modifier.padding(top = 18.dp, bottom = 14.dp),
                )
            }
            itemsIndexed(album.tracks, key = { index, _ -> "t$index" }) { index, track ->
                ArtTrackRow(
                    title = track.title,
                    subtitle = track.artist?.takeIf { it != album.artist },
                    number = track.number,
                    nowPlaying = keys[index] == sessionKey,
                    onPlay = { onPlayTrack(index) },
                    onMore = { menuFor = index },
                    divider = index < album.tracks.lastIndex,
                )
            }
            item(key = "footer") {
                Text(
                    listOfNotNull(
                        album.label.takeIf { it.isNotBlank() && it != "Local files" },
                        "${if (album.tracks.size == 1) "1 song" else "${album.tracks.size} songs"}, ${humanDuration(album.totalDurationMs)}",
                    ).joinToString(" · "),
                    style = type.caption,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                )
            }
        }
        ArtPageTopBar(listState, album.title, accent)
        ArtPageBackButton(onBack)
        menuFor?.let { index ->
            SongMenuSheet(
                entry = LikedEntry(album, index),
                onDismiss = { menuFor = null },
                // Already on this album's page.
                onOpenAlbum = null,
                onOpenArtist = onOpenArtist,
            )
        }
    }
}

/** "6 songs · 14 min" / "1 song · 3 min" / "12 songs · 1 hr 5 min". */
internal fun summaryLine(album: Album): String {
    val count = album.tracks.size
    val songs = if (count == 1) "1 song" else "$count songs"
    return "$songs · ${humanDuration(album.totalDurationMs)}"
}

internal fun humanDuration(ms: Long): String {
    val minutes = ((ms + 30_000L) / 60_000L).coerceAtLeast(if (ms > 0) 1L else 0L)
    if (minutes < 60) return "$minutes min"
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0L) "$h hr" else "$h hr $m min"
}

