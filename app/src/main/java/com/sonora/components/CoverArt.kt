package com.sonora.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.sonora.theme.LocalSonoraColors

/**
 * Cover art tile. While the bitmap loads it shows a flat placeholder,
 * then fades the art in once (180ms). Covers that are already cached
 * draw immediately with no animation. The fade alpha is read in the
 * draw phase only, so it never recomposes the row around it.
 *
 * [fallbackLetter] is kept for call-site compatibility; every album
 * resolves to real or procedural art, so a letter would only flash.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun CoverArt(
    art: ImageBitmap?,
    fallbackLetter: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val colors = LocalSonoraColors.current
    val placeholder = if (colors.isLight) Color(0xFFE4DCCF) else Color(0xFF1F1C1A)
    val alpha = remember { Animatable(if (art != null) 1f else 0f) }
    val loaded = art != null
    LaunchedEffect(loaded) {
        if (loaded && alpha.value < 1f) alpha.animateTo(1f, tween(180))
    }
    Box(modifier.background(placeholder)) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = contentDescription,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = alpha.value },
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * M13 light tick for glass controls. Read once per control cluster
 * and call inside the click handler.
 */
@Composable
fun rememberTapTick(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) {
        {
            if (com.sonora.gesture.GestureConfigStore.config.haptics) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
}
