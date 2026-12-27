package com.sonora.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.sonora.components.rememberTapTick
import com.sonora.theme.SonoraMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.sonora.i18n.tr
import com.sonora.R

/** What a released cover drag should do. */
enum class CoverSwipeOutcome { NEXT, PREV, RESTART, SETTLE }

/**
 * Pure policy for the Now Playing cover swipe. Left throws to the next
 * track, right to the previous one (or restarts the song when [prev]
 * would only restart). Short slow drags settle back.
 */
object CoverSwipe {
    /** Drag distance, as a fraction of the cover width, that always commits. */
    const val DISTANCE_FRACTION = 0.28f

    /** A flick faster than this commits after only [FLING_MIN_FRACTION] of travel. */
    const val FLING_PX_PER_S = 900f
    const val FLING_MIN_FRACTION = 0.06f

    fun decide(
        dx: Float,
        velocityX: Float,
        width: Float,
        canNext: Boolean,
        prevChangesTrack: Boolean,
    ): CoverSwipeOutcome {
        if (width <= 0f) return CoverSwipeOutcome.SETTLE
        val far = abs(dx) >= width * DISTANCE_FRACTION
        val flung = abs(velocityX) >= FLING_PX_PER_S &&
            abs(dx) >= width * FLING_MIN_FRACTION &&
            (velocityX > 0f) == (dx > 0f)
        if (!far && !flung) return CoverSwipeOutcome.SETTLE
        return if (dx < 0f) {
            if (canNext) CoverSwipeOutcome.NEXT else CoverSwipeOutcome.SETTLE
        } else {
            if (prevChangesTrack) CoverSwipeOutcome.PREV else CoverSwipeOutcome.RESTART
        }
    }
}

/**
 * Drag the cover sideways to skip. The cover follows the finger with a
 * light tilt and fade, flies off when the policy commits, and the new
 * cover glides in from the opposite side once the track actually
 * changes. If the track never changes (engine hiccup) it springs back.
 */
@Composable
fun rememberCoverSwipe(
    trackIndex: Int,
    canNext: () -> Boolean,
    prevChangesTrack: () -> Boolean,
    onNext: () -> Unit,
    onPrev: () -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val tick = rememberTapTick()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableFloatStateOf(1f) }
    // +1: the next cover enters from the right; -1: from the left; 0: none pending.
    var enterFrom by remember { mutableFloatStateOf(0f) }
    var shownIndex by remember { mutableIntStateOf(trackIndex) }
    val currentIndex by rememberUpdatedState(trackIndex)
    val canNextNow by rememberUpdatedState(canNext)
    val prevChangesNow by rememberUpdatedState(prevChangesTrack)
    val onNextNow by rememberUpdatedState(onNext)
    val onPrevNow by rememberUpdatedState(onPrev)

    LaunchedEffect(trackIndex) {
        if (trackIndex != shownIndex) {
            shownIndex = trackIndex
            if (enterFrom != 0f) {
                val from = enterFrom
                enterFrom = 0f
                offset.snapTo(from * width * 0.5f)
                offset.animateTo(0f, SonoraMotion.settle())
            }
        }
    }

    return Modifier
        .semantics {
            customActions = listOf(
                CustomAccessibilityAction(tr(R.string.next_track)) {
                    if (canNextNow()) { onNextNow(); true } else false
                },
                CustomAccessibilityAction(tr(R.string.previous_track)) { onPrevNow(); true },
            )
        }
        .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
        .graphicsLayer {
            translationX = offset.value
            val p = (offset.value / width).coerceIn(-1f, 1f)
            rotationZ = p * 6f
            alpha = 1f - abs(p) * 0.55f
        }
        .pointerInput(Unit) {
            val tracker = VelocityTracker()
            detectHorizontalDragGestures(
                onDragStart = {
                    tracker.resetTracking()
                    scope.launch { offset.stop() }
                },
                onDragEnd = {
                    val velocity = tracker.calculateVelocity().x
                    val dx = offset.value
                    scope.launch {
                        when (CoverSwipe.decide(dx, velocity, width, canNextNow(), prevChangesNow())) {
                            CoverSwipeOutcome.NEXT -> {
                                tick()
                                val before = currentIndex
                                enterFrom = 1f
                                offset.animateTo(-width, tween(160))
                                onNextNow()
                                settleIfStuck(
                                    offset,
                                    isStuck = { currentIndex == before },
                                    onStuck = { enterFrom = 0f },
                                )
                            }
                            CoverSwipeOutcome.PREV -> {
                                tick()
                                val before = currentIndex
                                enterFrom = -1f
                                offset.animateTo(width, tween(160))
                                onPrevNow()
                                settleIfStuck(
                                    offset,
                                    isStuck = { currentIndex == before },
                                    onStuck = { enterFrom = 0f },
                                )
                            }
                            CoverSwipeOutcome.RESTART -> {
                                tick()
                                onPrevNow()
                                offset.animateTo(0f, SonoraMotion.settle())
                            }
                            CoverSwipeOutcome.SETTLE -> offset.animateTo(0f, SonoraMotion.settle())
                        }
                    }
                },
                onDragCancel = { scope.launch { offset.animateTo(0f, SonoraMotion.settle()) } },
            ) { change, dragAmount ->
                // Add the cover's own translation so velocity reflects the
                // finger, not its position relative to the moving cover.
                tracker.addPosition(change.uptimeMillis, Offset(change.position.x + offset.value, change.position.y))
                change.consume()
                val target = offset.value + dragAmount
                val blocked = target < 0f && !canNextNow()
                scope.launch { offset.snapTo(if (blocked) offset.value + dragAmount * 0.3f else target) }
            }
        }
}

/**
 * Springs the cover home if the track did not change within a beat
 * (for example a single-track repeat-all queue, or a slow engine).
 */
private suspend fun settleIfStuck(
    offset: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    isStuck: () -> Boolean,
    onStuck: () -> Unit,
) {
    delay(450)
    if (isStuck()) {
        onStuck()
        offset.animateTo(0f, SonoraMotion.settle())
    }
}
