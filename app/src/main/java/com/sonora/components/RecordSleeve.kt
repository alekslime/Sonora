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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    RecordSleeve(size, modifier, peek, spinning, corner, label, shadow, coverModifier) {
        CoverArt(art = art, fallbackLetter = fallbackLetter, modifier = Modifier.fillMaxSize())
    }
}

/** [RecordSleeve] around any cover (a playlist mosaic, say). */
@Composable
fun RecordSleeve(
    size: Dp,
    modifier: Modifier = Modifier,
    peek: Float = 0.42f,
    spinning: Boolean = false,
    corner: Dp = size * 0.08f,
    label: Color = RecordColors.Label,
    shadow: Boolean = false,
    coverModifier: Modifier = Modifier,
    cover: @Composable BoxScope.() -> Unit,
) {
    val turn = rememberRecordTurn(spinning, 4000)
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
            rotate(turn(), c) { drawRecord(c, this.size.minDimension / 2f * 0.98f, label) }
        }
        val shape = RoundedCornerShape(corner)
        Box(
            coverModifier
                .size(size)
                .then(if (shadow) Modifier.shadow(18.dp, shape) else Modifier)
                .clip(shape),
            content = cover,
        )
    }
}

/**
 * The record's angle, read in draw: a full turn every [periodMs] while
 * [spinning] and motion is allowed, else still.
 */
@Composable
fun rememberRecordTurn(spinning: Boolean, periodMs: Int): () -> Float {
    val motion = rememberMotionEnabled()
    if (!(spinning && motion)) return { 0f }
    val angle = rememberInfiniteTransition(label = "record").animateFloat(
        0f,
        360f,
        infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
        label = "record-turn",
    )
    return { angle.value }
}

/** A lone record, turning while [spinning]. */
@Composable
fun SpinningRecord(size: Dp, spinning: Boolean, modifier: Modifier = Modifier) {
    val turn = rememberRecordTurn(spinning, 3000)
    Canvas(modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        rotate(turn(), c) { drawRecord(c, this.size.minDimension / 2f) }
    }
}

/**
 * Laid over the playing song's cover in a list: the cover dims and a
 * small record turns on it while the music plays.
 */
@Composable
fun BoxScope.PlayingCoverBadge(coverSize: Dp) {
    val playing = com.sonora.nowplaying.LocalNowPlaying.current?.isPlaying == true
    Box(
        Modifier
            .matchParentSize()
            .background(Color.Black.copy(alpha = 0.42f)),
        contentAlignment = Alignment.Center,
    ) {
        SpinningRecord(coverSize * 0.62f, spinning = playing)
    }
}
