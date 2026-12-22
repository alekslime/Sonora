package com.sonora.nowplaying

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.rememberAlbumArtwork
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse

private val MiniShape = RoundedCornerShape(18.dp)

/**
 * Floating mini-player above the tab bar on every screen but Now
 * Playing: cover, title and artist, play/pause and next. Progress is a
 * hairline along the bottom edge, drawn in the draw phase so the 10 Hz
 * clock never recomposes the pill. Tap the pill to open the player.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(
    session: NowPlayingState,
    artistLine: String,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    /** Origin album for the cover; virtual queues resolve the library. */
    artAlbum: Album = session.album,
) {
    val type = LocalSonoraTypography.current
    val colors = LocalSonoraColors.current
    val art = rememberAlbumArtwork(artAlbum, ArtSize.THUMB)
    val accent = rememberAlbumAccent(artAlbum)
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "now-playing-art"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }
    val base = if (colors.isLight) Color.White else Color(0xFF1C1B29)
    val fill = if (accent != null) lerp(base, accent, if (colors.isLight) 0.16f else 0.22f) else base
    val progressTrack = colors.content.copy(alpha = 0.10f)
    val progressFill = accent?.let { if (colors.isLight) lerp(it, Color.Black, 0.2f) else it } ?: colors.content
    Surface(
        onClick = onExpand,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Now playing: ${session.track.title}. Open player" },
        shape = MiniShape,
        color = fill,
        shadowElevation = if (colors.isLight) 6.dp else 0.dp,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    val h = 2.dp.toPx()
                    val y = size.height - h
                    drawRect(progressTrack, Offset(0f, y), Size(size.width, h))
                    drawRect(progressFill, Offset(0f, y), Size(size.width * session.fraction, h))
                }
                .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(
                art = art,
                fallbackLetter = "",
                modifier = heroModifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    session.track.title,
                    style = type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                )
                Text(
                    artistLine,
                    style = type.caption,
                    color = colors.ivoryDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            MiniButton(
                description = if (session.isPlaying) "Pause" else "Play",
                onClick = { session.toggle() },
                solid = true,
            ) {
                Icon(
                    if (session.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = colors.contentInverse,
                    modifier = Modifier.size(24.dp),
                )
            }
            MiniButton(description = "Next track", onClick = { session.next() }) {
                Icon(
                    Icons.Filled.SkipNext,
                    contentDescription = null,
                    tint = colors.ivory,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun MiniButton(
    description: String,
    onClick: () -> Unit,
    solid: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val colors = LocalSonoraColors.current
    val tick = rememberTapTick()
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description) { tick(); onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (solid) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .then(Modifier.drawWithContent { drawCircle(colors.content); drawContent() }),
                contentAlignment = Alignment.Center,
            ) { icon() }
        } else {
            icon()
        }
    }
}
