package com.sonora.detail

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
 * Album detail: the cover over a wash of its own colour, title and
 * artist, Play / Shuffle, then the numbered track list with the
 * playing track highlighted.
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
    val colors = LocalSonoraColors.current
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    val accent = rememberAlbumAccent(album)
    BackHandler(onBack = onBack)

    GlassScene(album = album, accent = accent, modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "bar") {
                DetailTopBar(onBack = onBack)
            }
            item(key = "hero") {
                AlbumHero(album = album, onOpenArtist = onOpenArtist)
            }
            item(key = "actions") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInset, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("Play", { onPlayAlbum(false) }, Modifier.weight(1f), icon = Icons.Filled.PlayArrow)
                    PillButton(
                        "Shuffle",
                        { onPlayAlbum(true) },
                        Modifier.weight(1f),
                        icon = Icons.Filled.Shuffle,
                        primary = false,
                    )
                }
            }
            // Albums are short: one glass card holds the whole track list.
            item(key = "tracks") {
                GlassCard(Modifier.padding(horizontal = PageInset)) {
                    Column(Modifier.padding(6.dp)) {
                        album.tracks.forEachIndexed { index, track ->
                            AlbumTrackRow(
                                track = track,
                                albumArtist = album.artist,
                                onPlay = { onPlayTrack(index) },
                                nowPlaying = LikedStore.keyFor(album, index) == sessionKey,
                            )
                        }
                    }
                }
            }
            item(key = "footer") {
                Text(
                    listOfNotNull(
                        album.year.takeIf { it > 0 }?.toString(),
                        album.label.takeIf { it.isNotBlank() && it != "Local files" },
                    ).joinToString(" · "),
                    style = LocalSonoraTypography.current.caption,
                    color = colors.ivoryFaint,
                    modifier = Modifier.padding(horizontal = PageInset, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun AlbumHero(album: Album, onOpenArtist: ((String) -> Unit)?) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PageInset),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            contentDescription = "Cover art for ${album.title}",
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(max = 320.dp)
                .aspectRatio(1f)
                .shadow(16.dp, shape)
                .clip(shape),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            album.title,
            style = type.display.copy(fontSize = type.headline.fontSize * 1.1f, lineHeight = type.headline.lineHeight * 1.1f),
            color = colors.ivory,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        val artistModifier = if (onOpenArtist != null && album.artist != "Various artists") {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClickLabel = "Open ${album.artist}") { onOpenArtist(album.artist) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        } else {
            Modifier.padding(vertical = 4.dp)
        }
        Text(
            album.artist,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.amber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = artistModifier,
        )
        Text(
            summaryLine(album),
            style = type.caption,
            color = colors.ivoryDim,
        )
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

@Composable
internal fun DetailTopBar(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.sonora.components.HeaderIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            description = "Back",
            onClick = onBack,
        )
    }
}

@Composable
private fun AlbumTrackRow(
    track: Track,
    albumArtist: String,
    onPlay: () -> Unit,
    nowPlaying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val guest = track.artist?.takeIf { it != albumArtist }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClickLabel = "Play ${track.title}") { tick(); onPlay() }
            .then(if (nowPlaying) Modifier.semantics { stateDescription = "Now playing" } else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp)) {
            if (nowPlaying) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = colors.amber)
            } else {
                Text(
                    track.number.toString(),
                    style = type.body.copy(fontFeatureSettings = "tnum"),
                    color = colors.ivoryFaint,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (nowPlaying) colors.amber else colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (guest != null) {
                Text(guest, style = type.caption, color = colors.ivoryDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            track.durationMs.toMinSec(),
            style = type.caption.copy(fontFeatureSettings = "tnum"),
            color = colors.ivoryFaint,
        )
    }
}
