package com.sonora.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.sonora.theme.rememberMotionEnabled

/**
 * Springy press feedback: the pressed thing sinks a little and bounces
 * back on release, like pressing into glass. Pass [interaction] to the
 * clickable so the press timing (including the scroll delay inside
 * lists) comes from the clickable itself.
 */
@Stable
class PressScale internal constructor(
    val interaction: MutableInteractionSource,
    private val scaleState: State<Float>,
) {
    val scale: Float get() = scaleState.value
}

@Composable
fun rememberPressScale(pressedScale: Float = 0.96f): PressScale {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = rememberMotionEnabled()
    val scale = animateFloatAsState(
        targetValue = if (pressed && motion) pressedScale else 1f,
        animationSpec = if (pressed) {
            spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "press-scale",
    )
    return remember(interaction) { PressScale(interaction, scale) }
}

/**
 * A heart that pops when it turns on: it jumps past full size and
 * settles with a bounce. Turning off, and the first composition (opening
 * a screen on something already liked), stay still.
 */
@Composable
fun Modifier.likePop(liked: Boolean): Modifier {
    val pop = remember { Animatable(1f) }
    val motion = rememberMotionEnabled()
    val seen = remember { mutableStateOf(liked) }
    LaunchedEffect(liked) {
        val was = seen.value
        seen.value = liked
        if (liked && !was && motion) {
            pop.snapTo(1.32f)
            pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
        }
    }
    return graphicsLayer {
        scaleX = pop.value
        scaleY = pop.value
    }
}

/** Put first in the chain so the whole thing, background included, sinks. */
fun Modifier.pressScale(press: PressScale): Modifier = graphicsLayer {
    scaleX = press.scale
    scaleY = press.scale
}

/**
 * Edges of a sliding selection pill, as fractions of the track width.
 * The edge in the direction of travel leads on a stiff spring and the
 * other trails on a soft one, so the pill stretches like a drop of
 * liquid on the way and gathers itself when it lands.
 */
@Stable
class LiquidSpan internal constructor(
    private val left: State<Float>,
    private val right: State<Float>,
) {
    val start: Float get() = left.value
    val end: Float get() = right.value
}

@Composable
fun rememberLiquidSpan(index: Int, count: Int): LiquidSpan {
    val motion = rememberMotionEnabled()
    val n = count.coerceAtLeast(1)
    val i = index.coerceIn(0, n - 1)
    var last by remember { androidx.compose.runtime.mutableIntStateOf(i) }
    val movingRight = i >= last
    androidx.compose.runtime.SideEffect { last = i }
    val lead = spring<Float>(dampingRatio = 0.78f, stiffness = 900f)
    val trail = spring<Float>(dampingRatio = 0.82f, stiffness = 260f)
    val snap = androidx.compose.animation.core.snap<Float>()
    val left = animateFloatAsState(
        i.toFloat() / n,
        if (!motion) snap else if (movingRight) trail else lead,
        label = "liquid-left",
    )
    val right = animateFloatAsState(
        (i + 1f) / n,
        if (!motion) snap else if (movingRight) lead else trail,
        label = "liquid-right",
    )
    return remember(left, right) { LiquidSpan(left, right) }
}
