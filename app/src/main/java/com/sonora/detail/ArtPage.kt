package com.sonora.detail

import com.sonora.components.likePop

import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.components.ArtBackdrop
import com.sonora.components.CoverArt
import com.sonora.components.GlassCircleButton
import com.sonora.components.LocalGlassTint
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraColors

/** Hairline between rows on a page that sits on its art. */
private val RowRule = Color.White.copy(alpha = 0.12f)

/**
 * A page that sits on its own cover, like the player: the vivid blurred
 * art fills the screen in the dark palette (white text whatever the app
 * theme), and glass controls take the cover's tint.
 */
@Composable
fun ArtPageScene(
    album: Album?,
    accent: Color?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(
        LocalSonoraColors provides SonoraColors(),
        LocalGlassTint provides accent,
    ) {
        Box(modifier.fillMaxSize()) {
            ArtBackdrop(album = album, accent = accent, vivid = true)
            content()
        }
    }
}

/**
 * Edge-to-edge artwork from the very top of the page, faded out at the
 * bottom into the blurred copy behind it. [overlay] draws on the faded
 * part (titles, play button).
 */
@Composable
fun ArtPageHero(
    art: ImageBitmap?,
    description: String,
    modifier: Modifier = Modifier,
    fadeFrom: Float = 0.55f,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    Box(modifier.fillMaxWidth()) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            contentDescription = description,
            modifier = Modifier
                .matchParentSize()
                .heroFade(fadeFrom),
        )
        overlay()
    }
}

/** Fades whatever it is applied to out toward the bottom, from [from]. */
fun Modifier.heroFade(from: Float = 0.55f): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(from to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * Top bar that fades in once the hero has scrolled away: a wash of the
 * cover colour behind the status bar and the page title in the middle,
 * so songs never slide under the clock or the floating buttons.
 */
@Composable
fun BoxScope.ArtPageTopBar(listState: LazyListState, title: String, accent: Color?) {
    val type = LocalSonoraTypography.current
    val density = LocalDensity.current
    val threshold = with(density) { 260.dp.toPx() }
    val shown by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > threshold }
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(220), label = "art-top-bar")
    val wash = accent?.let { lerp(it, Color.Black, 0.62f) } ?: Color(0xFF16161C)
    if (alpha > 0f) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .graphicsLayer { this.alpha = alpha }
                .background(Brush.verticalGradient(0f to wash, 0.7f to wash.copy(alpha = 0.92f), 1f to wash.copy(alpha = 0f)))
                .statusBarsPadding()
                .height(72.dp)
                .padding(horizontal = 72.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                title,
                style = type.title.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

/** Glass back button that stays put at the top-left while the page scrolls. */
@Composable
fun BoxScope.ArtPageBackButton(onBack: () -> Unit) {
    GlassCircleButton(
        onClick = onBack,
        description = "Back",
        size = 44.dp,
        modifier = Modifier
            .align(Alignment.TopStart)
            .statusBarsPadding()
            .padding(start = 16.dp, top = 8.dp),
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/**
 * The centred action row: a glass circle each side of a white Play pill.
 */
@Composable
fun ArtPageActions(
    onPlay: () -> Unit,
    leadingIcon: ImageVector,
    leadingDescription: String,
    onLeading: () -> Unit,
    trailingIcon: ImageVector,
    trailingDescription: String,
    onTrailing: () -> Unit,
    modifier: Modifier = Modifier,
    trailingTint: Color = Color.White,
    /** Pops the trailing icon when this turns true (a like). */
    trailingPop: Boolean = false,
) {
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(onClick = onLeading, description = leadingDescription, size = 48.dp) {
            Icon(leadingIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(18.dp))
        Row(
            Modifier
                .height(48.dp)
                .width(152.dp)
                .clip(CircleShape)
                .background(Color.White)
                .clickable(role = Role.Button, onClickLabel = "Play") { tick(); onPlay() }
                .semantics { contentDescription = "Play" },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.Black, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(6.dp))
            Text("Play", style = type.body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold), color = Color.Black)
        }
        Spacer(Modifier.width(18.dp))
        GlassCircleButton(onClick = onTrailing, description = trailingDescription, size = 48.dp) {
            Icon(trailingIcon, contentDescription = null, tint = trailingTint, modifier = Modifier.size(22.dp).likePop(trailingPop))
        }
    }
}

/**
 * One song on an art page: a leading slot (number or cover), title and
 * an optional second line, then a ⋯ button; a hairline runs under the
 * text, not under the leading slot.
 */
@Composable
fun ArtTrackRow(
    title: String,
    onPlay: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    number: Int? = null,
    nowPlaying: Boolean = false,
    divider: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClickLabel = "Play $title") { tick(); onPlay() }
            .then(if (nowPlaying) Modifier.semantics { stateDescription = "Now playing" } else Modifier)
            .padding(start = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        } else {
            Box(Modifier.width(30.dp)) {
                if (nowPlaying) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                } else if (number != null) {
                    Text(
                        number.toString(),
                        style = type.body.copy(fontSize = 16.sp, fontFeatureSettings = "tnum"),
                        color = Color.White.copy(alpha = 0.55f),
                    )
                }
            }
        }
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .drawWithContent {
                    drawContent()
                    if (divider) {
                        drawRect(RowRule, topLeft = Offset(0f, size.height - 1f), size = Size(size.width, 1f))
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    title,
                    style = type.body.copy(fontSize = 16.sp, fontWeight = if (nowPlaying) FontWeight.SemiBold else FontWeight.Normal),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = type.caption,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = "More for $title") { tick(); onMore() }
                    .semantics { contentDescription = "More options for $title" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
    }
}

/** Section title like "Top Songs >" on an art page. */
@Composable
fun ArtSectionTitle(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val type = LocalSonoraTypography.current
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = Color.White)
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
