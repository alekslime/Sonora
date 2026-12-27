package com.sonora.nowplaying

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sonora.components.rememberTapTick
import com.sonora.data.Track
import com.sonora.data.toMinSec
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/**
 * Queue sheet: the playing list in order, the current track marked and
 * scrolled into view. Tap a row to jump to it, drag the handle (or
 * long-press a row) to reorder, swipe left to remove.
 *
 * Every edit goes through [NowPlayingState], which mirrors it into the
 * engine without touching the playing track, so the list is always the
 * real order. While a drag is in flight only a local order moves; the
 * queue changes once, on drop. Rows are keyed by the state's stable
 * entry ids, so duplicates and reorders never confuse taps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    state: NowPlayingState,
    onPlayTrack: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Canonical artist per index; virtual queues resolve the library. */
    artistFor: (Int) -> String = { state.album.tracks[it].artist ?: state.album.artist },
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val album = state.album
    val currentIndex = state.trackIndex
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0))

    // Drag state. [order] is the on-screen order; it equals the queue
    // except mid-drag. [dragOffset] is read only in a graphics layer.
    var order by remember { mutableStateOf(state.entryIds) }
    var dragId by remember { mutableStateOf<Int?>(null) }
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.entryIds) { if (dragId == null) order = state.entryIds }
    val indexOfId = remember(state.entryIds) {
        HashMap<Int, Int>(state.entryIds.size * 2).apply {
            state.entryIds.forEachIndexed { i, id -> put(id, i) }
        }
    }
    LaunchedEffect(currentIndex) {
        if (dragId == null) listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
    }

    fun startDrag(id: Int) {
        dragId = id
        dragFrom = order.indexOf(id)
        dragOffset = 0f
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** Moves the dragged row past whichever row its centre now sits on. */
    fun dragBy(dy: Float) {
        val id = dragId ?: return
        dragOffset += dy
        val visible = listState.layoutInfo.visibleItemsInfo
        val item = visible.firstOrNull { it.key == id } ?: return
        val centre = item.offset + dragOffset + item.size / 2f
        val target = visible.firstOrNull {
            it.key != id && centre >= it.offset && centre < it.offset + it.size
        } ?: return
        val from = order.indexOf(id)
        val to = order.indexOf(target.key as? Int ?: return)
        if (from < 0 || to < 0) return
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        // The row jumps to the target's slot in layout; shift the visual
        // offset the other way so it stays under the finger.
        dragOffset += item.offset - target.offset
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun endDrag() {
        val id = dragId ?: return
        val to = order.indexOf(id)
        dragId = null
        dragOffset = 0f
        if (dragFrom >= 0 && to >= 0 && to != dragFrom) {
            state.moveTrack(dragFrom, to)
        } else {
            order = state.entryIds
        }
    }

    // Near the top or bottom edge the list scrolls under a held row,
    // faster the closer it gets; the row rides along with the finger.
    LaunchedEffect(dragId) {
        if (dragId == null) return@LaunchedEffect
        val edge = with(density) { 64.dp.toPx() }
        val maxSpeed = with(density) { 14.dp.toPx() }
        while (dragId != null) {
            withFrameNanos { }
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.key == dragId } ?: continue
            val top = item.offset + dragOffset
            val bottom = top + item.size
            val speed = when {
                top < info.viewportStartOffset + edge ->
                    -maxSpeed * (1f - ((top - info.viewportStartOffset) / edge).coerceIn(0f, 1f))
                bottom > info.viewportEndOffset - edge ->
                    maxSpeed * (1f - ((info.viewportEndOffset - bottom) / edge).coerceIn(0f, 1f))
                else -> 0f
            }
            if (speed != 0f) {
                val moved = listState.scrollBy(speed)
                dragOffset += moved
                dragBy(0f)
            }
        }
    }

    Column(modifier.fillMaxWidth()) {
        Text(
            tr(R.string.queue),
            style = type.headline,
            color = colors.ivory,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            buildString {
                append(album.title)
                append(" · ")
                append(trCount(R.plurals.songs, album.tracks.size))
                if (state.upNext > 0) append(" · " + tr(R.string.n_queued, state.upNext))
                if (state.shuffle) append(" · " + tr(if (state.shuffleAlbums) R.string.shuffling_albums else R.string.shuffling))
            },
            style = type.caption,
            color = colors.ivoryDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp),
        ) {
            items(order, key = { it }) { id ->
                val index = indexOfId[id] ?: return@items
                val track = album.tracks.getOrNull(index) ?: return@items
                val dragging = id == dragId
                val current = index == currentIndex
                val queued = index in (currentIndex + 1)..(currentIndex + state.upNext)
                val lift by animateFloatAsState(
                    if (dragging) 1f else 0f,
                    spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                    label = "queue-lift",
                )
                Box(
                    Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .animateItem(
                            fadeInSpec = tween(180),
                            placementSpec = if (dragging) {
                                null
                            } else {
                                spring(
                                    dampingRatio = 0.85f,
                                    stiffness = 500f,
                                    visibilityThreshold = IntOffset.VisibilityThreshold,
                                )
                            },
                            fadeOutSpec = tween(160),
                        )
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset else 0f
                            val s = 1f + 0.03f * lift
                            scaleX = s
                            scaleY = s
                            shadowElevation = 18.dp.toPx() * lift
                            shape = RoundedCornerShape(14.dp)
                            clip = lift > 0f
                        },
                ) {
                    QueueSwipe(enabled = !current && dragId == null, onRemove = { state.removeTrack(index) }) {
                        QueueRow(
                            track = track,
                            artist = remember(id, album) { artistFor(index) },
                            position = order.indexOf(id) + 1,
                            current = current,
                            queued = queued,
                            lifted = lift,
                            onClick = { tick(); onPlayTrack(index) },
                            onDragStart = { startDrag(id) },
                            onDrag = ::dragBy,
                            onDragEnd = ::endDrag,
                            actions = buildList {
                                if (index > 0) {
                                    add(CustomAccessibilityAction(tr(R.string.move_up)) { state.moveTrack(index, index - 1); true })
                                }
                                if (index < album.tracks.lastIndex) {
                                    add(CustomAccessibilityAction(tr(R.string.move_down)) { state.moveTrack(index, index + 1); true })
                                }
                                if (!current) {
                                    add(CustomAccessibilityAction(tr(R.string.remove_from_queue)) { state.removeTrack(index); true })
                                }
                            },
                        )
                    }
                }
            }
        }
        Text(
            tr(R.string.queue_hint),
            style = type.caption,
            color = colors.ivoryFaint,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 10.dp),
        )
        Spacer(Modifier.height(20.dp))
    }
}

