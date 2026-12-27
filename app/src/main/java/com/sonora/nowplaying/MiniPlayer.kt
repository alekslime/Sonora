package com.sonora.nowplaying

import com.sonora.theme.rememberMotionEnabled
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawBehind
import com.sonora.components.pressScale
import com.sonora.components.rememberPressScale
import androidx.compose.foundation.LocalIndication
import com.sonora.components.liquidGlass
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import com.sonora.theme.calmMarquee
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
import com.sonora.components.LocalGlassTint
import com.sonora.components.glassFill
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.rememberAlbumArtwork
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import com.sonora.i18n.tr
import com.sonora.R

private val MiniShape = RoundedCornerShape(28.dp)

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
    // Liquid glass pill, tinted by the cover it is playing.
    val tick = rememberTapTick()
    val press = rememberPressScale(0.98f)
    val motion = rememberMotionEnabled()
    val progressTrack = colors.content.copy(alpha = 0.12f)
    // On milk glass a pale cover colour would vanish: pull it toward ink.
    val progressFill = colors.accent
    Row(
        modifier
            .pressScale(press)
            .liquidGlass(MiniShape, tint = accent ?: LocalGlassTint.current)
            .fillMaxSize()
            // Progress hairline along the foot of the pill, inside the
            // round ends. Read in the draw phase: the 10 Hz clock only
            // redraws this line, never recomposes the pill.
            .drawBehind {
                val inset = size.height / 2f
                val y = size.height - 2.5.dp.toPx()
                val w = size.width - inset * 2
                if (w <= 0f) return@drawBehind
                val stroke = 2.dp.toPx()
                drawLine(progressTrack, Offset(inset, y), Offset(inset + w, y), stroke, StrokeCap.Round)
                val f = session.fraction
                if (f > 0f) {
                    drawLine(progressFill, Offset(inset, y), Offset(inset + w * f, y), stroke, StrokeCap.Round)
                }
            }
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = tr(R.string.open_player)) { tick(); onExpand() }
            .semantics { contentDescription = tr(R.string.now_playing_open, session.track.title) }
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            modifier = heroModifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        // A new song rises into place instead of swapping in.
        AnimatedContent(
            targetState = session.trackIndex,
            transitionSpec = {
                if (motion) {
                    (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(200)) { -it / 2 })
                } else {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                }
            },
            modifier = Modifier.weight(1f),
            label = "mini-track",
        ) { index ->
        val track = session.album.tracks.getOrNull(index) ?: session.track
        Column(Modifier.fillMaxWidth()) {
            Text(
                track.title,
                style = type.body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.calmMarquee(),
            )
            Text(
                artistLine,
                style = type.caption.copy(fontSize = 12.sp),
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        }
        MiniButton(
            description = if (session.isPlaying) tr(R.string.pause) else tr(R.string.play),
            onClick = { session.toggle() },
        ) {
            Crossfade(
                targetState = session.isPlaying,
                animationSpec = tween(if (motion) 160 else 0),
                label = "mini-play",
            ) { playing ->
                Icon(
                    if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = colors.content,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        MiniButton(description = tr(R.string.next_track), onClick = { session.next() }) {
            Icon(
                Icons.Filled.FastForward,
                contentDescription = null,
                tint = colors.content,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun MiniButton(
    description: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val tick = rememberTapTick()
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description) { tick(); onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}
