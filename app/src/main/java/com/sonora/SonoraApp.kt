package com.sonora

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
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import com.sonora.browse.LibraryGateScreen
import com.sonora.browse.LikedScreen
import com.sonora.browse.PlaylistDetailScreen
import com.sonora.data.Album
import com.sonora.data.LibraryIndex
import com.sonora.data.LibraryLists
import com.sonora.data.MediaLibrary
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

private sealed interface Destination {
    data object Home : Destination
    data object Browse : Destination
    data object Liked : Destination
    data class Detail(val albumId: String) : Destination
    data class ArtistPage(val name: String) : Destination
    data class PlaylistPage(val id: String) : Destination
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
            is Destination.NowPlaying -> "nowplaying:${it.albumId}:${it.startTrackIndex}"
        }
    },
    restore = { route ->
        when {
            route == "home" -> Destination.Home
            route == "browse" || route == "shelf" -> Destination.Browse
            route == "liked" -> Destination.Liked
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

/**
 * Short, directional transitions: tabs cross-fade quickly, pushes slide
 * in slightly from the right (pops reverse it), and Now Playing rises
 * from below. Kept under 220ms so navigation never feels sluggish.
 */
private fun navTransition(
    from: Destination,
    to: Destination,
    forward: Boolean,
): ContentTransform {
    val fast = tween<Float>(SonoraMotion.TAB_MILLIS)
    return when {
        to is Destination.NowPlaying ->
            (slideInVertically(tween(SonoraMotion.PUSH_MILLIS, easing = SonoraMotion.EmphasisEasing)) { it / 10 } +
                fadeIn(tween(SonoraMotion.PUSH_MILLIS)))
                .togetherWith(fadeOut(tween(SonoraMotion.TAB_MILLIS)))
        from is Destination.NowPlaying ->
            fadeIn(tween(SonoraMotion.TAB_MILLIS))
                .togetherWith(
                    slideOutVertically(tween(SonoraMotion.PUSH_MILLIS)) { it / 10 } +
                        fadeOut(tween(SonoraMotion.PUSH_MILLIS)),
                )
        from.isTab && to.isTab -> fadeIn(fast).togetherWith(fadeOut(fast))
        else -> {
            val dir = if (forward) 1 else -1
            (slideInHorizontally(tween(SonoraMotion.PUSH_MILLIS, easing = SonoraMotion.EmphasisEasing)) { dir * it / 8 } +
                fadeIn(tween(SonoraMotion.PUSH_MILLIS)))
                .togetherWith(
                    slideOutHorizontally(tween(SonoraMotion.PUSH_MILLIS)) { -dir * it / 12 } +
                        fadeOut(tween(SonoraMotion.TAB_MILLIS)),
                )
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AppSleepSheet(onDismiss: () -> Unit) {
    val colors = LocalSonoraColors.current
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.charcoal,
        contentColor = colors.ivory,
    ) {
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
                    library = if (albums.isEmpty()) LibraryState.Empty else LibraryState.Ready(albums)
                } finally {
                    refreshing = false
                }
            }
        }

        val permissionLauncher =
            rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                scope.launch { refreshLibrary() }
            }

        var snapshot by remember { mutableStateOf<PlaybackSnapshot?>(null) }
        LaunchedEffect(Unit) {
            // Theme first so a dark-mode choice never flashes light; the
            // library scan then runs in parallel with the other prefs
            // instead of waiting for all of them.
            ThemeStore.replace(SonoraPrefs.loadTheme(appContext))
            launch { refreshLibrary() }
            AudioStudioStore.replace(SonoraPrefs.loadStudio(appContext))
            GestureConfigStore.replace(SonoraPrefs.loadGestures(appContext))
            LikedStore.replace(SonoraPrefs.loadLiked(appContext))
            PlayHistory.replace(SonoraPrefs.loadHistory(appContext))
            PlaylistsStore.replace(SonoraPrefs.loadPlaylists(appContext))
            SonoraPrefs.loadStats(appContext)?.let {
                ListeningStats.replace(it.plays, it.ms, it.artists, it.tracks, it.dayPlays)
            }
            snapshot = SonoraPrefs.loadSnapshot(appContext)
            launch { snapshotFlow { AudioStudioStore.config }.collect { SonoraPrefs.saveStudio(appContext, it) } }
            launch { snapshotFlow { GestureConfigStore.config }.collect { SonoraPrefs.saveGestures(appContext, it) } }
            launch { snapshotFlow { LikedStore.liked }.collect { SonoraPrefs.saveLiked(appContext, it) } }
            launch { snapshotFlow { PlayHistory.entries }.collect { SonoraPrefs.saveHistory(appContext, it) } }
            launch { snapshotFlow { PlaylistsStore.lists }.collect { SonoraPrefs.savePlaylists(appContext, it) } }
            launch { snapshotFlow { ThemeStore.mode }.collect { SonoraPrefs.saveTheme(appContext, it) } }
            launch { snapshotFlow { ListeningStats.totalPlays }.collect { SonoraPrefs.saveStats(appContext) } }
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

        var stack by rememberSaveable(stateSaver = StackSaver) {
            mutableStateOf<List<Destination>>(listOf(Destination.Home))
        }
        var liquidOpen by rememberSaveable { mutableStateOf(false) }
        var studioOpen by rememberSaveable { mutableStateOf(false) }
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        var sleepOpen by rememberSaveable { mutableStateOf(false) }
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
        // App-scoped demo clock plus history: the mini-player and Home
        // stay live after leaving Now Playing. Real sessions are driven
        // by the service engine instead.
        LaunchedEffect(session) {
            val active = session ?: return@LaunchedEffect
            fun note() {
                val key = LikedStore.keyFor(active.album, active.trackIndex)
                PlayHistory.record(key)
                val artist = LikedStore.resolveOrdered(listOf(key), libraryAlbums ?: emptyList())
                    .firstOrNull()?.album?.artist ?: active.album.artist
                ListeningStats.record(artist, key, active.track.durationMs)
            }
            note()
            var lastIndex = active.trackIndex
            if (!active.album.isReal) launch { active.ticker() }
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
            com.sonora.nowplaying.SleepTimer.run { session?.pause() }
        }
        val current = stack.last()
        // System bar glyphs follow the theme: dark icons on paper.
        val view = LocalView.current
        LaunchedEffect(colors.isLight) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = colors.isLight
                isAppearanceLightNavigationBars = colors.isLight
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
        fun push(destination: Destination) {
            navForward = true
            stack = stack + destination
        }
        fun pop() {
            if (stack.size > 1) {
                navForward = false
                val gone = stack.last()
                stack = stack.dropLast(1)
                if (gone !in stack && !gone.isTab) {
                    saveableStates.removeState(routeOf(gone))
                }
            }
        }
        fun selectTab(tab: HomeTab) {
            navForward = true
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
                Toast.makeText(appContext, "Skipped unplayable file: $title", Toast.LENGTH_SHORT).show()
            }
        }
        BackHandler(enabled = stack.size > 1) { pop() }

        if (libraryAlbums == null) {
            when (library) {
                LibraryState.Loading -> Box(Modifier.fillMaxSize().background(colors.obsidian))
                LibraryState.NeedsPermission -> LibraryGateScreen(
                    onAllowAccess = { permissionLauncher.launch(audioLibraryPermission()) },
                    onTryDemo = { library = LibraryState.Demo(MockLibrary.albums) },
                )
                LibraryState.Empty -> EmptyLibraryScreen(
                    onRescan = { scope.launch { refreshLibrary() } },
                    onTryDemo = { library = LibraryState.Demo(MockLibrary.albums) },
                )
                else -> Unit // Ready/Demo carry albums; unreachable here.
            }
        } else {
            fun resolveAlbum(id: String): Album {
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
                val chromeInset = if (showChrome) chromeHeight(session != null) + navBottom else 0.dp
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
                  ) {
                    SharedTransitionLayout(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize()) {
                          Box(
                              Modifier
                                  .fillMaxSize()
                                  .haze(hazeState)
                                  .nestedScroll(collapseOnScroll),
                          ) {
                            ArtBackdrop(album = shellArt, accent = shellAccent, ambient = true)
                            AnimatedContent(
                        targetState = current,
                        transitionSpec = {
                            navTransition(initialState, targetState, navForward)
                        },
                        label = "sonora-nav",
                        modifier = Modifier.fillMaxSize(),
                    ) { destination ->
                      saveableStates.SaveableStateProvider(
                          routeOf(destination),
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
                                onSearch = ::openSearch,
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
                                )
                            }
                            is Destination.NowPlaying -> {
                                val album = resolveAlbum(destination.albumId)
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
                                    adoptSession = session,
                                    artistFor = { index ->
                                        queueArtAlbum(album, index, libraryAlbums).artist
                                    },
                                    artAlbumFor = { index ->
                                        queueArtAlbum(album, index, libraryAlbums)
                                    },
                                    sharedTransitionScope = this@SharedTransitionLayout,
                                    animatedVisibilityScope = this,
                                )
                                }
                            }
                        }
                      }
                    }
                          }
                        val miniSession = session
                        AnimatedVisibility(
                            visible = showChrome,
                            enter = slideInVertically(
                                animationSpec = tween(SonoraMotion.SCREEN_MILLIS),
                                initialOffsetY = { it / 2 },
                            ) + fadeIn(tween(SonoraMotion.SCREEN_MILLIS)),
                            exit = slideOutVertically(
                                animationSpec = tween(SonoraMotion.SCREEN_MILLIS),
                                targetOffsetY = { it / 2 },
                            ) + fadeOut(tween(SonoraMotion.SCREEN_MILLIS)),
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
                        )
                    }
                    if (sleepOpen) {
                        AppSleepSheet(onDismiss = { sleepOpen = false })
                    }
                    if (studioOpen) {
                        val format by PlaybackHub.format.collectAsState()
                        AudioStudioScreen(
                            onClose = { studioOpen = false },
                            sourceLabel = if (isDemo) "Demo library" else "On-device library",
                            formatLine = format?.displayLine,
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
