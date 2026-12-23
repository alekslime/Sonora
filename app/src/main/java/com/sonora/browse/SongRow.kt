package com.sonora.browse

import com.sonora.components.RowGlassPress
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.SwipeLike
import com.sonora.components.rememberTapTick
import com.sonora.data.ArtSize
import com.sonora.data.artistOf
import com.sonora.data.rememberAlbumArtwork
import com.sonora.data.toMinSec
import com.sonora.nowplaying.LikedEntry
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography

private val ThumbShape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

/**
 * The one song row used by every list (tracks, artist, playlist,
 * liked, history): cover, title, artist, and a trailing slot that
 * shows the duration by default. The playing song gets an accent
 * title and an equalizer badge on its cover rather than a dot that
 * shifts the layout. Optional swipe-to-like in either direction.
 */
@Composable
fun SongRow(
    entry: LikedEntry,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") enterIndex: Int = 0,
    liked: Boolean = false,
    onSwipeLike: (() -> Unit)? = null,
    nowPlaying: Boolean = false,
    artSize: Dp = 48.dp,
    subtitle: String? = null,
    /** Opens the song menu: adds a ⋯ button and long-press. */
    onMore: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val art = rememberAlbumArtwork(entry.album, ArtSize.THUMB)
    val track = entry.album.tracks[entry.trackIndex]
    val row: @Composable () -> Unit = {
        TrackRowLayout(
            art = art,
            title = track.title,
            subtitle = subtitle ?: artistOf(entry),
            onClick = onPlay,
            onLongClick = onMore,
            nowPlaying = nowPlaying,
            artSize = artSize,
            modifier = modifier,
            trailing = trailing ?: {
                Text(
                    track.durationMs.toMinSec(),
                    style = LocalSonoraTypography.current.caption,
                    color = LocalSonoraColors.current.ivoryFaint,
                )
                if (onMore != null) {
                    SongMoreButton(track.title, onMore)
                }
            },
        )
    }
    if (onSwipeLike != null) {
        SwipeLike(liked = liked, onToggle = onSwipeLike) { row() }
    } else {
        row()
    }
}

/**
 * Layout half of [SongRow], also used where the cover comes from
 * elsewhere. 64dp tall with a 48dp cover by default.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRowLayout(
    art: ImageBitmap?,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    nowPlaying: Boolean = false,
    artSize: Dp = 48.dp,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(ThumbShape)
            .combinedClickable(
                interactionSource = null,
                indication = RowGlassPress,
                role = Role.Button,
                onClickLabel = "Play $title",
                onLongClickLabel = if (onLongClick != null) "More options for $title" else null,
                onLongClick = onLongClick?.let { { tick(); it() } },
            ) { tick(); onClick() }
            .then(if (nowPlaying) Modifier.semantics { stateDescription = "Now playing" } else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(artSize).clip(ThumbShape)) {
            CoverArt(art = art, fallbackLetter = "", modifier = Modifier.fillMaxSize())
            if (nowPlaying) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(artSize * 0.5f),
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (nowPlaying) colors.accent else colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

/** ⋯ at the end of a song row; 48dp target, quiet glyph. */
@Composable
fun SongMoreButton(title: String, onClick: () -> Unit) {
    val colors = LocalSonoraColors.current
    val tick = rememberTapTick()
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = "More for $title") { tick(); onClick() }
            .semantics { contentDescription = "More options for $title" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = colors.ivoryDim, modifier = Modifier.size(22.dp))
    }
}
