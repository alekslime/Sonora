package com.sonora.home

import com.sonora.components.pressScale
import com.sonora.components.rememberPressScale
import androidx.compose.foundation.LocalIndication
import com.sonora.components.LocalChromeInset
import com.sonora.components.glassFill
import com.sonora.components.GlassCard
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.browse.AlbumTile
import com.sonora.browse.SongRow
import com.sonora.browse.SongMenuSheet
import com.sonora.data.LibrarySort
import com.sonora.components.CoverArt
import com.sonora.components.EmptyState
import com.sonora.components.HeaderIconButton
import com.sonora.components.PageInset
import com.sonora.components.PillButton
import com.sonora.components.ScreenHeader
import com.sonora.components.SectionTitle
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.LibraryIndex
import com.sonora.data.PlaybackSnapshot
import com.sonora.data.artistOf
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.rememberAlbumArtwork
import com.sonora.data.toMinSec
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.ListeningStats
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.PlayHistory
import com.sonora.nowplaying.QueueSpec
import com.sonora.nowplaying.QueueSpecs
import com.sonora.nowplaying.rememberQueueArtAlbum
import com.sonora.nowplaying.rememberQueueArtist
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import com.sonora.theme.wash
import java.time.LocalTime
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

enum class HomeTab(private val labelRes: Int, val icon: ImageVector, val iconIdle: ImageVector) {
    HOME(R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home),
    LIBRARY(R.string.library, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    LIKED(R.string.tab_liked, Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    ;

    val label: String get() = tr(labelRes)
}

private val CardShape = RoundedCornerShape(24.dp)

/**
 * Home: a greeting, continue listening, liked songs, recently played,
 * a shelf of albums and lifetime stats. Sections with nothing to show
 * stay hidden; a fresh install gets one clear way into the library.
 */
@Composable
fun HomeScreen(
    albums: List<Album>,
    session: NowPlayingState?,
    snapshot: PlaybackSnapshot?,
    demo: Boolean,
    onExitDemo: (() -> Unit)?,
    onResumeSnapshot: (album: Album, trackIndex: Int, positionMs: Long, shuffle: Boolean) -> Unit,
    onPlayQueue: (entry: LikedEntry, context: List<LikedEntry>, spec: QueueSpec) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenLibrary: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAlbum: (Album) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onOpenYear: () -> Unit = {},
) {
    val likedKeys = LikedStore.liked
    val liked = remember(likedKeys, albums) { LikedStore.resolve(likedKeys, albums) }
    val historyKeys = PlayHistory.entries
    val recentAll = remember(historyKeys, albums) { LibraryIndex.of(albums).resolveOrdered(historyKeys) }
    val recent = recentAll.take(5)
    val totalPlays = ListeningStats.totalPlays
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    val snapshotAlbum = remember(snapshot, albums) { snapshotAlbumOf(snapshot, albums) }
    // Newest arrivals; only when the library knows when files came in.
    val shelf = remember(albums) {
        if (albums.any { it.addedAt > 0L }) LibrarySort.recentlyAdded(albums).take(12) else emptyList()
    }
    val artists = remember(albums) { LibraryIndex.of(albums).artists.sortedByDescending { it.songCount }.take(12) }
    // Recent albums first, then the rest of the library, for the grid.
    val picks = remember(recentAll, albums) {
        (recentAll.map { it.album } + albums).distinctBy { it.id }
    }
    var menuFor by remember { mutableStateOf<LikedEntry?>(null) }
    menuFor?.let { entry ->
        SongMenuSheet(
            entry = entry,
            onDismiss = { menuFor = null },
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
        )
    }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
    ) {
        item(key = "header") {
            ScreenHeader(
                title = greeting(),
                subtitle = if (demo) tr(R.string.exploring_demo) else tr(R.string.albums_on_device, trCount(R.plurals.albums, albums.size)),
                // Search lives in the floating bar; only Settings up here.
                actions = {
                    HeaderIconButton(Icons.Filled.Settings, tr(R.string.settings), onOpenSettings)
                },
            )
        }
        if (demo && onExitDemo != null) {
            item(key = "demo") {
                DemoBanner(onExitDemo, Modifier.padding(horizontal = PageInset, vertical = 8.dp))
            }
        }
        // A live session already has the mini-player; the card is for
        // picking up where the last launch left off.
        if (session == null && snapshot != null && snapshotAlbum != null) {
            item(key = "continue") {
                ContinueCard(
                    album = rememberQueueArtAlbum(snapshotAlbum, snapshot.trackIndex, albums),
                    trackTitle = snapshot.trackTitles.getOrElse(snapshot.trackIndex) { snapshotAlbum.title },
                    artistLine = snapshotAlbum.tracks.getOrNull(snapshot.trackIndex)?.artist
                        ?: rememberQueueArtist(snapshotAlbum, snapshot.trackIndex, albums),
                    positionMs = { snapshot.positionMs },
                    durationMs = snapshotAlbum.tracks.getOrNull(snapshot.trackIndex)?.durationMs ?: 0L,
                    playing = false,
                    onResume = {
                        onResumeSnapshot(
                            snapshotAlbum, snapshot.trackIndex,
                            snapshot.positionMs, snapshot.shuffle,
                        )
                    },
                    modifier = Modifier.padding(horizontal = PageInset, vertical = 8.dp),
                )
            }
        }
        if (picks.isNotEmpty()) {
            item(key = "picks") {
                QuickPicks(
                    albums = picks,
                    likedCount = liked.size,
                    onOpenLiked = onOpenLiked,
                    onOpenAlbum = onOpenAlbum,
                    modifier = Modifier.padding(horizontal = PageInset, vertical = 8.dp),
                )
            }
        }
        if (recent.isNotEmpty()) {
            item(key = "recent") {
                Spacer(Modifier.height(16.dp))
                SectionTitle(tr(R.string.recently_played))
                Spacer(Modifier.height(8.dp))
                GlassCard(Modifier.padding(horizontal = PageInset)) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        recent.forEach { entry ->
                            val key = remember(entry) { LikedStore.keyFor(entry.album, entry.trackIndex) }
                            SongRow(
                                entry = entry,
                                onPlay = { onPlayQueue(entry, recentAll, QueueSpecs.recent(recentAll.size)) },
                                liked = LikedStore.isLiked(key),
                                onSwipeLike = { LikedStore.toggle(key) },
                                nowPlaying = key == sessionKey,
                                subtitle = "${artistOf(entry)} · ${entry.album.title}",
                                onMore = { menuFor = entry },
                            )
                        }
                    }
                }
            }
        }
        if (liked.isNotEmpty()) {
            item(key = "liked") {
                Spacer(Modifier.height(24.dp))
                SectionTitle(tr(R.string.liked_songs), action = tr(R.string.see_all), onAction = onOpenLiked)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = PageInset),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(liked.take(12), key = { LikedStore.keyFor(it.album, it.trackIndex) }) { entry ->
                        Box(Modifier.animateItem()) {
                            LikedCard(
                                entry = entry,
                                onPlay = { onPlayQueue(entry, liked, QueueSpecs.liked(liked.size)) },
                            )
                        }
                    }
                }
            }
        }
        if (shelf.isNotEmpty()) {
            item(key = "recently-added") {
                Spacer(Modifier.height(24.dp))
                SectionTitle(tr(R.string.recently_added), action = tr(R.string.library), onAction = onOpenLibrary)
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = PageInset),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(shelf, key = { it.id }) { album ->
                        Box(Modifier.animateItem()) {
                            AlbumTile(album = album, onOpen = { onOpenAlbum(album) }, modifier = Modifier.width(144.dp))
                        }
                    }
                }
            }
        }
        if (artists.size > 1) {
            item(key = "artists") {
                Spacer(Modifier.height(24.dp))
                SectionTitle(tr(R.string.artists))
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = PageInset),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(artists, key = { it.name }) { artist ->
                        Box(Modifier.animateItem()) {
                            ArtistBubble(
                                name = artist.name,
                                album = artist.albums.first(),
                                onOpen = { onOpenArtist(artist.name) },
                            )
                        }
                    }
                }
            }
        }
        if (totalPlays > 0) {
            item(key = "stats") {
                Spacer(Modifier.height(24.dp))
                StatsCard(albums = albums, onOpenYear = onOpenYear, modifier = Modifier.padding(horizontal = PageInset))
            }
        }
        if (session == null && snapshotAlbum == null && liked.isEmpty() && recent.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Filled.LibraryMusic,
                    title = tr(R.string.nothing_played),
                    message = tr(R.string.nothing_played_hint),
                    actionLabel = tr(R.string.open_library),
                    onAction = onOpenLibrary,
                )
            }
        }
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> tr(R.string.greet_morning)
    in 12..17 -> tr(R.string.greet_afternoon)
    in 18..22 -> tr(R.string.greet_evening)
    else -> tr(R.string.greet_night)
}

