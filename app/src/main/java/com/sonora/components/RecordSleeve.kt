package com.sonora.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonora.theme.rememberMotionEnabled

/**
 * A cover with its record sliding out to the right, like the app icon.
 * The record is the cover's size; [peek] is how far it sticks out, as a
 * fraction of the cover. While [spinning] (and motion is allowed) the
 * record turns slowly, and it slides a little further out, as if the
 * sleeve were being pulled.
 */
@Composable
fun RecordSleeve(
    art: ImageBitmap?,
    size: Dp,
    modifier: Modifier = Modifier,
    peek: Float = 0.42f,
    spinning: Boolean = false,
    corner: Dp = size * 0.08f,
    fallbackLetter: String = "",
    label: Color = RecordColors.Label,
    shadow: Boolean = false,
    /** Applied to the cover first, e.g. the shared element for the cover flight. */
    coverModifier: Modifier = Modifier,
) {
    val motion = rememberMotionEnabled()
    val turn by if (spinning && motion) {
        rememberInfiniteTransition(label = "sleeve").animateFloat(
            0f,
            360f,
            infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
            label = "sleeve-turn",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val out by animateFloatAsState(
        if (spinning) peek else peek * 0.82f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 220f),
        label = "sleeve-out",
    )
    Box(modifier.size(width = size * (1f + peek), height = size)) {
        Canvas(
            Modifier
                .offset(x = size * out)
                .size(size),
        ) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            rotate(turn, c) { drawRecord(c, this.size.minDimension / 2f * 0.98f, label) }
        }
        val shape = RoundedCornerShape(corner)
        CoverArt(
            art = art,
            fallbackLetter = fallbackLetter,
            modifier = coverModifier
                .size(size)
                .then(if (shadow) Modifier.shadow(18.dp, shape) else Modifier)
                .clip(shape),
        )
    }
}
