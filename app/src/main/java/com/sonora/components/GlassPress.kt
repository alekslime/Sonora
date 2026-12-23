package com.sonora.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.content
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Press feedback for list rows: instead of a grey ripple, a pane of
 * glass settles under the row (a faint fill brighter at the top, with a
 * hairline edge) and melts away on release. It comes in fast so a tap
 * reads instantly and leaves slowly so it is still seen after a quick
 * tap. [inset] pulls it in from edge-to-edge rows.
 */
class GlassPress(
    private val corner: Dp = 14.dp,
    private val inset: Dp = 0.dp,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        GlassPressNode(interactionSource, corner, inset)

    override fun equals(other: Any?) = other is GlassPress && other.corner == corner && other.inset == inset

    override fun hashCode() = 31 * corner.hashCode() + inset.hashCode()
}

private class GlassPressNode(
    private val source: InteractionSource,
    private val corner: Dp,
    private val inset: Dp,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private val level = Animatable(0f)
    private var running: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> animate(1f, press = true)
                    is PressInteraction.Release, is PressInteraction.Cancel -> animate(0f, press = false)
                }
            }
        }
    }

    private fun animate(target: Float, press: Boolean) {
        running?.cancel()
        running = coroutineScope.launch {
            level.animateTo(
                target,
                if (press) spring(dampingRatio = 1f, stiffness = 1400f) else tween(360),
            ) { invalidateDraw() }
        }
    }

    override fun ContentDrawScope.draw() {
        val t = level.value
        if (t > 0f) {
            val tint = currentValueOf(LocalSonoraColors).content
            val pad = inset.toPx()
            val r = CornerRadius(corner.toPx())
            val topLeft = Offset(pad, 0f)
            val paneSize = Size(size.width - 2 * pad, size.height)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to tint.copy(alpha = 0.13f * t),
                    1f to tint.copy(alpha = 0.06f * t),
                ),
                topLeft = topLeft,
                size = paneSize,
                cornerRadius = r,
            )
            drawRoundRect(
                color = tint.copy(alpha = 0.10f * t),
                topLeft = topLeft,
                size = paneSize,
                cornerRadius = r,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        drawContent()
    }
}

/** Shared instances: equal factories let Compose reuse nodes. */
val RowGlassPress = GlassPress(corner = 12.dp)
val EdgeRowGlassPress = GlassPress(corner = 14.dp, inset = 8.dp)
