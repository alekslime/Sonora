package com.sonora.driving

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumArtwork
import com.sonora.nowplaying.NowPlayingState
import com.sonora.theme.LocalSonoraTypography
import com.sonora.i18n.tr
import com.sonora.R

// Always dark, whatever the app theme: it is read at a glance, often at night.
private val Night = Color(0xFF0E0D0C)
private val Raised = Color(0xFF1C1A18)
private val Ink = Color(0xFFF2ECE2)
private val InkDim = Color(0xFFADA598)
private val Orange = Color(0xFFE4572E)

/**
 * Driving mode: the song in big type, three huge buttons, and a swipe
 * anywhere to skip. The screen stays on while it is open.
 */
@Composable
fun DrivingScreen(
    state: NowPlayingState,
    artAlbum: Album,
    artist: String,
    onClose: () -> Unit,
) {
    val type = LocalSonoraTypography.current
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(onBack = onClose)
    val art = rememberAlbumArtwork(artAlbum, ArtSize.CARD)

    fun next() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        state.next()
    }
    fun prev() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        state.prev()
    }

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Night)
            // Swallow taps so nothing underneath reacts. A gesture, not
            // clickable(), so TalkBack doesn't find an unnamed button here.
            .pointerInput(Unit) { detectTapGestures { } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragX = 0f; dragY = 0f },
                    onDragEnd = {
                        when (DriveSwipe.decide(dragX, dragY, size.width.toFloat())) {
                            DriveSwipe.Result.NEXT -> next()
                            DriveSwipe.Result.PREVIOUS -> prev()
                            DriveSwipe.Result.NONE -> Unit
                        }
                    },
                ) { change, amount ->
                    change.consume()
                    dragX += amount.x
                    dragY += amount.y
                }
            }
            .safeDrawingPadding()
            .padding(20.dp),
    ) {
        val landscape = maxWidth > maxHeight
        val coverWidth = maxWidth * 0.34f
        val title = state.track.title
        @Composable
        fun Cover(modifier: Modifier) {
            Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Raised)) {
                art?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            }
        }
        @Composable
        fun Words(modifier: Modifier) {
            Column(modifier) {
                Text(
                    title,
                    style = type.display.copy(fontSize = 40.sp, lineHeight = 44.sp),
                    color = Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    artist,
                    style = type.headline.copy(fontSize = 26.sp),
                    color = InkDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        @Composable
        fun Progress() {
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Raised)) {
                Box(Modifier.fillMaxWidth(state.fraction.coerceIn(0f, 1f)).fillMaxHeight().background(Orange))
            }
        }
        @Composable
        fun Controls(big: Dp) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DriveButton(Icons.Filled.SkipPrevious, tr(R.string.previous), big * 0.72f, Raised, Ink, ::prev)
                DriveButton(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (state.isPlaying) tr(R.string.pause) else tr(R.string.play),
                    big, Orange, Night,
                ) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    state.toggle()
                }
                DriveButton(Icons.Filled.SkipNext, tr(R.string.next), big * 0.72f, Raised, Ink, ::next)
            }
        }

        if (landscape) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Cover(Modifier.fillMaxHeight(0.82f))
                Spacer(Modifier.width(28.dp))
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Header(onClose)
                    Words(Modifier.fillMaxWidth())
                    Progress()
                    Controls(118.dp)
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Header(onClose)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(Modifier.width(coverWidth))
                    Spacer(Modifier.width(18.dp))
                    Words(Modifier.weight(1f))
                }
                Text(
                    tr(R.string.swipe_to_skip),
                    style = type.labelCaps.copy(fontSize = 12.sp),
                    color = InkDim,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Column {
                    Progress()
                    Spacer(Modifier.height(36.dp))
                    Controls(148.dp)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun Header(onClose: () -> Unit) {
    val type = LocalSonoraTypography.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(R.string.driving), style = type.labelCaps.copy(fontSize = 14.sp), color = Orange, modifier = Modifier.weight(1f))
        DriveButton(Icons.Filled.Close, tr(R.string.close_driving), 64.dp, Raised, Ink, onClose)
    }
}

@Composable
private fun DriveButton(icon: ImageVector, label: String, size: Dp, fill: Color, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}