private fun snapshotAlbumOf(snapshot: PlaybackSnapshot?, albums: List<Album>): Album? {
    if (snapshot == null) return null
    albums.firstOrNull { it.id == snapshot.albumId }?.let { return it }
    val rebuilt = snapshot.toAlbum() ?: return null
    if (snapshot.trackIndex !in rebuilt.tracks.indices) return null
    // Browsing the demo: a real-library snapshot can neither resolve its
    // artists nor play without leaving the demo, so don't offer it.
    if (rebuilt.isReal && albums.isNotEmpty() && albums.none { it.isReal }) return null
    return rebuilt
}

@Composable
private fun DemoBanner(onExitDemo: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(glassFill())
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            tr(R.string.demo_note),
            style = type.caption,
            color = colors.ivory,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            tr(R.string.use_my_music),
            style = type.caption.copy(fontWeight = FontWeight.Bold),
            color = colors.accent,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = tr(R.string.use_my_music_library), onClick = onExitDemo)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ContinueCard(
    album: Album,
    trackTitle: String,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
    artistLine: String = album.artist,
    /** Read in draw/derived scopes only, never in this composable. */
    positionMs: () -> Long = { 0L },
    durationMs: Long = 0L,
    playing: Boolean = false,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.THUMB)
    val accent = rememberAlbumAccent(album)
    val tick = rememberTapTick()
    val press = rememberPressScale(0.98f)
    Column(
        modifier
            .pressScale(press)
            .fillMaxWidth()
            .clip(CardShape)
            .background(com.sonora.components.glassFill(accent))
            .border(1.dp, colors.content.copy(alpha = if (colors.isLight) 0.10f else 0.14f), CardShape)
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = tr(R.string.open_the_player), onClick = { tick(); onResume() })
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The icon's motif: the record slides out of the sleeve, and
            // turns while it plays.
            com.sonora.components.RecordSleeve(art = art, size = 76.dp, spinning = playing)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (playing) tr(R.string.now_spinning) else tr(R.string.continue_listening),
                    style = type.labelCaps.copy(fontSize = 10.sp, letterSpacing = 1.4.sp),
                    color = colors.accent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    trackTitle,
                    style = type.title,
                    color = colors.ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    artistLine,
                    style = type.caption,
                    color = colors.ivoryDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.content),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.contentInverse, modifier = Modifier.size(26.dp))
            }
        }
        if (durationMs > 0) {
            Spacer(Modifier.height(12.dp))
            val trackTint = colors.content.copy(alpha = 0.14f)
            val fillTint = colors.accent
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .drawBehind {
                        val radius = CornerRadius(size.height / 2f)
                        drawRoundRect(trackTint, cornerRadius = radius)
                        val f = (positionMs().toFloat() / durationMs).coerceIn(0f, 1f)
                        if (f > 0f) {
                            drawRoundRect(fillTint, size = Size(size.width * f, size.height), cornerRadius = radius)
                        }
                    },
            )
            Spacer(Modifier.height(6.dp))
            val position by rememberUpdatedState(positionMs)
            val elapsed by remember { derivedStateOf { position() / 1000 * 1000 } }
            Row {
                Text(elapsed.toMinSec(), style = type.figures.copy(fontSize = 12.sp), color = colors.ivoryFaint)
                Spacer(Modifier.weight(1f))
                Text(durationMs.toMinSec(), style = type.figures.copy(fontSize = 12.sp), color = colors.ivoryFaint)
            }
        }
    }
}

