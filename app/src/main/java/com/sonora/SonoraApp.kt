package com.sonora

import com.sonora.home.ChromeWideWidth
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateFloatAsState
import com.sonora.components.rememberMusicEnergy
import com.sonora.nowplaying.LocalNowPlaying
import com.sonora.components.LocalSharedScope
import com.sonora.components.LocalNavScope
import com.sonora.components.LocalSharedArtEnabled

import com.sonora.theme.SonoraColors
import androidx.compose.ui.Alignment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import com.sonora.home.chromeHeight
import com.sonora.home.GlassChrome
import com.sonora.components.LocalChromeInset
import com.sonora.components.LocalHazeState
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.HazeState
import androidx.compose.runtime.CompositionLocalProvider
import com.sonora.data.rememberAlbumAccent
import com.sonora.components.LocalGlassTint
import com.sonora.components.ArtBackdrop
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import android.app.Activity
import android.content.pm.PackageManager
import android.widget.Toast
import com.sonora.browse.ArtistDetailScreen
import com.sonora.browse.BrowseScreen
import com.sonora.browse.EmptyLibraryScreen
import com.sonora.browse.FavoritePartsScreen
import com.sonora.browse.LibraryGateScreen
import com.sonora.browse.LikedScreen
import com.sonora.browse.PlaylistDetailScreen
import com.sonora.data.Album
import com.sonora.data.LibraryIndex
import com.sonora.data.LibraryLists
import com.sonora.data.MediaLibrary
import com.sonora.data.LibraryHolder
import com.sonora.data.MockLibrary
import com.sonora.data.PlaybackSnapshot
import com.sonora.data.SonoraPrefs
import com.sonora.data.audioLibraryPermission
import com.sonora.detail.AlbumDetailScreen
import com.sonora.home.HomeScreen
import com.sonora.home.HomeTab
import com.sonora.gesture.GestureAction
import com.sonora.gesture.GestureConfigStore
import com.sonora.gesture.GestureContext
import com.sonora.gesture.SonoraGestureLayer
import com.sonora.gesture.isAssistiveTouchActive
import com.sonora.liquid.LiquidOverlay
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.ListeningStats
import com.sonora.nowplaying.MiniPlayer
import com.sonora.nowplaying.NowPlayingScreen
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.PlayHistory
import com.sonora.nowplaying.PlaylistsStore
import com.sonora.nowplaying.QueueIds
import com.sonora.nowplaying.QueueSpec
import com.sonora.nowplaying.QueueSpecs
import com.sonora.nowplaying.buildQueueAlbum
import com.sonora.nowplaying.queueArtAlbum
import com.sonora.nowplaying.rebuildQueue
import com.sonora.nowplaying.rememberQueueArtAlbum
import com.sonora.nowplaying.rememberQueueArtist
import com.sonora.playback.PlaybackHub
import com.sonora.settings.SettingsSheet
import com.sonora.playback.PlaybackOrchestrator
import com.sonora.studio.AudioStudioScreen
import com.sonora.studio.AudioStudioStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.SonoraMotion
import com.sonora.theme.SonoraTheme
import com.sonora.theme.ThemeStore
import kotlinx.coroutines.launch
import kotlin.random.Random
import com.sonora.i18n.tr

private sealed interface Destination {
    data object Home : Destination
    data object Browse : Destination
    data object Liked : Destination
    data class Detail(val albumId: String) : Destination
    data class ArtistPage(val name: String) : Destination
    data class PlaylistPage(val id: String) : Destination
    data object FavoriteParts : Destination
    data class SmartPage(val id: String) : Destination
    data class NowPlaying(val albumId: String, val startTrackIndex: Int) : Destination
}

private val DestinationSaver = Saver<Destination, String>(
    save = {
        when (it) {
            Destination.Home -> "home"
            Destination.Browse -> "browse"
            Destination.Liked -> "liked"
            is Destination.Detail -> "detail:${it.albumId}"
            is Destination.ArtistPage -> "artist:${it.name}"
            is Destination.PlaylistPage -> "playlist:${it.id}"
            Destination.FavoriteParts -> "parts"
            is Destination.SmartPage -> "smart:${it.id}"
            is Destination.NowPlaying -> "nowplaying:${it.albumId}:${it.startTrackIndex}"
        }
    },
    restore = { route ->
        when {
            route == "home" -> Destination.Home
            route == "browse" || route == "shelf" -> Destination.Browse
            route == "liked" -> Destination.Liked
            route == "parts" -> Destination.FavoriteParts
            route.startsWith("smart:") -> Destination.SmartPage(route.removePrefix("smart:"))
            route.startsWith("detail:") -> Destination.Detail(route.removePrefix("detail:"))
            route.startsWith("artist:") -> Destination.ArtistPage(route.removePrefix("artist:"))
            route.startsWith("playlist:") -> Destination.PlaylistPage(route.removePrefix("playlist:"))
            route.startsWith("nowplaying:") -> {
                val parts = route.removePrefix("nowplaying:").split(":")
                Destination.NowPlaying(parts[0], parts.getOrNull(1)?.toIntOrNull() ?: 0)
            }
            else -> Destination.Home
        }
    },
)

private val Destination.isTab: Boolean
    get() = this == Destination.Home || this == Destination.Browse || this == Destination.Liked

/** Saver scope for turning a destination into its route key outside rememberSaveable. */
private object SaverScopeStub : androidx.compose.runtime.saveable.SaverScope {
    override fun canBeSaved(value: Any): Boolean = true
}

/** Stable string key for a destination (its saved route). */
private fun routeOf(d: Destination): String = with(DestinationSaver) { SaverScopeStub.save(d) }!!

