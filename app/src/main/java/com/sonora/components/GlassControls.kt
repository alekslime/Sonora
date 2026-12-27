package com.sonora.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import com.sonora.i18n.tr
import com.sonora.R

/**
 * Liquid glass slider: a frosted groove, an accent fill and a white
 * bead that swells while held. [centered] fills from zero (gains
 * around 0 dB) instead of from the start. Screen readers get the value
 * range and can set it directly.
 */
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
    description: String,
    modifier: Modifier = Modifier,
    valueText: String? = null,
    centered: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = LocalSonoraColors.current
    val change by rememberUpdatedState(onValueChange)
    var held by remember { mutableStateOf(false) }
    val swell by animateFloatAsState(
        if (held) 1.25f else 1f,
        spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "slider-bead",
    )
    val groove = colors.content.copy(alpha = if (colors.isLight) 0.10f else 0.14f)
    val fill = if (enabled) colors.accent else colors.content.copy(alpha = 0.3f)
    val span = range.endInclusive - range.start
    /** The bead travels between its own radius from each end. */
    fun valueAt(x: Float, width: Float, bead: Float): Float =
        range.start + ((x - bead) / (width - 2 * bead)).coerceIn(0f, 1f) * span
    Box(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .semantics {
                contentDescription = description
                if (valueText != null) stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(value, range)
                if (enabled) {
                    setProgress { target ->
                        change(target.coerceIn(range.start, range.endInclusive))
                        true
                    }
                }
            }
            .pointerInput(enabled, range) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        held = true
                        tryAwaitRelease()
                        held = false
                    },
                    onTap = { change(valueAt(it.x, size.width.toFloat(), 11.dp.toPx())) },
                )
            }
            .pointerInput(enabled, range) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { held = true },
                    onDragEnd = { held = false },
                    onDragCancel = { held = false },
                ) { input, _ ->
                    input.consume()
                    change(valueAt(input.position.x, size.width.toFloat(), 11.dp.toPx()))
                }
            }
            .drawBehind {
                val f = ((value - range.start) / span).coerceIn(0f, 1f)
                val trackH = 6.dp.toPx()
                val bead = 11.dp.toPx()
                val y = size.height / 2f
                val r = CornerRadius(trackH / 2f)
                drawRoundRect(groove, Offset(0f, y - trackH / 2f), Size(size.width, trackH), r)
                val x = bead + f * (size.width - 2 * bead)
                // Centred fills grow from zero, wherever it sits in the range.
                val zero = ((0f - range.start) / span).coerceIn(0f, 1f)
                val from = if (centered) bead + zero * (size.width - 2 * bead) else 0f
                val left = minOf(from, x)
                drawRoundRect(
                    fill,
                    Offset(left, y - trackH / 2f),
                    Size(kotlin.math.abs(x - from).coerceAtLeast(trackH), trackH),
                    r,
                )
                drawBead(Offset(x, y), bead * swell, enabled)
            },
    )
}

/** White glass bead with a soft shadow and a faint top highlight. */
private fun DrawScope.drawBead(at: Offset, radius: Float, enabled: Boolean) {
    drawCircle(Color.Black.copy(alpha = 0.22f), radius + 1.5.dp.toPx(), at + Offset(0f, 1.5.dp.toPx()))
    drawCircle(if (enabled) Color.White else Color.White.copy(alpha = 0.6f), radius, at)
    drawCircle(
        Brush.verticalGradient(
            0f to Color.White,
            1f to Color(0xFFE6DFD3),
            startY = at.y - radius,
            endY = at.y + radius,
        ),
        radius * 0.86f,
        at,
    )
}

/**
 * Ten-band glass equalizer. Frosted grooves, a glowing curve through
 * the band values, white beads; drag or tap anywhere in a band's column.
 * Each band is its own accessible slider.
 */
