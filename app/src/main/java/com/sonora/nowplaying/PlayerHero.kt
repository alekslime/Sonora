package com.sonora.nowplaying

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.R
import com.sonora.components.CoverArt
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumArtwork
import com.sonora.i18n.tr
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content

private val ArtShape = RoundedCornerShape(28.dp)

/** Countdown chip shown under the title while a sleep timer runs. */
@Composable
private fun SleepPill(onClick: () -> Unit, tint: Color?, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val remaining = when {
        SleepTimer.endOfSong -> tr(R.string.end_of_song)
        SleepTimer.endOfAlbum -> tr(R.string.end_of_album)
        else -> SleepTimer.format(SleepTimer.remainingMs)
    }
    Row(
        modifier
            .heightIn(min = 28.dp)
            .clip(CircleShape)
            .background((tint ?: colors.content).copy(alpha = 0.22f))
            .clickable(role = Role.Button, onClickLabel = tr(R.string.change_sleep_timer)) { tick(); onClick() }
            .semantics {
                contentDescription = when {
                    SleepTimer.endOfSong -> tr(R.string.sleep_cd_song)
                    SleepTimer.endOfAlbum -> tr(R.string.sleep_cd_album)
                    else -> tr(R.string.sleep_cd_left, remaining)
                }
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Bedtime,
            contentDescription = null,
            tint = colors.content,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            remaining,
            style = type.caption.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = colors.content,
        )
    }
}

/**
 * Frosted-glass circle. The backdrop behind it is pre-blurred artwork,
 * which is what makes the translucent fill read as liquid glass.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ObsidianArtwork(
    album: Album,
    onOpenLiquid: () -> Unit,
    modifier: Modifier = Modifier,
    glow: Color? = null,
    playing: Boolean = true,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
    // The cover settles back slightly while paused and springs forward on
    // play, like a record being set down; the shadow scales with it.
    val restScale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.93f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
        label = "art-rest",
    )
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
    Box(
        heroModifier
            .then(modifier)
            .graphicsLayer {
                scaleX = restScale
                scaleY = restScale
            }
            .shadow(
                if (glow != null) 24.dp else 12.dp,
                ArtShape,
                ambientColor = glow ?: Color.Black,
                spotColor = glow ?: Color.Black,
            )
            .clip(ArtShape)
            .coverLongPress(onOpenLiquid),
        contentAlignment = Alignment.Center,
    ) {
        // One layer: the old three-card stack with an offscreen alpha
        // mask cost three crossfades and a saveLayer every frame.
        Crossfade(targetState = art, animationSpec = tween(320), label = "hero-art") { current ->
            CoverArt(
                art = current,
                fallbackLetter = album.title.firstOrNull()?.uppercase() ?: "",
                contentDescription = tr(R.string.cover_art_for, album.title),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Edge-to-edge cover for the portrait player: cropped to fill the
 * width and faded out at the bottom into the blurred copy beneath it.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PlayerHero(
    album: Album,
    onOpenLiquid: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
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
    Box(
        heroModifier
            .then(modifier)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0.52f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
            .coverLongPress(onOpenLiquid),
    ) {
        Crossfade(targetState = art, animationSpec = tween(320), label = "hero-art") { current ->
            CoverArt(
                art = current,
                fallbackLetter = album.title.firstOrNull()?.uppercase() ?: "",
                contentDescription = tr(R.string.cover_art_for, album.title),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * The cover opens the visualizer on long-press only: a stray tap while
 * swiping between songs no longer throws you into a full-screen show.
 * TalkBack offers it as the long-press action.
 */
private fun Modifier.coverLongPress(onOpenLiquid: () -> Unit): Modifier = this
    .pointerInput(onOpenLiquid) {
        detectTapGestures(onLongPress = { onOpenLiquid() })
    }
    .semantics {
        onLongClick(label = tr(R.string.open_liquid)) { onOpenLiquid(); true }
    }

/** Grab handle at the top (tap to close) and the sleep countdown under it. */
@Composable
internal fun PlayerGrabber(onBack: () -> Unit, onOpenSleep: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .statusBarsPadding()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width = 72.dp, height = 28.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = tr(R.string.close_player), onClick = onBack)
                .semantics { contentDescription = tr(R.string.close_player) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.6f)),
            )
        }
        if (SleepTimer.isActive) {
            Spacer(Modifier.height(4.dp))
            SleepPill(onClick = onOpenSleep, tint = null)
        }
    }
}