/** Swipe left to remove; the playing row (and rows mid-drag) can't. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSwipe(enabled: Boolean, onRemove: () -> Unit, content: @Composable () -> Unit) {
    val colors = LocalSonoraColors.current
    // The swipe state keeps its first callback; route through the latest
    // so a row that moved removes itself, not whatever sat there before.
    val remove by rememberUpdatedState(onRemove)
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it == SwipeToDismissBoxValue.EndToStart) {
                remove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = swipe,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = enabled,
        backgroundContent = {
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.energy.copy(alpha = 0.22f))
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = colors.ivory)
                }
            }
        },
    ) {
        content()
    }
}

@Composable
private fun QueueRow(
    track: Track,
    artist: String,
    position: Int,
    current: Boolean,
    queued: Boolean,
    lifted: Float,
    onClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    actions: List<CustomAccessibilityAction>,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.charcoal.copy(alpha = 0.9f * lifted))
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { start() },
                    onDrag = { change, amount ->
                        change.consume()
                        move(amount.y)
                    },
                    onDragEnd = { end() },
                    onDragCancel = { end() },
                )
            }
            .clickable(role = Role.Button, onClickLabel = tr(R.string.play_x, track.title), onClick = onClick)
            .semantics {
                if (current) stateDescription = tr(R.string.now_playing) else if (queued) stateDescription = tr(R.string.queued)
                customActions = actions
            }
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(36.dp)) {
            if (current) {
                com.sonora.components.SpinningRecord(22.dp, spinning = LocalNowPlaying.current?.isPlaying == true)
            } else {
                Text(
                    position.toString(),
                    style = type.figures,
                    color = if (queued) colors.accent else colors.ivoryFaint,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (current) colors.accent else colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (queued) tr(R.string.queued) + " · " + artist else artist,
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            track.durationMs.toMinSec(),
            style = type.caption.copy(fontFeatureSettings = "tnum"),
            color = colors.ivoryFaint,
        )
        // The handle drags straight away, no long-press needed.
        Box(
            Modifier
                .size(48.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start() },
                        onDrag = { change, amount ->
                            change.consume()
                            move(amount.y)
                        },
                        onDragEnd = { end() },
                        onDragCancel = { end() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.DragHandle,
                contentDescription = null,
                tint = colors.ivoryFaint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