/** Left-to-right order of the root tabs, for directional tab slides. */
private val Destination.tabOrder: Int
    get() = when (this) {
        Destination.Home -> 0
        Destination.Browse -> 1
        Destination.Liked -> 2
        else -> -1
    }

/**
 * Directional, spring-driven transitions. Pushes glide in from the right
 * while the page beneath recedes; pops reverse it with the leaving page on
 * top. Tabs slide a little toward the tab you picked. Now Playing rises
 * from below. Slides run on [SonoraMotion.pageSpring], so a transition
 * interrupted mid-flight (a quick back after a push) continues from where
 * it is rather than jumping. [predictive] means the leaving page already
 * shrank under the back gesture: it just lets go, and the page behind
 * comes forward.
 */
private fun navTransition(
    from: Destination,
    to: Destination,
    forward: Boolean,
    predictive: Boolean,
): ContentTransform {
    val page = SonoraMotion.pageSpring()
    val fadeInPage = fadeIn(tween(SonoraMotion.PUSH_MILLIS, delayMillis = 30))
    val fadeOutPage = fadeOut(tween(SonoraMotion.PUSH_MILLIS))
    val recede = scaleOut(tween(SonoraMotion.PUSH_MILLIS + 60), targetScale = 0.96f)
    val comeForward = scaleIn(SonoraMotion.pageSpringOf(), initialScale = 0.96f)
    return when {
        predictive -> ContentTransform(
            targetContentEnter = fadeIn(tween(SonoraMotion.PUSH_MILLIS)) + comeForward,
            initialContentExit = fadeOut(tween(SonoraMotion.TAB_MILLIS + 40)),
            targetContentZIndex = -1f,
        )
        to is Destination.NowPlaying -> ContentTransform(
            targetContentEnter = slideInVertically(page) { it / 6 } + fadeInPage,
            initialContentExit = fadeOutPage + recede,
        )
        from is Destination.NowPlaying -> ContentTransform(
            targetContentEnter = fadeIn(tween(SonoraMotion.PUSH_MILLIS)) + comeForward,
            initialContentExit = slideOutVertically(page) { it / 6 } + fadeOutPage,
            targetContentZIndex = -1f,
        )
        from.isTab && to.isTab -> {
            val dir = if (to.tabOrder >= from.tabOrder) 1 else -1
            ContentTransform(
                targetContentEnter = slideInHorizontally(page) { dir * it / 14 } +
                    fadeIn(tween(SonoraMotion.TAB_MILLIS + 40, delayMillis = 20)),
                initialContentExit = slideOutHorizontally(page) { -dir * it / 20 } +
                    fadeOut(tween(SonoraMotion.TAB_MILLIS)),
            )
        }
        forward -> ContentTransform(
            targetContentEnter = slideInHorizontally(page) { it / 5 } + fadeInPage,
            initialContentExit = slideOutHorizontally(page) { -it / 10 } + fadeOutPage + recede,
        )
        else -> ContentTransform(
            targetContentEnter = slideInHorizontally(page) { -it / 10 } + fadeInPage + comeForward,
            initialContentExit = slideOutHorizontally(page) { it / 5 } + fadeOutPage,
            targetContentZIndex = -1f,
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AppSleepSheet(onDismiss: () -> Unit) {
    val colors = LocalSonoraColors.current
    com.sonora.components.GlassSheet(onDismiss = onDismiss) {
        com.sonora.nowplaying.SleepSheet(onDone = onDismiss)
    }
}

private val StackSaver = Saver<List<Destination>, ArrayList<String>>(
    save = { stack -> ArrayList(stack.map { with(DestinationSaver) { save(it)!! } }) },
    restore = { routes -> routes.map { DestinationSaver.restore(it)!! } },
)

/** M5 library source: real scan, permission gate, empty state, or demo. */
/** Lets the splash screen hold until the first real frame is ready. */
object AppStartup {
    @Volatile
    var ready: Boolean = false
}

private sealed interface LibraryState {
    data object Loading : LibraryState
    data object NeedsPermission : LibraryState
    data object Empty : LibraryState
    data class Ready(val albums: List<Album>) : LibraryState
    data class Demo(val albums: List<Album>) : LibraryState
}

/**
 * SONORA root. Tab navigation (Home, Library, Liked) with Detail and
 * Now Playing pushed on top. A floating mini-player follows the
 * app-scoped session everywhere but Now Playing; Liquid and Audio
 * Studio are overlays above navigation so playback survives visits.
 * The library is scanned from MediaStore once audio access is granted;
 * until then (or when empty) the mock library serves as a demo mode.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SonoraApp() {
    SonoraTheme {
        val colors = LocalSonoraColors.current
        val appContext = LocalContext.current.applicationContext
        val scope = rememberCoroutineScope()
        var library by remember { mutableStateOf<LibraryState>(LibraryState.Loading) }

        suspend fun refreshLibrary() {
            if (ContextCompat.checkSelfPermission(appContext, audioLibraryPermission()) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                library = LibraryState.NeedsPermission
                return
            }
            library = LibraryState.Loading
            val albums = MediaLibrary.scanLibrary(appContext.contentResolver)
            LibraryHolder.publish(albums)
            library = if (albums.isEmpty()) LibraryState.Empty else LibraryState.Ready(albums)
        }

        var refreshing by remember { mutableStateOf(false) }

        /** Pull-to-rescan: re-scans without flashing the loading screen. */
        fun rescan() {
            scope.launch {
                if (refreshing) return@launch
                if (ContextCompat.checkSelfPermission(appContext, audioLibraryPermission()) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    return@launch
                }
                refreshing = true
                try {
                    val albums = MediaLibrary.scanLibrary(appContext.contentResolver)
                    LibraryHolder.publish(albums)
                    library = if (albums.isEmpty()) LibraryState.Empty else LibraryState.Ready(albums)
                } finally {
                    refreshing = false
                }
            }
        }

        // After two refusals Android stops showing the dialog and the
        // request returns at once; then only the app's settings can help.
        var deniedForGood by rememberSaveable { mutableStateOf(false) }
        val hostActivity = LocalContext.current as? Activity
        val permissionLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                val activity = hostActivity
                deniedForGood = !granted && activity != null &&
                    !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, audioLibraryPermission())
                scope.launch { refreshLibrary() }
            }
        // Coming back from the settings screen: look again.
        val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
        androidx.compose.runtime.DisposableEffect(lifecycle) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && library == LibraryState.NeedsPermission) {
                    scope.launch { refreshLibrary() }
                }
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }

        var snapshot by remember { mutableStateOf<PlaybackSnapshot?>(null) }
        LaunchedEffect(Unit) {
            // Theme first so a dark-mode choice never flashes light; the
            // library scan then runs in parallel with the other prefs
            // instead of waiting for all of them.
            ThemeStore.replace(SonoraPrefs.loadTheme(appContext))
            // Song detail edits shape the scan, so they come first.
            com.sonora.data.TagEditStore.replace(SonoraPrefs.loadTagEdits(appContext))
            launch { refreshLibrary() }
            launch { com.sonora.data.TagEditStore.changed.collect { rescan() } }
            AudioStudioStore.replace(SonoraPrefs.loadStudio(appContext))
            GestureConfigStore.replace(SonoraPrefs.loadGestures(appContext))
            com.sonora.nowplaying.FavoriteParts.title = tr(R.string.favorite_parts)
            launch { com.sonora.nowplaying.LyricsStore.init(appContext) }
            launch {
                val version = runCatching { appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName }.getOrNull()
                com.sonora.nowplaying.LrcLib.userAgent = "Spindle/${version ?: "1"} (Android music player)"
                com.sonora.nowplaying.LyricsOnline.init(appContext, SonoraPrefs.loadLyricsOnline(appContext))
            }
            launch { com.sonora.nowplaying.SleepTimer.fadeOut = SonoraPrefs.loadSleepFade(appContext) }
            com.sonora.nowplaying.StoreBoot.ensure(appContext)
            snapshot = SonoraPrefs.loadSnapshot(appContext)
            launch {
                snapshotFlow { AudioStudioStore.config }.collect {
                    SonoraPrefs.saveStudio(appContext, it)
                    // A hand-made change belongs to the speaker or car playing now.
                    com.sonora.studio.DeviceEq.edited(it)
                }
            }
            launch { snapshotFlow { GestureConfigStore.config }.collect { SonoraPrefs.saveGestures(appContext, it) } }
            launch { snapshotFlow { ThemeStore.mode }.collect { SonoraPrefs.saveTheme(appContext, it) } }
        }
        LaunchedEffect(library) {
            if (library != LibraryState.Loading) AppStartup.ready = true
        }

        val libraryAlbums: List<Album>? = when (val lib = library) {
            is LibraryState.Ready -> lib.albums
            is LibraryState.Demo -> lib.albums
            else -> null
        }
        val isDemo = library is LibraryState.Demo
        // Lyrics are gathered in the background for the whole library.
        LaunchedEffect(libraryAlbums, isDemo) {
            if (!isDemo) libraryAlbums?.let { com.sonora.nowplaying.LyricsOnline.sweep(appContext, it) }
        }

        var stack by rememberSaveable(stateSaver = StackSaver) {
            mutableStateOf<List<Destination>>(listOf(Destination.Home))
        }
        var liquidOpen by rememberSaveable { mutableStateOf(false) }
        var studioOpen by rememberSaveable { mutableStateOf(false) }
        var drivingOpen by rememberSaveable { mutableStateOf(false) }
        var yearOpen by rememberSaveable { mutableStateOf(false) }
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        var sleepOpen by rememberSaveable { mutableStateOf(false) }
        var tidyOpen by rememberSaveable { mutableStateOf(false) }
        // Seeded from the orchestrator: backing out of the app finishes
        // the activity but the service keeps playing, and the reopened
        // UI must pick that session back up (it used to show "Continue
        // listening" over live audio, and resuming restarted the song).
        var session by remember { mutableStateOf(PlaybackOrchestrator.state) }
        LaunchedEffect(Unit) {
            snapshotFlow { PlaybackOrchestrator.state }.collect { live ->
                if (live != null) session = live
            }
        }
        // The playing song's lyrics (and the next ones) come first.
        LaunchedEffect(session) {
            val active = session ?: return@LaunchedEffect
            if (!active.album.isReal) return@LaunchedEffect
            snapshotFlow { active.trackIndex }.collect {
                com.sonora.nowplaying.LyricsOnline.ahead(appContext, active.album, it)
            }
        }
        // App-scoped demo clock plus history: the mini-player and Home
        // stay live after leaving Now Playing. Real sessions are driven
        // by the service engine instead.
        LaunchedEffect(session) {
            val active = session ?: return@LaunchedEffect
            // Real sessions are counted by the orchestrator, also when
            // they play from the car with no screen open.
            if (active.album.isReal) return@LaunchedEffect
            fun note() {
                val key = LikedStore.keyFor(active.album, active.trackIndex)
                PlayHistory.record(key)
                val artist = LikedStore.resolveOrdered(listOf(key), libraryAlbums ?: emptyList())
                    .firstOrNull()?.album?.artist ?: active.album.artist
                ListeningStats.record(artist, key, active.track.durationMs)
            }
            note()
            var lastIndex = active.trackIndex
            launch { active.ticker() }
            snapshotFlow { active.trackIndex }.collect {
                if (it != lastIndex) {
                    lastIndex = it
                    note()
                }
            }
        }
        // Sleep timer lives at the root so it still fires from the
        // mini-player, Home or any other screen.
        LaunchedEffect(Unit) {
            com.sonora.nowplaying.SleepTimer.run(
                songRemainingMs = {
                    session?.let { live ->
                        val duration = live.durationMs
                        if (duration > 0L) duration - PlaybackHub.positionMs.value else null
                    }
                },
                songKey = { session?.let { it.album.id to it.trackIndex } },
                // Queues mix albums: each song knows the album it came from.
                albumKey = { session?.let { it.track.albumId ?: it.album.id } },
                lastOfAlbum = {
                    session?.let { live ->
                        val tracks = live.album.tracks
                        val i = live.trackIndex
                        val here = tracks.getOrNull(i)?.albumId ?: live.album.id
                        i >= tracks.lastIndex || (tracks[i + 1].albumId ?: live.album.id) != here
                    } ?: true
                },
                onExpire = { songChanged ->
                    session?.pause()
                    if (songChanged) session?.seekTo(0L)
                },
            )
        }
        val current = stack.last()
        // System bar glyphs follow the theme: dark icons on paper. Pages
        // that sit on their cover (album, artist, playlist, the player,
        // the visualizer) are always dark, so they keep white glyphs.
        val view = LocalView.current
        val onArt = !current.isTab || liquidOpen
        val darkGlyphs = colors.isLight && !onArt
        LaunchedEffect(darkGlyphs) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = darkGlyphs
                isAppearanceLightNavigationBars = darkGlyphs
            }
        }
        val gestureConfig = GestureConfigStore.config
        val assistiveTouch = remember(appContext) { isAssistiveTouchActive(appContext) }
        val gestureContext = when {
            studioOpen -> GestureContext.STUDIO
            current is Destination.NowPlaying -> GestureContext.NOW_PLAYING
            else -> GestureContext.OTHER
        }
        // Each destination keeps its own saved state (scroll positions,
        // search text, sort) so switching tabs or coming back from a
        // detail page lands exactly where you left.
        val saveableStates = rememberSaveableStateHolder()
        var navForward by remember { mutableStateOf(true) }
        // Predictive back: the page under the thumb and how far the
        // gesture has pulled it (0..1). Read only in a graphicsLayer.
        val backProgress = remember { Animatable(0f) }
        var backSwipe by remember { mutableStateOf<Destination?>(null) }
        var backFromLeft by remember { mutableStateOf(true) }
        var predictivePop by remember { mutableStateOf(false) }
        fun push(destination: Destination) {
            navForward = true
            predictivePop = false
            stack = stack + destination
        }
        fun popStack(predictive: Boolean) {
            if (stack.size > 1) {
                navForward = false
                predictivePop = predictive
                val gone = stack.last()
                stack = stack.dropLast(1)
                if (gone !in stack && !gone.isTab) {
                    saveableStates.removeState(routeOf(gone))
                }
            }
        }
        fun pop() = popStack(predictive = false)
        fun selectTab(tab: HomeTab) {
            navForward = true
            predictivePop = false
            stack.filter { !it.isTab }.forEach { saveableStates.removeState(routeOf(it)) }
            stack = listOf(
                when (tab) {
                    HomeTab.HOME -> Destination.Home
                    HomeTab.LIBRARY -> Destination.Browse
                    HomeTab.LIKED -> Destination.Liked
                },
            )
        }
        /** Only one source plays: starting real pauses demo and back. */
        fun pauseOtherSource(startingReal: Boolean) {
            if (startingReal) {
                session?.takeIf { !it.album.isReal }?.pause()
            } else {
                PlaybackOrchestrator.state?.pause()
            }
        }
        fun playQueue(
            entry: LikedEntry,
            context: List<LikedEntry>,
            spec: QueueSpec,
            shuffle: Boolean = false,
        ) {
            if (context.isEmpty()) return
            val tapped = LikedStore.keyFor(entry.album, entry.trackIndex)
            val at = context.indexOfFirst {
                LikedStore.keyFor(it.album, it.trackIndex) == tapped
            }.coerceAtLeast(0)
            val start = if (shuffle && context.size > 1) {
                var pick = at
                while (pick == at) pick = Random.nextInt(context.size)
                pick
            } else {
                at
            }
            val album = buildQueueAlbum(spec, context)
            if (album.isReal) {
                pauseOtherSource(startingReal = true)
                PlaybackOrchestrator.startAlbum(appContext, album, start, shuffle = shuffle)
            } else {
                pauseOtherSource(startingReal = false)
            }
            push(Destination.NowPlaying(album.id, start))
        }
        var resumedVirtual by remember { mutableStateOf<Album?>(null) }
        fun resumeSnapshot(album: Album, trackIndex: Int, positionMs: Long, shuffle: Boolean) {
            pauseOtherSource(startingReal = true)
            PlaybackOrchestrator.startAlbum(
                appContext, album, trackIndex,
                positionMs = positionMs, playing = true, shuffle = shuffle,
            )
            resumedVirtual = album
            push(Destination.NowPlaying(album.id, trackIndex))
        }
        var searchRequest by remember { mutableIntStateOf(0) }
        fun openSearch() {
            selectTab(HomeTab.LIBRARY)
            searchRequest++
        }
        fun expandPlayer() {
            val active = session ?: return
            push(Destination.NowPlaying(active.album.id, active.trackIndex))
        }
        LaunchedEffect(Unit) {
            PlaybackHub.skippedTrack.collect { title ->
                Toast.makeText(appContext, tr(R.string.skipped_unplayable, title), Toast.LENGTH_SHORT).show()
            }
        }
        // System back, with the Android 14 predictive gesture: the page
        // shrinks and leans toward the swiped edge as the thumb moves,
        // springs back if the gesture is abandoned, and lets go into the
        // page behind when it commits. Older Android just pops.
        PredictiveBackHandler(enabled = stack.size > 1) { events ->
            val target = stack.last()
            backProgress.snapTo(0f)
            backSwipe = target
            try {
                events.collect { event ->
                    backFromLeft = event.swipeEdge == BackEventCompat.EDGE_LEFT
                    backProgress.snapTo(event.progress)
                }
                popStack(predictive = backProgress.value > 0f)
                scope.launch {
                    delay(SonoraMotion.PUSH_MILLIS + 120L)
                    if (backSwipe == target && stack.lastOrNull() != target) {
                        backSwipe = null
                        backProgress.snapTo(0f)
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                scope.launch {
                    backProgress.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 500f))
                    if (backSwipe == target) backSwipe = null
                }
                throw cancelled
            }
        }

        if (libraryAlbums == null) {
            when (library) {
                LibraryState.Loading -> com.sonora.browse.LibraryLoadingScreen()
                LibraryState.NeedsPermission -> LibraryGateScreen(
                    onAllowAccess = {
                        if (deniedForGood) {
                            val intent = android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", appContext.packageName, null),
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            appContext.startActivity(intent)
                        } else {
                            permissionLauncher.launch(audioLibraryPermission())
                        }
                    },
                    onTryDemo = { library = LibraryState.Demo(MockLibrary.albums) },
                    deniedForGood = deniedForGood,
                )
                LibraryState.Empty -> EmptyLibraryScreen(
                    onRescan = { scope.launch { refreshLibrary() } },
                    onTryDemo = { library = LibraryState.Demo(MockLibrary.albums) },
                )
                else -> Unit // Ready/Demo carry albums; unreachable here.
            }
        } else {
            /**
             * [forPlayer]: the player shows the live queue, which may have
             * been edited away from the library album of the same id.
             */
            fun resolveAlbum(id: String, forPlayer: Boolean = false): Album {
                if (forPlayer) session?.album?.takeIf { it.id == id }?.let { return it }
                libraryAlbums.firstOrNull { it.id == id }?.let { return it }
                session?.album?.takeIf { it.id == id }?.let { return it }
                resumedVirtual?.takeIf { it.id == id }?.let { return it }
                if (QueueIds.isQueue(id)) {
                    rebuildQueue(
                        id, libraryAlbums, LikedStore.liked,
                        PlaylistsStore.lists, PlayHistory.entries,
                    )?.let { return it }
                }
                return libraryAlbums.first()
            }
            val exitDemo: (() -> Unit)? = if (isDemo) {
                { scope.launch { refreshLibrary() } }
            } else {
                null
            }
            SonoraGestureLayer(
                enabled = gestureConfig.enabled && !assistiveTouch && !liquidOpen,
                context = gestureContext,
                onAction = { action ->
                    when (action) {
                        GestureAction.OPEN_LIQUID -> liquidOpen = true
                        GestureAction.OPEN_STUDIO -> studioOpen = true
                        GestureAction.CLOSE_STUDIO -> studioOpen = false
                        GestureAction.NONE -> Unit
                    }
                },
            ) {
                // One ambient cover backdrop behind the browsing tabs, from
                // what is playing (or last played), so the whole app shares
                // the player's glass instead of flat black panels.
                val shellArt = session?.let { rememberQueueArtAlbum(it.album, it.trackIndex, libraryAlbums) }
                    ?: remember(PlayHistory.entries, libraryAlbums) {
                        PlayHistory.entries.firstOrNull()
                            ?.let { LibraryIndex.of(libraryAlbums).entryFor(it)?.album }
                            ?: libraryAlbums.first()
                    }
                val shellAccent = rememberAlbumAccent(shellArt)
                // Screens draw edge to edge under floating glass bars: the
                // backdrop and screens are the blur source, the bars blur
                // whatever scrolls beneath them.
                val hazeState = remember { HazeState() }
                val showChrome = current !is Destination.NowPlaying
                var chromeCollapsed by remember { mutableStateOf(false) }
                LaunchedEffect(current) { chromeCollapsed = false }
                val collapseOnScroll = remember {
                    object : NestedScrollConnection {
                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (consumed.y < -6f) chromeCollapsed = true else if (consumed.y > 6f) chromeCollapsed = false
                            return Offset.Zero
                        }
                    }
                }
                val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val chromeWide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp >= ChromeWideWidth
                val chromeInset = if (showChrome) chromeHeight(session != null, chromeWide) + navBottom else 0.dp
                val topFadeHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 16.dp
                val rootTab = when (stack.first()) {
                    Destination.Browse -> HomeTab.LIBRARY
                    Destination.Liked -> HomeTab.LIKED
                    else -> HomeTab.HOME
                }
                Box(Modifier.fillMaxSize().background(colors.obsidian)) {
                  CompositionLocalProvider(
                      LocalGlassTint provides shellAccent,
                      LocalHazeState provides hazeState,
                      LocalChromeInset provides chromeInset,
                      LocalNowPlaying provides (session ?: PlaybackOrchestrator.state),
                  ) {
                    SharedTransitionLayout(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize()) {
                          Box(
                              Modifier
                                  .fillMaxSize()
                                  .haze(hazeState)
                                  .nestedScroll(collapseOnScroll),
                          ) {
                            ArtBackdrop(
                                album = shellArt,
                                accent = shellAccent,
                                ambient = true,
                                energy = rememberMusicEnergy(session?.isPlaying == true),
                            )
                            AnimatedContent(
                        targetState = current,
                        transitionSpec = {
                            navTransition(initialState, targetState, navForward, predictivePop)
                        },
                        label = "sonora-nav",
                        modifier = Modifier.fillMaxSize(),
                    ) { destination ->
                      saveableStates.SaveableStateProvider(
                          routeOf(destination),
                      ) {
                       Box(
                           Modifier
                               .fillMaxSize()
                               // Tab pages melt into the backdrop under the
                               // status bar instead of scrolling hard into it.
                               // Art pages keep their hero up to the edge.
                               .then(if (destination.isTab) Modifier.topFade(topFadeHeight) else Modifier)
                               .graphicsLayer {
                                   val p = if (destination == backSwipe) backProgress.value else 0f
                                   if (p > 0f) {
                                       if (destination is Destination.NowPlaying) {
                                           // The player is a sheet: it sinks rather than leans.
                                           translationY = size.height * 0.05f * p
                                           scaleX = 1f - 0.08f * p
                                           scaleY = 1f - 0.08f * p
                                           transformOrigin = TransformOrigin(0.5f, 0f)
                                       } else {
                                           translationX = size.width * 0.04f * p * (if (backFromLeft) 1f else -1f)
                                           scaleX = 1f - 0.1f * p
                                           scaleY = 1f - 0.1f * p
                                       }
                                       shape = RoundedCornerShape((32f * p).dp)
                                       clip = true
                                   }
                               },
                       ) {
                        CompositionLocalProvider(
                            LocalSharedScope provides this@SharedTransitionLayout,
                            LocalNavScope provides this@AnimatedContent,
                            LocalSharedArtEnabled provides !predictivePop,
                        ) {
                        when (destination) {
                            Destination.Home -> HomeScreen(
                                albums = libraryAlbums,
                                session = session,
                                snapshot = snapshot,
                                demo = isDemo,
                                onExitDemo = exitDemo,
                                onResumeSnapshot = ::resumeSnapshot,
                                onPlayQueue = ::playQueue,
                                onOpenLiked = { selectTab(HomeTab.LIKED) },
                                onOpenLibrary = { selectTab(HomeTab.LIBRARY) },
                                onOpenAlbum = { push(Destination.Detail(it.id)) },
                                onOpenSettings = { settingsOpen = true },
                                onOpenArtist = { push(Destination.ArtistPage(it)) },
                                onOpenYear = { yearOpen = true },
                            )
                            Destination.Browse -> BrowseScreen(
                                albums = libraryAlbums,
                                onOpenAlbum = { push(Destination.Detail(it.id)) },
                                demo = isDemo,
                                onExitDemo = exitDemo,
                                isRefreshing = refreshing,
                                onRefresh = ::rescan,
                                onPlaySong = { entry, context ->
                                    playQueue(entry, context, QueueSpecs.all(context.size))
                                },
                                onShuffleSongs = { context ->
                                    playQueue(context.first(), context, QueueSpecs.all(context.size), shuffle = true)
                                },
                                onOpenArtist = { push(Destination.ArtistPage(it)) },
                                onOpenPlaylist = { push(Destination.PlaylistPage(it)) },
                                onOpenFavoriteParts = { push(Destination.FavoriteParts) },
                                onOpenSmart = { push(Destination.SmartPage(it)) },
                                onPlayFolder = { entry, context, spec, shuffle -> playQueue(entry, context, spec, shuffle = shuffle) },
                                session = session,
                                onOpenSettings = { settingsOpen = true },
                                searchRequest = searchRequest,
                            )
                            Destination.Liked -> {
                                LikedScreen(
                                    albums = libraryAlbums,
                                    onPlayQueue = { entry, context ->
                                        playQueue(entry, context, QueueSpecs.liked(context.size))
                                    },
                                    onShuffle = { context ->
                                        playQueue(context.first(), context, QueueSpecs.liked(context.size), shuffle = true)
                                    },
                                    session = session,
                                    onOpenLibrary = { selectTab(HomeTab.LIBRARY) },
                                    onOpenAlbum = { push(Destination.Detail(it.id)) },
                                    onOpenArtist = { push(Destination.ArtistPage(it)) },
                                )
                            }
                            is Destination.ArtistPage -> {
                                val entry = LibraryIndex.of(libraryAlbums).artistByName[destination.name]
                                if (entry == null) {
                                    LaunchedEffect(destination.name) { pop() }
                                } else {
                                    val spec = QueueSpecs.artist(entry.name, entry.songCount)
                                    ArtistDetailScreen(
                                        entry = entry,
                                        onBack = ::pop,
                                        onPlayAll = { playQueue(it.first(), it, spec) },
                                        onShuffle = { playQueue(it.first(), it, spec, shuffle = true) },
                                        onPlaySong = { song, context -> playQueue(song, context, spec) },
                                        session = session,
                                        onOpenAlbum = { push(Destination.Detail(it.id)) },
                                    )
                                }
                            }
                            is Destination.SmartPage -> {
                                val smart = com.sonora.nowplaying.SmartPlaylistsStore.lists.firstOrNull { it.id == destination.id }
                                if (smart == null) {
                                    LaunchedEffect(destination.id) { pop() }
                                } else {
                                    var editingSmart by remember(smart.id) { mutableStateOf(false) }
                                    var smartMenu by remember(smart.id) { mutableStateOf<LikedEntry?>(null) }
                                    com.sonora.browse.SmartPlaylistScreen(
                                        playlist = smart,
                                        albums = libraryAlbums,
                                        onBack = ::pop,
                                        onPlay = { entry, songs, shuffle ->
                                            playQueue(entry, songs, QueueSpecs.smart(smart.id, smart.name, songs.size), shuffle = shuffle)
                                        },
                                        onMore = { smartMenu = it },
                                        onEdit = { editingSmart = true },
                                        onDelete = {
                                            com.sonora.nowplaying.SmartPlaylistsStore.delete(smart.id)
                                            pop()
                                        },
                                        session = session,
                                    )
                                    if (editingSmart) {
                                        com.sonora.components.GlassSheet(onDismiss = { editingSmart = false }, expanded = true) {
                                            com.sonora.browse.SmartPlaylistEditor(smart, libraryAlbums) { editingSmart = false }
                                        }
                                    }
                                    smartMenu?.let { entry ->
                                        com.sonora.browse.SongMenuSheet(
                                            entry = entry,
                                            onDismiss = { smartMenu = null },
                                            onOpenAlbum = { push(Destination.Detail(it.id)) },
                                            onOpenArtist = { push(Destination.ArtistPage(it)) },
                                        )
                                    }
                                }
                            }
                            Destination.FavoriteParts -> {
                                FavoritePartsScreen(
                                    albums = libraryAlbums,
                                    onBack = ::pop,
                                    onPlayParts = { parts, start ->
                                        val id = if (parts.size == 1) {
                                            com.sonora.nowplaying.FavoriteParts.queueOne(parts[0].id)
                                        } else {
                                            com.sonora.nowplaying.FavoriteParts.QUEUE_ALL
                                        }
                                        val album = com.sonora.nowplaying.FavoriteParts.album(
                                            id,
                                            tr(R.string.favorite_parts),
                                            com.sonora.nowplaying.FavoriteParts.resolve(parts, libraryAlbums),
                                        )
                                        if (album != null && album.isReal) {
                                            pauseOtherSource(startingReal = true)
                                            PlaybackOrchestrator.startAlbum(appContext, album, start)
                                            push(Destination.NowPlaying(album.id, start))
                                        }
                                    },
                                    onPlayMoment = { mark ->
                                        val entry = LibraryIndex.of(libraryAlbums).entryFor(mark.key)
                                        if (entry != null && entry.album.isReal) {
                                            pauseOtherSource(startingReal = true)
                                            PlaybackOrchestrator.startAlbum(appContext, entry.album, entry.trackIndex, positionMs = mark.startMs)
                                            push(Destination.NowPlaying(entry.album.id, entry.trackIndex))
                                        }
                                    },
                                )
                            }
                            is Destination.PlaylistPage -> {
                                val playlist = PlaylistsStore.lists.firstOrNull { it.id == destination.id }
                                if (playlist == null) {
                                    LaunchedEffect(destination.id) { pop() }
                                } else {
                                    val songs = LikedStore.resolveOrdered(playlist.keys, libraryAlbums)
                                    val spec = QueueSpecs.playlist(playlist.id, playlist.name, songs.size)
                                    PlaylistDetailScreen(
                                        playlist = playlist,
                                        albums = libraryAlbums,
                                        onBack = ::pop,
                                        onPlayAll = { playQueue(it.first(), it, spec) },
                                        onShuffle = { playQueue(it.first(), it, spec, shuffle = true) },
                                        onPlaySong = { song, context -> playQueue(song, context, spec) },
                                        onRemove = { PlaylistsStore.removeTrack(playlist.id, it) },
                                        onDelete = {
                                            PlaylistsStore.delete(playlist.id)
                                            pop()
                                        },
                                        session = session,
                                        onOpenAlbum = { push(Destination.Detail(it.id)) },
                                        onOpenArtist = { push(Destination.ArtistPage(it)) },
                                    )
                                }
                            }
                            is Destination.Detail -> {
                                val album = resolveAlbum(destination.albumId)
                                AlbumDetailScreen(
                                    album = album,
                                    session = session,
                                    onOpenArtist = { name ->
                                        if (LibraryIndex.of(libraryAlbums).artistByName[name] != null) {
                                            push(Destination.ArtistPage(name))
                                        }
                                    },
                                    onBack = { pop() },
                                    onPlayAlbum = { shuffle ->
                                        val start = if (shuffle) Random.nextInt(album.tracks.size) else 0
                                        if (album.isReal) {
                                            pauseOtherSource(startingReal = true)
                                            PlaybackOrchestrator.startAlbum(
                                                appContext, album, start, shuffle = shuffle,
                                            )
                                        } else {
                                            pauseOtherSource(startingReal = false)
                                        }
                                        push(Destination.NowPlaying(album.id, start))
                                    },
                                    onPlayTrack = { index ->
                                        if (album.isReal) {
                                            pauseOtherSource(startingReal = true)
                                            PlaybackOrchestrator.startAlbum(appContext, album, index)
                                        } else {
                                            pauseOtherSource(startingReal = false)
                                        }
                                        push(Destination.NowPlaying(album.id, index))
                                    },
                                    onResume = if (!album.isReal) null else { index, positionMs ->
                                        pauseOtherSource(startingReal = true)
                                        PlaybackOrchestrator.startAlbum(appContext, album, index, positionMs)
                                        push(Destination.NowPlaying(album.id, index))
                                    },
                                )
                            }
                            is Destination.NowPlaying -> {
                                val album = resolveAlbum(destination.albumId, forPlayer = true)
                                // The player always sits on its cover in the dark palette.
                                CompositionLocalProvider(LocalSonoraColors provides SonoraColors()) {
                                NowPlayingScreen(
                                    album = album,
                                    startTrackIndex = destination.startTrackIndex,
                                    autoplay = true,
                                    onBack = { pop() },
                                    onOpenLiquid = { liquidOpen = true },
                                    onOpenStudio = { studioOpen = true },
                                    onSession = { session = it },
                                    onOpenDriving = { drivingOpen = true },
                                    adoptSession = session,
                                    artistFor = { index ->
                                        queueArtAlbum(album, index, libraryAlbums).artist
                                    },
                                    artAlbumFor = { index ->
                                        queueArtAlbum(album, index, libraryAlbums)
                                    },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this@AnimatedContent,
                                )
                                }
                            }
                        }
                        }
                       }
                      }
                    }
                          }
                        // Shade under the floating bar: content sinks into
                        // dark as it scrolls beneath the glass. Below the
                        // chrome, outside the haze, so the glass stays clear.
                        val shadeAlpha by animateFloatAsState(
                            if (showChrome) 1f else 0f,
                            tween(SonoraMotion.SCREEN_MILLIS),
                            label = "bottom-shade",
                        )
                        val shade = if (colors.isLight) colors.abyss else Color.Black
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(chromeHeight(session != null, chromeWide) + navBottom + 56.dp)
                                .graphicsLayer { alpha = shadeAlpha }
                                .background(
                                    Brush.verticalGradient(
                                        0f to shade.copy(alpha = 0f),
                                        0.45f to shade.copy(alpha = if (colors.isLight) 0.45f else 0.38f),
                                        1f to shade.copy(alpha = if (colors.isLight) 0.85f else 0.82f),
                                    ),
                                ),
                        )
                        val miniSession = session
                        AnimatedVisibility(
                            visible = showChrome,
                            // The bar floats back up with a soft landing
                            // and ducks out quickly when the player opens.
                            enter = slideInVertically(
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = 420f,
                                    visibilityThreshold = androidx.compose.ui.unit.IntOffset.VisibilityThreshold,
                                ),
                                initialOffsetY = { it },
                            ) + fadeIn(tween(SonoraMotion.SCREEN_MILLIS)),
                            exit = slideOutVertically(
                                animationSpec = SonoraMotion.pageSpring(),
                                targetOffsetY = { it },
                            ) + fadeOut(tween(SonoraMotion.TAB_MILLIS)),
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            GlassChrome(
                                selected = rootTab,
                                onSelect = ::selectTab,
                                onSearch = ::openSearch,
                                collapsed = chromeCollapsed,
                                onExpand = { chromeCollapsed = false },
                                modifier = Modifier.navigationBarsPadding(),
                                mini = miniSession?.let { live ->
                                    { m ->
                                        MiniPlayer(
                                            session = live,
                                            artistLine = rememberQueueArtist(
                                                live.album, live.trackIndex, libraryAlbums,
                                            ),
                                            artAlbum = rememberQueueArtAlbum(
                                                live.album, live.trackIndex, libraryAlbums,
                                            ),
                                            onExpand = ::expandPlayer,
                                            modifier = m,
                                            sharedTransitionScope = this@SharedTransitionLayout,
                                            animatedVisibilityScope = this,
                                        )
                                    }
                                },
                            )
                        }
                        }
                    }
                  }
                    if (settingsOpen) {
                        SettingsSheet(
                            onDismiss = { settingsOpen = false },
                            onOpenStudio = { studioOpen = true },
                            onOpenSleep = { sleepOpen = true },
                            onRescan = if (isDemo) null else ::rescan,
                            onOpenDriving = {
                                if (session != null) {
                                    drivingOpen = true
                                } else {
                                    android.widget.Toast.makeText(appContext, tr(R.string.play_something_first), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            albums = if (isDemo) null else libraryAlbums,
                            onOpenTidy = { tidyOpen = true },
                        )
                    }
                    if (tidyOpen && !isDemo) {
                        com.sonora.settings.TidyUpSheet(libraryAlbums, onDismiss = { tidyOpen = false })
                    }
                    if (sleepOpen) {
                        AppSleepSheet(onDismiss = { sleepOpen = false })
                    }
                    if (studioOpen) {
                        val format by PlaybackHub.format.collectAsState()
                        AudioStudioScreen(
                            onClose = { studioOpen = false },
                            sourceLabel = if (isDemo) tr(R.string.demo_library) else tr(R.string.on_device_library),
                            formatLine = format?.displayLine,
                            album = shellArt,
                            accent = shellAccent,
                        )
                    }
                    if (yearOpen) {
                        val recap = remember(libraryAlbums) { com.sonora.home.currentRecap(libraryAlbums) }
                        if (recap == null) {
                            LaunchedEffect(Unit) { yearOpen = false }
                        } else {
                            com.sonora.home.YearScreen(
                                recap = recap,
                                onClose = { yearOpen = false },
                                onShare = { scope.launch { runCatching { com.sonora.home.YearCard.share(appContext, recap) } } },
                            )
                        }
                    }
                    val driving = session
                    if (drivingOpen && driving != null) {
                        com.sonora.driving.DrivingScreen(
                            state = driving,
                            artAlbum = rememberQueueArtAlbum(driving.album, driving.trackIndex, libraryAlbums),
                            artist = rememberQueueArtist(driving.album, driving.trackIndex, libraryAlbums),
                            onClose = { drivingOpen = false },
                        )
                    }
                    if (liquidOpen) {
                        LiquidOverlay(
                            session = session,
                            motionEnabled = !gestureConfig.reducedMotion,
                            onExit = { liquidOpen = false },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fades the content to transparent over the top [height]: an alpha mask,
 * not a colour, so whatever sits behind (the backdrop) shows through.
 */
private fun Modifier.topFade(height: androidx.compose.ui.unit.Dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = height.toPx().coerceAtMost(size.height)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                1f to Color.Black,
                startY = 0f,
                endY = h,
            ),
            size = androidx.compose.ui.geometry.Size(size.width, h),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }
