package com.sonora.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import kotlin.math.PI
import kotlin.math.sin
import com.sonora.theme.rememberMotionEnabled

/**
 * The SONORA mark drawn live: the app icon's glass lens over violet,
 * magenta and ember light, with a waveform inside. When [breathing] (and
 * motion is allowed) the bars sway like a quiet level meter.
 * Geometry mirrors res/drawable/ic_launcher_* (108-unit grid).
 */
@Composable
fun SonoraMark(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    breathing: Boolean = true,
) {
    val motion = rememberMotionEnabled()
    val transition = rememberInfiniteTransition(label = "mark")
    val phase by if (breathing && motion) {
        transition.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "mark-phase",
        )
    } else {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }
    val swaying = breathing && motion
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = "SONORA" },
    ) {
        val u = this.size.minDimension / 108f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        // Rounded-square of light behind the lens (the adaptive icon background).
        val corner = androidx.compose.ui.geometry.CornerRadius(30f * u)
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF16103A), Color(0xFF2A0C36)), o(0f, 0f), o(108f, 108f)),
            cornerRadius = corner,
        )
        val blobs = listOf(
            Triple(o(30f, 30f), 48f * u, Color(0xFF8F7BFF).copy(alpha = 0.95f)),
            Triple(o(86f, 56f), 46f * u, Color(0xFFE2489C).copy(alpha = 0.85f)),
            Triple(o(44f, 96f), 42f * u, Color(0xFFFF7A45).copy(alpha = 0.75f)),
        )
        blobs.forEach { (c, r, col) ->
            drawRoundRect(
                Brush.radialGradient(listOf(col, col.copy(alpha = 0f)), c, r),
                cornerRadius = corner,
            )
        }
        val centre = o(54f, 54f)
        val lensR = 28.5f * u
        drawCircle(
            Brush.radialGradient(
                0.75f to Color(0x7305030F),
                1f to Color(0x0005030F),
                center = o(54f, 58f),
                radius = 30f * u,
            ),
            30f * u,
            o(54f, 58f),
        )
        drawCircle(
            Brush.linearGradient(listOf(Color(0x61FFFFFF), Color(0x12FFFFFF)), o(34f, 30f), o(74f, 80f)),
            lensR,
            centre,
        )
        drawCircle(
            Brush.radialGradient(0.6f to Color(0x00FFFFFF), 1f to Color(0x38FFFFFF), center = centre, radius = lensR),
            lensR,
            centre,
        )
        drawCircle(
            Brush.linearGradient(
                0f to Color(0xF2FFFFFF),
                0.5f to Color(0x1FFFFFFF),
                1f to Color(0x8CFFFFFF),
                start = o(30f, 30f),
                end = o(78f, 78f),
            ),
            27.8f * u,
            centre,
            style = Stroke(1.3f * u),
        )
        // Bars: x, half-height. They sway around their drawn height.
        val bars = listOf(39.6f to 4.5f, 46.8f to 11f, 54f to 16.5f, 61.2f to 9.5f, 68.4f to 5f)
        val barBrush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE9E2FF)), 37.5f * u, 70.5f * u)
        bars.forEachIndexed { i, (x, half) ->
            val sway = if (swaying) {
                val t = (phase + i * 0.17f) * 2f * PI.toFloat()
                0.78f + 0.22f * (0.5f + 0.5f * sin(t)) + 0.08f * sin(t * 2.3f)
            } else {
                1f
            }
            val h = half * sway
            drawLine(barBrush, o(x, 54f - h), o(x, 54f + h), 4.4f * u, StrokeCap.Round)
        }
        // Specular sweep on the upper left of the lens.
        val spec = androidx.compose.ui.graphics.Path().apply {
            moveTo(30.2f * u, 49f * u)
            arcTo(
                androidx.compose.ui.geometry.Rect(centre, 24.5f * u),
                180f + 11f,
                68f,
                false,
            )
            arcTo(androidx.compose.ui.geometry.Rect(centre, 27f * u), 180f + 75f, -60f, false)
            close()
        }
        drawPath(spec, Brush.linearGradient(listOf(Color(0xBFFFFFFF), Color(0x00FFFFFF)), o(32f, 32f), o(46f, 46f)))
    }
}
