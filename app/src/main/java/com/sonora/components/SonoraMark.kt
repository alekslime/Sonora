package com.sonora.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonora.theme.rememberMotionEnabled

/** The icon's colours: bone paper, ink record, groove lines, label orange. */
object RecordColors {
    val Bone = Color(0xFFEDE6DA)
    val Ink = Color(0xFF141414)
    val Groove = Color(0xFF2C2C2C)
    val Label = Color(0xFFE4572E)
}

/**
 * The SONORA mark drawn live: the app icon's black record with its orange
 * label, sliding off the corner of a bone tile. When [breathing] (and
 * motion is allowed) the record turns slowly, like a platter at rest.
 * Geometry mirrors res/drawable/ic_launcher_* (record centred at 61.67 on
 * the 108 grid; the tile is the 72-unit visible area).
 */
@Composable
fun SonoraMark(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    breathing: Boolean = true,
) {
    val motion = rememberMotionEnabled()
    val turn by if (breathing && motion) {
        rememberInfiniteTransition(label = "mark").animateFloat(
            0f,
            360f,
            infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
            label = "mark-turn",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = "Spindle" },
    ) {
        val u = this.size.minDimension / 72f
        val tile = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, 72f * u, 72f * u, CornerRadius(22f * u)))
        }
        clipPath(tile) {
            drawRect(RecordColors.Bone)
            // 61.67 on the 108 grid is 43.67 inside the 72-unit tile.
            val c = Offset(43.67f * u, 43.67f * u)
            rotate(turn, c) { drawRecord(c, 32.67f * u) }
        }
    }
}

/**
 * A record in the icon's style: ink disc, three fine grooves, orange
 * label with two printed lines and a spindle hole. [radius] is the disc.
 */
fun DrawScope.drawRecord(center: Offset, radius: Float, label: Color = RecordColors.Label) {
    val k = radius / 32.67f
    drawCircle(RecordColors.Ink, radius, center)
    for (r in floatArrayOf(28f, 23.67f, 19.33f)) {
        drawCircle(RecordColors.Groove, r * k, center, style = Stroke((0.6f * k).coerceAtLeast(1f)))
    }
    drawCircle(label, 10.67f * k, center)
    val line = 1.4f * k
    drawRoundRect(
        RecordColors.Bone,
        Offset(center.x - 5.4f * k, center.y + 3.6f * k),
        Size(8.6f * k, line),
        CornerRadius(line / 2f),
    )
    drawRoundRect(
        RecordColors.Bone,
        Offset(center.x - 5.4f * k, center.y + 6.2f * k),
        Size(5.8f * k, line),
        CornerRadius(line / 2f),
    )
    drawCircle(RecordColors.Bone, (1.5f * k).coerceAtLeast(1.5f), center)
}
