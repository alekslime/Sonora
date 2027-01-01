package com.sonora.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.R
import com.sonora.components.likePop
import com.sonora.components.rememberTapTick
import com.sonora.data.toMinSec
import com.sonora.i18n.tr
import com.sonora.playback.TrackFormat
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.calmMarquee
import com.sonora.theme.content
import com.sonora.theme.frost
import com.sonora.theme.rememberMotionEnabled
import com.sonora.theme.rememberSonoraScale
import com.sonora.theme.scaled

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlayerControls(
    state: NowPlayingState,
    format: TrackFormat?,
    liked: Boolean,
    demo: Boolean,
    artistFor: (Int) -> String,
    onToggleLike: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenLiquid: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = LocalSonoraTypography.current
    val colors = LocalSonoraColors.current
    val artistLine = remember(state.album.id, state.trackIndex) { artistFor(state.trackIndex) }
    val scale = rememberSonoraScale()
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    state.track.title,
                    style = type.playerTitle.scaled(scale),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.calmMarquee(),
                )
                Text(
                    artistLine,
                    style = type.playerArtist.scaled(scale),
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            SmallGlassButton(
                description = if (liked) tr(R.string.unlike_song) else tr(R.string.like_song),
                onClick = onToggleLike,
            ) {
                Icon(
                    if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                    tint = if (liked) colors.energy else Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .likePop(liked),
                )
            }
            Spacer(Modifier.width(2.dp))
            SmallGlassButton(description = tr(R.string.more_options), onClick = onOpenOptions) {
                Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        ObsidianSeekBar(
            state = state,
            onSeek = { state.seekTo((it * state.durationMs).toLong()) },
            modifier = Modifier.fillMaxWidth(),
        )
        TimeRow(state = state, badge = formatBadge(format))
        Spacer(Modifier.height(10.dp))
        TransportRow(state)
        Spacer(Modifier.height(10.dp))
        VolumeRow()
        Spacer(Modifier.height(12.dp))
        PlayerBottomRow(onOpenLyrics = onOpenLyrics, onOpenLiquid = onOpenLiquid, onOpenQueue = onOpenQueue)
        if (demo) {
            Spacer(Modifier.height(8.dp))
            Text(
                tr(R.string.demo_playback_note),
                style = type.caption.copy(fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.45f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Small round glass button beside the title (like, more). */
@Composable
private fun SmallGlassButton(description: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    val tick = rememberTapTick()
    // 48dp touch target around a 40dp glass disc.
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description) { tick(); onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) { icon() }
    }
}

private fun formatBadge(format: TrackFormat?): String? {
    if (format == null || format.codec.isBlank()) return null
    return when (format.codec.uppercase()) {
        "FLAC", "ALAC", "WAV" -> tr(R.string.lossless)
        else -> format.codec.uppercase()
    }
}

@Composable
private fun TimeRow(state: NowPlayingState, badge: String?, modifier: Modifier = Modifier) {
    val type = LocalSonoraTypography.current
    val colors = LocalSonoraColors.current
    val scale = rememberSonoraScale()
    // Whole seconds only: the clock ticks at 10 Hz but the labels change
    // once a second, so this row recomposes once a second.
    val elapsedMs by remember(state) { derivedStateOf { state.positionMs / 1000 * 1000 } }
    val durationMs = state.durationMs
    val timeStyle = type.caption.copy(fontSize = (12.0f * scale).sp, fontFeatureSettings = "tnum")
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(elapsedMs.toMinSec(), style = timeStyle, color = colors.content.copy(alpha = 0.6f))
        Spacer(Modifier.weight(1f))
        if (badge != null) {
            Icon(
                Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = colors.content.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                badge,
                style = type.caption.copy(fontSize = (12.0f * scale).sp, fontWeight = FontWeight.Medium),
                color = colors.content.copy(alpha = 0.6f),
            )
            Spacer(Modifier.weight(1f))
        }
        Text(
            "-${(durationMs - elapsedMs).coerceAtLeast(0L).toMinSec()}",
            style = timeStyle,
            color = colors.content.copy(alpha = 0.6f),
        )
    }
}

/**
 * Seek bar drawn in the draw phase: the 10 Hz clock invalidates one
 * draw call instead of recomposing and re-laying-out the bar. Dragging
 * previews the target and seeks once on release, so the engine is not
 * flooded with seeks (which stuttered audio).
 */
@Composable
private fun ObsidianSeekBar(
    state: NowPlayingState,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tick = rememberTapTick()
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val density = LocalDensity.current
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val seconds by remember(state) { derivedStateOf { state.positionMs / 1000 } }
    val grow by animateFloatAsState(if (scrubbing) 1f else 0f, label = "seek-grow")
    val trackColor = Color.White.copy(alpha = 0.25f)
    val fillColor = Color.White.copy(alpha = 0.9f)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // The time bubble floats above the bar while scrubbing instead
        // of reserving a permanent strip of empty space.
        if (scrubbing) {
            val bubbleW = with(density) { 72.dp.toPx() }
            val x = (scrubFraction * constraints.maxWidth - bubbleW / 2)
                .coerceIn(0f, (constraints.maxWidth - bubbleW).coerceAtLeast(0f))
            val lift = with(density) { 30.dp.roundToPx() }
            Box(
                Modifier
                    .offset { IntOffset(x.toInt(), -lift) }
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.frost)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        (scrubFraction * state.durationMs).toLong().toMinSec(),
                        style = type.mono,
                        color = colors.content,
                    )
                }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        tick(); onSeek((offset.x / size.width).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            scrubbing = true
                            scrubFraction = (start.x / size.width).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            onSeek(scrubFraction)
                            scrubbing = false
                        },
                        onDragCancel = { scrubbing = false },
                    ) { change, _ ->
                        scrubFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        change.consume()
                    }
                }
                .semantics {
                    val position = seconds * 1000
                    val fraction = if (state.durationMs > 0) position.toFloat() / state.durationMs else 0f
                    contentDescription = tr(R.string.seek)
                    stateDescription = tr(R.string.position_of, position.toMinSec(), state.durationMs.toMinSec())
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
                    setProgress { target ->
                        onSeek(target.coerceIn(0f, 1f))
                        true
                    }
                }
                .drawBehind {
                    val f = if (scrubbing) scrubFraction else state.fraction
                    val h = (5.dp + 4.dp * grow).toPx()
                    val cy = size.height / 2f
                    val radius = CornerRadius(h / 2f)
                    drawRoundRect(trackColor, Offset(0f, cy - h / 2f), Size(size.width, h), radius)
                    val w = size.width * f.coerceIn(0f, 1f)
                    if (w > 0f) {
                        drawRoundRect(fillColor, Offset(0f, cy - h / 2f), Size(w, h), radius)
                    }
                },
        )
    }
}