@Composable
private fun StatsCard(albums: List<Album>, onOpenYear: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val stats = ListeningStats.summary()
    val topTrack = stats.topTrackKey?.let { key -> LibraryIndex.of(albums).entryFor(key) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    val series = if (weekly) ListeningStats.playsByWeek() else ListeningStats.playsByDay()
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(glassFill())
            .padding(18.dp),
    ) {
        Text(tr(R.string.your_listening), style = type.title.copy(fontWeight = FontWeight.Bold), color = colors.ivory)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(ListeningStats.formatDuration(stats.totalMs), style = type.display, color = colors.ivory)
                Text(
                    trCount(R.plurals.plays, stats.totalPlays),
                    style = type.caption,
                    color = colors.ivoryDim,
                )
            }
            if (series.any { it > 0 }) {
                Sparkline(series, bars = weekly, color = colors.accent)
            }
        }
        if (series.any { it > 0 }) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(tr(R.string.seven_days) to false, tr(R.string.six_weeks) to true).forEach { (label, value) ->
                    val active = weekly == value
                    Text(
                        label,
                        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = if (active) colors.ivory else colors.ivoryFaint,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.content.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable(role = Role.Tab) { weekly = value }
                            .semantics { selected = active }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
        if (stats.topArtists.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(tr(R.string.top_artists), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
            Spacer(Modifier.height(6.dp))
            stats.topArtists.forEachIndexed { i, artist ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${i + 1}",
                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent,
                        modifier = Modifier.width(20.dp),
                    )
                    Text(
                        artist.name,
                        style = type.body,
                        color = colors.ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        trCount(R.plurals.plays, artist.plays),
                        style = type.caption,
                        color = colors.ivoryDim,
                    )
                }
            }
        }
        val index = LibraryIndex.of(albums)
        val topSongs = ListeningStats.topByTime(3).mapNotNull { (key, ms) ->
            index.entryFor(key)?.let { it.album.tracks[it.trackIndex].title to ms }
        }
        if (topSongs.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(tr(R.string.top_songs), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
            Spacer(Modifier.height(6.dp))
            topSongs.forEachIndexed { i, (title, ms) ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${i + 1}",
                        style = type.caption.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent,
                        modifier = Modifier.width(20.dp),
                    )
                    Text(
                        title,
                        style = type.body,
                        color = colors.ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(ListeningStats.formatListen(ms), style = type.caption, color = colors.ivoryDim)
                }
            }
        } else if (topTrack != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                tr(R.string.most_played_x, topTrack.album.tracks[topTrack.trackIndex].title),
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (stats.totalPlays > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                tr(R.string.your_year_in_music, java.time.LocalDate.now().year) + "  →",
                style = type.labelCaps.copy(fontSize = 12.sp),
                color = colors.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenYear)
                    .padding(vertical = 6.dp),
            )
        }
    }
}