@Composable
fun GlassEqualizer(
    bands: List<Float>,
    labels: List<String>,
    minDb: Float,
    maxDb: Float,
    enabled: Boolean,
    onBandChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val span = maxDb - minDb
    val accent = if (enabled) colors.accent else colors.content.copy(alpha = 0.3f)
    val glow = lerp(accent, Color.White, 0.2f)
    val groove = colors.content.copy(alpha = if (colors.isLight) 0.09f else 0.12f)
    val midline = colors.content.copy(alpha = 0.10f)
    val change by rememberUpdatedState(onBandChange)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            bands.forEach { db ->
                Text(
                    "%+.0f".format(db),
                    style = type.caption.copy(fontFeatureSettings = "tnum"),
                    color = if (enabled) colors.ivory else colors.ivoryFaint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .drawBehind {
                    val n = bands.size
                    val col = size.width / n
                    val bead = 9.dp.toPx()
                    val top = bead
                    val usable = size.height - 2 * bead
                    fun yOf(db: Float) = top + (maxDb - db) / span * usable
                    // 0 dB line.
                    drawLine(midline, Offset(0f, yOf(0f)), Offset(size.width, yOf(0f)), 1.dp.toPx())
                    for (i in 0 until n) {
                        val x = col * (i + 0.5f)
                        drawLine(groove, Offset(x, top), Offset(x, top + usable), 5.dp.toPx(), StrokeCap.Round)
                    }
                    // Smooth curve through the values, with a soft glow under it.
                    val points = bands.mapIndexed { i, db -> Offset(col * (i + 0.5f), yOf(db)) }
                    val path = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            val a = points[i - 1]
                            val b = points[i]
                            val mx = (a.x + b.x) / 2f
                            cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                        }
                    }
                    val fillPath = Path().apply {
                        addPath(path)
                        lineTo(points.last().x, yOf(0f))
                        lineTo(points.first().x, yOf(0f))
                        close()
                    }
                    drawPath(fillPath, Brush.verticalGradient(listOf(glow.copy(alpha = 0.22f), glow.copy(alpha = 0.02f))))
                    drawPath(path, glow.copy(alpha = 0.35f), style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(path, accent, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    points.forEach { drawBead(it, bead, enabled) }
                },
        ) {
            // One invisible, accessible slider per band on top of the drawing.
            Row(Modifier.matchParentSize()) {
                bands.forEachIndexed { index, db ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(170.dp)
                            .semantics {
                                contentDescription = tr(R.string.hertz_x, labels[index])
                                stateDescription = tr(R.string.decibels_format).format(db)
                                progressBarRangeInfo = ProgressBarRangeInfo(db, minDb..maxDb)
                                if (enabled) {
                                    setProgress { change(index, it.coerceIn(minDb, maxDb)); true }
                                }
                            }
                            .pointerInput(enabled) {
                                if (!enabled) return@pointerInput
                                detectTapGestures { change(index, dbAt(it.y, size.height.toFloat(), minDb, maxDb, 9.dp.toPx())) }
                            }
                            .pointerInput(enabled) {
                                if (!enabled) return@pointerInput
                                detectVerticalDragGestures { input, _ ->
                                    input.consume()
                                    change(index, dbAt(input.position.y, size.height.toFloat(), minDb, maxDb, 9.dp.toPx()))
                                }
                            },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { label ->
                Text(
                    label,
                    style = type.caption,
                    color = colors.ivoryFaint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun dbAt(y: Float, height: Float, minDb: Float, maxDb: Float, inset: Float): Float {
    val f = ((y - inset) / (height - 2 * inset)).coerceIn(0f, 1f)
    return maxDb - f * (maxDb - minDb)
}

/**
 * A row of glass pills, the chosen one lifted in solid content colour
 * (presets, modes). Wraps onto more lines when it needs to.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun <T> GlassPills(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            val press = rememberPressScale(0.94f)
            Box(
                Modifier
                    .pressScale(press)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .then(
                        if (active) {
                            Modifier.background(colors.content)
                        } else {
                            Modifier.background(colors.content.copy(alpha = if (colors.isLight) 0.07f else 0.10f))
                        },
                    )
                    .clickable(
                        interactionSource = press.interaction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        role = androidx.compose.ui.semantics.Role.RadioButton,
                    ) { tick(); onSelect(option) }
                    .semantics { this.selected = active }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = type.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    color = if (active) colors.contentInverse else colors.ivory,
                    maxLines = 1,
                )
            }
        }
    }
}