/**
 * Shuffle, previous, play/pause, next and repeat as bare white glyphs.
 * Shuffle and repeat sit at the ends, dimmed when off and marked with a
 * dot when on, so the commonest modes are one tap away.
 */
@Composable
private fun TransportRow(state: NowPlayingState, modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    Row(
        modifier
            .fillMaxWidth()
            .onKeyEvent { event ->
                // Keyboard users get the same transport as touch: space
                // toggles play, arrows move between tracks.
                when (event.nativeKeyEvent.keyCode) {
                    android.view.KeyEvent.KEYCODE_SPACE -> state.toggle()
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT -> state.prev()
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> state.next()
                    else -> return@onKeyEvent false
                }
                true
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeButton(
            icon = Icons.Filled.Shuffle,
            description = tr(R.string.shuffle),
            stateLabel = when {
                !state.shuffle -> tr(R.string.off)
                state.shuffleAlbums -> tr(R.string.albums)
                else -> tr(R.string.on)
            },
            active = state.shuffle,
            onClick = { state.setShuffleMode(on = !state.shuffle, byAlbum = false) },
        )
        GlyphButton(description = tr(R.string.previous_track), size = 64.dp, onClick = { state.prev() }) {
            Icon(Icons.Filled.FastRewind, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        GlyphButton(
            description = if (state.isPlaying) tr(R.string.pause) else tr(R.string.play),
            size = 80.dp,
            onClick = { state.toggle() },
        ) {
            // The record label's orange: the one coloured control.
            Box(
                Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(com.sonora.components.RecordColors.Label),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = state.isPlaying,
                    animationSpec = tween(if (motion) 160 else 0),
                    label = "play-icon",
                ) { playing ->
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = com.sonora.components.RecordColors.Ink,
                        modifier = Modifier.size(42.dp),
                    )
                }
            }
        }
        GlyphButton(description = tr(R.string.next_track), size = 64.dp, onClick = { state.next() }) {
            Icon(Icons.Filled.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
        }
        ModeButton(
            icon = if (state.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
            description = tr(R.string.repeat),
            stateLabel = when (state.repeatMode) {
                RepeatMode.OFF -> tr(R.string.off)
                RepeatMode.ALL -> tr(R.string.repeat_all)
                RepeatMode.ONE -> tr(R.string.repeat_one)
            },
            active = state.repeatMode != RepeatMode.OFF,
            onClick = { state.cycleRepeat() },
        )
    }
}

/** Shuffle or repeat toggle at the ends of the transport. */
@Composable
private fun ModeButton(
    icon: ImageVector,
    description: String,
    stateLabel: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val tint by animateColorAsState(
        if (active) Color.White else Color.White.copy(alpha = 0.5f),
        label = "mode-tint",
    )
    val dot by animateFloatAsState(if (active) 1f else 0f, label = "mode-dot")
    GlyphButton(
        description = description,
        size = 48.dp,
        onClick = onClick,
        stateLabel = stateLabel,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Box(
                Modifier
                    .offset(y = 16.dp)
                    .size(4.dp)
                    .graphicsLayer { alpha = dot }
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

/** Bare glyph that dips and shows a soft disc while pressed. */
@Composable
private fun GlyphButton(
    description: String,
    size: Dp,
    onClick: () -> Unit,
    stateLabel: String? = null,
    content: @Composable () -> Unit,
) {
    val tick = rememberTapTick()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 1f else 0f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "glyph-press",
    )
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                scaleX = 1f - 0.12f * press
                scaleY = 1f - 0.12f * press
            }
            .drawBehind { drawCircle(Color.White.copy(alpha = 0.14f * press)) }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                tick()
                onClick()
            }
            .semantics {
                contentDescription = description
                if (stateLabel != null) stateDescription = stateLabel
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Media volume slider between speaker glyphs, drawn like the seek bar. */
@Composable
private fun VolumeRow(modifier: Modifier = Modifier) {
    val volume = rememberSystemVolume()
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val grow by animateFloatAsState(if (dragging) 1f else 0f, label = "volume-grow")
    val dim = Color.White.copy(alpha = 0.6f)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.VolumeMute, contentDescription = null, tint = dim, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .weight(1f)
                .height(32.dp)
                .pointerInput(volume) {
                    detectTapGestures { volume.set(it.x / size.width) }
                }
                .pointerInput(volume) {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragging = true
                            dragFraction = (it.x / size.width).coerceIn(0f, 1f)
                            volume.set(dragFraction)
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        volume.set(dragFraction)
                    }
                }
                .semantics {
                    contentDescription = tr(R.string.volume)
                    progressBarRangeInfo = ProgressBarRangeInfo(volume.fraction, 0f..1f)
                    setProgress { target ->
                        volume.set(target)
                        true
                    }
                }
                .drawBehind {
                    val f = if (dragging) dragFraction else volume.fraction
                    val h = (5.dp + 4.dp * grow).toPx()
                    val cy = size.height / 2f
                    val radius = CornerRadius(h / 2f)
                    drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(0f, cy - h / 2f), Size(size.width, h), radius)
                    drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(0f, cy - h / 2f), Size(size.width * f, h), radius)
                },
        )
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = dim, modifier = Modifier.size(20.dp))
    }
}

/** Lyrics, visualizer and queue along the foot of the player. */
@Composable
private fun PlayerBottomRow(onOpenLyrics: () -> Unit, onOpenLiquid: () -> Unit, onOpenQueue: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarIcon(Icons.Filled.FormatQuote, tr(R.string.open_lyrics), onOpenLyrics)
        BarIcon(Icons.Filled.AutoAwesome, tr(R.string.open_liquid), onOpenLiquid)
        BarIcon(Icons.AutoMirrored.Filled.List, tr(R.string.open_queue), onOpenQueue)
    }
}

@Composable
private fun BarIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    val tick = rememberTapTick()
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = description) { tick(); onClick() }
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(24.dp))
    }
}
