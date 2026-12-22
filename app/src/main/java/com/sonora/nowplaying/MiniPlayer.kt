package com.sonora.nowplaying

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.sonora.components.CoverArt
import com.sonora.components.rememberTapTick
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import com.sonora.data.Album
import com.sonora.data.rememberAlbumArtwork
import com.sonora.data.toMinSec
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumAccent
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import com.sonora.theme.frost

private val MiniShape = RoundedCornerShape(20.dp)

/**
 * M11 floating mini-player. Lives above the tab bar on every screen
 * but Now Playing, driven by the app-scoped session (real or demo):
 * cover, identity, a white play disc and a progress hairline. The
 * pill expands to Now Playing; the disc toggles without leaving.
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
    val art = rememberAlbumArtwork(artAlbum, ArtSize.THUMB)
    val tick = rememberTapTick()
    val colors = LocalSonoraColors.current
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
    Surface(
        onClick = onExpand,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Open Now Playing" },
        shape = MiniShape,
        color = if (accent != null) {
            androidx.compose.ui.graphics.lerp(colors.frost, accent.copy(alpha = colors.frost.alpha), 0.4f)
        } else {
            colors.frost
        },
    ) {
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(
                    art = art,
                    fallbackLetter = artAlbum.title.firstOrNull()?.uppercase() ?: "",
                    modifier = heroModifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        session.track.title,
                        style = type.title,
                        color = colors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        artistLine,
                        style = type.caption,
                        color = colors.content.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { tick(); session.toggle() },
                    modifier = Modifier
                        .size(44.dp)
                        .semantics {
                            contentDescription = if (session.isPlaying) "Pause" else "Play"
                        },
                    shape = CircleShape,
                    color = colors.content,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (session.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = colors.contentInverse,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            MiniProgress(
                session = session,
                color = accent ?: colors.content.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
    }
}

/**
 * Times and progress hairline. Isolated so the 10 Hz clock touches only
 * this: the labels recompose once a second, the bar redraws in the
 * draw phase without recomposing anything.
 */
@Composable
private fun MiniProgress(session: NowPlayingState, color: Color, modifier: Modifier = Modifier) {
    val type = LocalSonoraTypography.current
    val colors = LocalSonoraColors.current
    val elapsedMs by remember(session) { derivedStateOf { session.positionMs / 1000 * 1000 } }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                elapsedMs.toMinSec(),
                style = type.caption.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                color = colors.content.copy(alpha = 0.6f),
            )
            Spacer(Modifier.weight(1f))
            Text(
                session.durationMs.toMinSec(),
                style = type.caption.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                color = colors.content.copy(alpha = 0.6f),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .pointerInput(session) {
                    detectTapGestures { offset ->
                        if (session.durationMs > 0) {
                            val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                            session.seekTo((fraction * session.durationMs).toLong())
                        }
                    }
                }
                .drawBehind {
                    val w = size.width * session.fraction
                    if (w > 0f) {
                        drawRoundRect(
                            color,
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    }
                },
        )
    }
}
