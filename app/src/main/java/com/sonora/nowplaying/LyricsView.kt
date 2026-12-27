package com.sonora.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.components.ArtBackdrop
import com.sonora.components.EmptyState
import com.sonora.components.GlassCircleButton
import com.sonora.data.Album
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.rememberMotionEnabled
import kotlinx.coroutines.delay
import com.sonora.i18n.tr
import com.sonora.R

/**
 * Full-screen lyrics over the song's own colours. Synced lyrics follow
 * the music karaoke-style: the playing line is large and fills left to
 * right as it is sung, sung lines fall back, the next ones wait softly.
 * Tap a line to jump there; scrolling by hand pauses the follow for a
 * moment. Unsynced lyrics read as plain text. Always dark, like the
 * player it sits on.
 */
@Composable
fun LyricsView(
    /** Album the queue plays; [trackIndex] indexes it. */
    album: Album,
    trackIndex: Int,
    /** Album whose art and colours the page takes (the track's origin). */
    artAlbum: Album,
    artist: String,
    accent: Color?,
    positionMs: () -> Long,
    isPlaying: () -> Boolean,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = LocalSonoraTypography.current
    val context = LocalContext.current
    val track = album.tracks.getOrNull(trackIndex) ?: return
    BackHandler(onBack = onDismiss)
    // Null while looking. A new song starts over; a background save or a
    // setting change looks again without blanking what is shown.
    var result by remember(album.id, trackIndex) { mutableStateOf<LyricsResult?>(null) }
    LaunchedEffect(album.id, trackIndex, LyricsStore.folderUri, LyricsOnline.enabled, LyricsOnline.revision) {
        result = LyricsStore.load(context, album, trackIndex)
        // No connection: try again now and then while the page is open.
        while (result == LyricsResult.Offline) {
            delay(30_000L)
            result = LyricsStore.load(context, album, trackIndex)
        }
    }
    val lyrics = (result as? LyricsResult.Found)?.lyrics
    Box(
        modifier
            .fillMaxSize()
            // Swallow taps so nothing underneath reacts.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        ArtBackdrop(album = artAlbum, accent = accent, vivid = true)
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.65f)))),
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        track.title,
                        style = type.title,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        listOfNotNull(
                            artist,
                            lyrics?.let { if (it.synced) null else tr(R.string.lyrics_not_synced) },
                            lyrics?.takeIf { it.source == "online" }?.let { "LRCLIB" },
                        ).joinToString(" · "),
                        style = type.caption,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                GlassCircleButton(onClick = onDismiss, description = tr(R.string.close_lyrics), size = 44.dp, tint = accent) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Color.White)
                }
            }
            val current = lyrics
            when {
                current != null && current.synced -> SyncedLines(current, positionMs, isPlaying, onSeek, Modifier.weight(1f))
                current != null -> PlainLines(current, Modifier.weight(1f))
                else -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val (title, message) = when (result) {
                        null -> tr(R.string.lyrics_looking) to ""
                        LyricsResult.Instrumental -> tr(R.string.lyrics_instrumental) to tr(R.string.lyrics_instrumental_hint)
                        LyricsResult.Offline -> tr(R.string.lyrics_offline) to tr(R.string.lyrics_offline_hint)
                        LyricsResult.Off -> tr(R.string.lyrics_none) to tr(R.string.lyrics_off_hint)
                        else -> tr(R.string.lyrics_not_found) to tr(R.string.lyrics_not_found_hint)
                    }
                    EmptyState(icon = Icons.Filled.FormatQuote, title = title, message = message)
                }
            }
        }
    }
}

@Composable
private fun SyncedLines(
    lyrics: Lyrics,
    positionMs: () -> Long,
    isPlaying: () -> Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lines = lyrics.lines
    val position by rememberUpdatedState(positionMs)
    val playing by rememberUpdatedState(isPlaying)
    // The player clock ticks ~10 times a second; extrapolate between ticks
    // so the sweep through the line is smooth.
    val smooth = remember { mutableLongStateOf(positionMs()) }
    LaunchedEffect(Unit) {
        var lastSample = position()
        var sampledAt = withFrameMillis { it }
        while (true) {
            withFrameMillis { now ->
                val sample = position()
                if (sample != lastSample) {
                    lastSample = sample
                    sampledAt = now
                }
                smooth.longValue = if (playing()) lastSample + (now - sampledAt).coerceAtMost(400L) else sample
            }
        }
    }
    val currentIndex by remember(lines) {
        derivedStateOf {
            val now = smooth.longValue
            lines.indexOfLast { it.startMs <= now }
        }
    }
    val listState = rememberLazyListState()
    // A hand on the list pauses the follow until it has rested a moment.
    var followAfter by remember { mutableLongStateOf(0L) }
    // Set while the list moves on its own, so that isn't taken for a hand.
    val auto = remember { booleanArrayOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling && !auto[0]) followAfter = Long.MAX_VALUE
            if (!scrolling && followAfter == Long.MAX_VALUE) followAfter = android.os.SystemClock.uptimeMillis() + 3_000L
        }
    }
    LaunchedEffect(currentIndex, followAfter) {
        if (followAfter == Long.MAX_VALUE) return@LaunchedEffect
        val wait = followAfter - android.os.SystemClock.uptimeMillis()
        if (wait > 0) delay(wait)
        auto[0] = true
        try {
            listState.animateScrollToItem(currentIndex.coerceAtLeast(0))
        } finally {
            auto[0] = false
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val topPad = maxHeight * 0.32f
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .edgeFade(),
            contentPadding = PaddingValues(top = topPad, bottom = maxHeight * 0.6f, start = 28.dp, end = 28.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            itemsIndexed(lines, key = { i, l -> "$i-${l.startMs}" }) { index, line ->
                val end = lines.getOrNull(index + 1)?.startMs ?: (line.startMs + 6_000)
                LyricRow(
                    line = line,
                    endMs = end,
                    state = when {
                        index == currentIndex -> LineState.Now
                        index < currentIndex -> LineState.Sung
                        else -> LineState.Next
                    },
                    position = { smooth.longValue },
                    onClick = { onSeek(line.startMs.toLong()) },
                )
            }
        }
    }
}