/** Tiny trend chart: a line for days, bars for weeks. */
@Composable
private fun Sparkline(values: List<Int>, bars: Boolean, color: Color) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Canvas(
        Modifier
            .size(width = 112.dp, height = 40.dp)
            .semantics { contentDescription = tr(R.string.plays_trend, values.joinToString()) },
    ) {
        val n = values.size
        if (n == 0) return@Canvas
        if (bars) {
            val slot = size.width / n
            val barW = slot * 0.5f
            values.forEachIndexed { i, v ->
                val h = (v.toFloat() / max) * size.height
                drawRoundRect(
                    color.copy(alpha = if (i == n - 1) 1f else 0.55f),
                    topLeft = Offset(i * slot + (slot - barW) / 2f, size.height - h),
                    size = Size(barW, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(barW / 2f),
                )
            }
        } else {
            val step = size.width / (n - 1).coerceAtLeast(1)
            val pad = 3.dp.toPx()
            val path = Path()
            values.forEachIndexed { i, v ->
                val x = i * step
                val y = pad + (size.height - 2 * pad) * (1f - v.toFloat() / max)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            val lastY = pad + (size.height - 2 * pad) * (1f - values.last().toFloat() / max)
            drawCircle(color, 3.5.dp.toPx(), Offset(size.width, lastY))
        }
    }
}

@Composable
private fun LikedCard(entry: LikedEntry, onPlay: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(entry.album, ArtSize.CARD)
    val track = entry.album.tracks[entry.trackIndex]
    val tick = rememberTapTick()
    val press = rememberPressScale()
    Column(
        Modifier
            .pressScale(press)
            .width(128.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = tr(R.string.play_x, track.title), onClick = { tick(); onPlay() }),
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            track.title,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ivory,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            artistOf(entry),
            style = type.caption,
            color = colors.ivoryDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}



/**
 * Two-column grid of compact tiles (cover + name) for the things you
 * reach for most: Liked songs, then recent albums. Six at a glance in
 * the space one shelf used to take.
 */
@Composable
private fun QuickPicks(
    albums: List<Album>,
    likedCount: Int,
    onOpenLiked: () -> Unit,
    onOpenAlbum: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slots = buildList<(@Composable (Modifier) -> Unit)> {
        if (likedCount > 0) add { m -> LikedPick(likedCount, onOpenLiked, m) }
        albums.take(if (likedCount > 0) 5 else 6).forEach { album -> add { m -> AlbumPick(album, { onOpenAlbum(album) }, m) } }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        slots.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { slot -> slot(Modifier.weight(1f)) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private val PickShape = RoundedCornerShape(16.dp)

@Composable
private fun PickTile(
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier,
    leading: @Composable () -> Unit,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val press = rememberPressScale(0.97f)
    Row(
        modifier
            .pressScale(press)
            .height(60.dp)
            .clip(PickShape)
            .background(glassFill())
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = description) { tick(); onClick() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(60.dp)) { leading() }
        Text(
            title,
            style = type.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 16.sp),
            color = colors.ivory,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
private fun AlbumPick(album: Album, onOpen: () -> Unit, modifier: Modifier) {
    val art = rememberAlbumArtwork(album, ArtSize.THUMB)
    PickTile(album.title, tr(R.string.open_x, album.title), onOpen, modifier) {
        CoverArt(art = art, fallbackLetter = "", modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun LikedPick(count: Int, onOpen: () -> Unit, modifier: Modifier) {
    val colors = LocalSonoraColors.current
    PickTile(tr(R.string.liked_songs), tr(R.string.open_liked_n, trCount(R.plurals.songs, count)), onOpen, modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.coral),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
    }
}

/** Round portrait (their first cover) with the name beneath. */
@Composable
private fun ArtistBubble(name: String, album: Album, onOpen: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.CARD)
    val tick = rememberTapTick()
    val press = rememberPressScale()
    Column(
        Modifier
            .pressScale(press)
            .width(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = tr(R.string.open_x, name)) { tick(); onOpen() },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            name,
            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ivory,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
