package com.sonora.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonora.theme.LocalSonoraColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/**
 * Live blur source for floating glass: the shell marks its content
 * (backdrop and screens) as the source, and the bars that float over
 * it blur whatever scrolls underneath.
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Height of the floating bars over the content, so lists can pad their
 * end and scroll clear of them. Zero where nothing floats.
 */
val LocalChromeInset = compositionLocalOf { 0.dp }

/**
 * Liquid glass: real backdrop blur under a thin milky or smoky tint,
 * with a bright hairline rim on top and a soft drop shadow, like the
 * floating bars of the glass music layouts. Without a blur source it
 * falls back to an almost opaque tint, never to see-through clutter.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color? = LocalGlassTint.current,
    shadow: Dp = 18.dp,
): Modifier {
    val colors = LocalSonoraColors.current
    val haze = LocalHazeState.current
    val light = colors.isLight
    val base = if (light) Color(0xFFF7F7FA) else Color(0xFF1E1E24)
    val tone = tint?.let { lerp(base, it, if (light) 0.10f else 0.16f) } ?: base
    val rim = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (light) 0.85f else 0.24f),
            Color.White.copy(alpha = if (light) 0.25f else 0.05f),
        ),
    )
    val glass = if (haze != null) {
        Modifier.hazeChild(
            state = haze,
            style = HazeStyle(
                backgroundColor = colors.obsidian,
                tint = HazeTint(tone.copy(alpha = if (light) 0.66f else 0.58f)),
                blurRadius = 26.dp,
                noiseFactor = 0.06f,
            ),
        )
    } else {
        Modifier.background(tone.copy(alpha = 0.94f))
    }
    // Specular sheen: light caught along the top of the glass, fading
    // out by the middle, so the bar reads as a curved surface.
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (light) 0.40f else 0.09f),
        0.55f to Color.Transparent,
    )
    return this
        .shadow(shadow, shape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
        .clip(shape)
        .then(glass)
        .drawBehind { drawRect(sheen) }
        .border(0.8.dp, rim, shape)
}