private enum class LineState { Sung, Now, Next }

@Composable
private fun LyricRow(
    line: LyricLine,
    endMs: Int,
    state: LineState,
    position: () -> Long,
    onClick: () -> Unit,
) {
    val type = LocalSonoraTypography.current
    val motion = rememberMotionEnabled()
    val now = state == LineState.Now
    val alpha by animateFloatAsState(
        when (state) {
            LineState.Now -> 1f
            LineState.Sung -> 0.32f
            LineState.Next -> 0.5f
        },
        tween(320),
        label = "lyric-alpha",
    )
    val scale by animateFloatAsState(
        if (now) 1f else 0.94f,
        spring(dampingRatio = 0.7f, stiffness = 300f),
        label = "lyric-scale",
    )
    val instrumental = line.text.isBlank()
    Box(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = tr(R.string.lyrics_play_from), onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
            },
    ) {
        if (instrumental) {
            InstrumentalDots(active = now && motion, startMs = line.startMs, endMs = endMs, position = position)
        } else {
            Text(
                line.text,
                style = type.headline.copy(fontSize = 27.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
                color = Color.White,
                modifier = if (now) {
                    Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            // Unsung part of the line stays soft; the sung part is full white.
                            val span = (endMs - line.startMs).coerceAtLeast(1)
                            val p = ((position() - line.startMs).toFloat() / span).coerceIn(0f, 1f)
                            val x = size.width * p
                            val feather = 24.dp.toPx()
                            drawRect(
                                Brush.horizontalGradient(
                                    0f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.5f),
                                    startX = x - feather,
                                    endX = x + feather,
                                ),
                                topLeft = Offset(x - feather, 0f),
                                size = Size(size.width - x + feather, size.height),
                                blendMode = BlendMode.DstOut,
                            )
                        }
                } else {
                    Modifier
                },
            )
        }
    }
}

/** Three dots that fill up through an instrumental break. */
@Composable
private fun InstrumentalDots(active: Boolean, startMs: Int, endMs: Int, position: () -> Long) {
    Box(
        Modifier
            .size(width = 72.dp, height = 34.dp)
            .semantics { contentDescription = tr(R.string.lyrics_instrumental) }
            .drawWithContent {
                val span = (endMs - startMs).coerceAtLeast(1)
                val p = if (active) ((position() - startMs).toFloat() / span).coerceIn(0f, 1f) else 0f
                val r = 5.dp.toPx()
                for (i in 0 until 3) {
                    val fill = ((p * 3f) - i).coerceIn(0f, 1f)
                    val cx = r + i * (size.width - 2 * r) / 2f
                    drawCircle(Color.White.copy(alpha = 0.3f + 0.7f * fill), r * (1f + 0.25f * fill), Offset(cx, size.height / 2f))
                }
            },
    )
}

@Composable
private fun PlainLines(lyrics: Lyrics, modifier: Modifier = Modifier) {
    val type = LocalSonoraTypography.current
    LazyColumn(
        modifier = modifier.fillMaxWidth().edgeFade(),
        contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 32.dp, bottom = 96.dp),
    ) {
        itemsIndexed(lyrics.lines) { _, line ->
            Text(
                line.text.ifBlank { " " },
                style = type.title.copy(fontSize = 21.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.widthIn(max = 640.dp).padding(vertical = 2.dp),
            )
        }
    }
}

/** Soft top and bottom edges so lines melt in and out instead of cutting. */
private fun Modifier.edgeFade(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = 72.dp.toPx().coerceAtMost(size.height / 3f)
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = h),
            size = Size(size.width, h),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = size.height - h, endY = size.height),
            topLeft = Offset(0f, size.height - h),
            size = Size(size.width, h),
            blendMode = BlendMode.DstIn,
        )
    }
