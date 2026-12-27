package com.sonora.nowplaying

import androidx.compose.foundation.layout.widthIn
import com.sonora.components.rememberMusicEnergy
import com.sonora.components.likePop

import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.filled.MoreHoriz
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.sonora.theme.calmMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.border
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sonora.components.ArtBackdrop
import com.sonora.components.CoverArt
import com.sonora.components.GlassCircleButton
import com.sonora.components.GlassSheet
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumArtwork
import com.sonora.data.rememberBackdropArtwork
import com.sonora.data.toMinSec
import com.sonora.liquid.LiquidSettingsSheet
import com.sonora.playback.PlaybackHub
import com.sonora.playback.PlaybackOrchestrator
import com.sonora.playback.ServiceEngine
import com.sonora.playback.TrackFormat
import com.sonora.studio.AudioStudioStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import com.sonora.theme.frost
import com.sonora.theme.rememberSonoraScale
import com.sonora.theme.scaled
import com.sonora.theme.rememberMotionEnabled
import com.sonora.i18n.tr
import com.sonora.R

private val ArtShape = RoundedCornerShape(28.dp)

private data class Persisted(
    val track: Int,
    val position: Long,
    val playing: Boolean,
    val shuffle: Boolean,
    val repeat: RepeatMode,
)

/**
 * Now Playing in the Obsidian glass voice: the artwork washes a blurred
 * full-bleed backdrop, transport sits on frosted-glass circles, and the
 * play control is one solid white disc. Shuffle/repeat live in the
 * options sheet, the queue lists the album, and the heart/add pair
 * share the persisted liked-songs state. Real albums play through the
 * M6 background service via the app-scoped orchestrator, so
 * notification and lock-screen stay in sync; demo albums simulate
 * playback with a screen-local state ticker.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    album: Album,
    startTrackIndex: Int,
    autoplay: Boolean,
    onBack: () -> Unit,
    onOpenLiquid: () -> Unit,
    onOpenStudio: () -> Unit,
    onSession: (NowPlayingState) -> Unit,
    onOpenDriving: () -> Unit = {},
    modifier: Modifier = Modifier,
    /**
     * Live app-scoped session to adopt (mini-player expand). For demo
     * albums with a matching session the position is kept and no
     * restore runs; otherwise a fresh local state starts the visit.
     */
    adoptSession: NowPlayingState? = null,
    /** Canonical artist per track; virtual queues resolve the library. */
    artistFor: (Int) -> String = { album.artist },
    /** Origin album per track; artwork, backdrop and tint follow it. */
    artAlbumFor: (Int) -> Album = { album },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current

    var persistedTrack by rememberSaveable(album.id, startTrackIndex) { mutableIntStateOf(startTrackIndex) }
    var persistedPosition by rememberSaveable(album.id, startTrackIndex) { mutableLongStateOf(0L) }
    var persistedPlaying by rememberSaveable(album.id, startTrackIndex) { mutableStateOf(autoplay) }
    var persistedShuffle by rememberSaveable(album.id, startTrackIndex) { mutableStateOf(false) }
    var persistedRepeat by rememberSaveable(album.id, startTrackIndex) { mutableStateOf(RepeatMode.OFF) }

    // Real playback joins the orchestrator session (started from Detail,
    // or here after process death); demo keeps screen-local ticker state.
    LaunchedEffect(album.id) {
        if (album.isReal && PlaybackOrchestrator.state?.album?.id != album.id) {
            PlaybackOrchestrator.startAlbum(
                context = context,
                album = album,
                startIndex = persistedTrack,
                positionMs = persistedPosition,
                playing = persistedPlaying,
                shuffle = persistedShuffle,
            )
        }
    }
    val localState = remember(album.id, startTrackIndex) { NowPlayingState(album, startTrackIndex) }
    val orchestrated = PlaybackOrchestrator.state
    val adopted = adoptSession?.takeIf { !album.isReal && it.album.id == album.id }
    val state = if (album.isReal && orchestrated?.album?.id == album.id) {
        orchestrated
    } else {
        adopted ?: localState
    }
    val artAlbum = remember(album.id, state.trackIndex) { artAlbumFor(state.trackIndex) }
    val glassTint = rememberAlbumAccent(artAlbum)
    val engine = remember(album.id) { if (album.isReal) ServiceEngine.get(context) else null }
    // Service stopped alone (swiped away while paused) across a relaunch:
    // restart the session where it stood instead of commanding a ghost.
    val connected = if (engine != null) engine.connected.collectAsState().value else true
    val hadConnection = if (engine != null) engine.hadConnection.collectAsState().value else false
    LaunchedEffect(connected, hadConnection) {
        val current = PlaybackOrchestrator.state
        if (album.isReal && current?.album?.id == album.id && hadConnection && !connected) {
            PlaybackOrchestrator.startAlbum(
                context = context,
                album = album,
                startIndex = current.trackIndex,
                positionMs = current.positionMs,
                playing = current.isPlaying,
                shuffle = current.shuffle,
            )
        }
    }

    LaunchedEffect(state) {
        onSession(state)
        // Fresh demo visits restore the persisted slot; an adopted live
        // session keeps its clock. The demo ticker runs app-scoped so
        // playback survives navigation to the mini-player.
        if (!album.isReal && state === localState) {
            state.restore(
                persistedTrack, persistedPosition, persistedPlaying,
                persistedShuffle, persistedRepeat,
            )
        }
    }
    // Mirrors the session into saved state without reading the clock in
    // composition: a 10 Hz position read here used to recompose the
    // entire player on every tick.
    LaunchedEffect(state) {
        snapshotFlow {
            Persisted(state.trackIndex, state.positionMs, state.isPlaying, state.shuffle, state.repeatMode)
        }.collect {
            persistedTrack = it.track
            persistedPosition = it.position
            persistedPlaying = it.playing
            persistedShuffle = it.shuffle
            persistedRepeat = it.repeat
        }
    }
    // Queue strategy follows shuffle and gapless; startAlbum owns the
    // initial queue, so the first run only records what was applied.
    val studioConfig = AudioStudioStore.config
    val singleQueue = state.shuffle || !studioConfig.gapless
    var appliedSingleQueue by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(singleQueue) {
        if (appliedSingleQueue == null) {
            appliedSingleQueue = singleQueue
        } else if (appliedSingleQueue != singleQueue) {
            appliedSingleQueue = singleQueue
            // The live queue, edits included, not the album as opened.
            val queue = state.album
            engine?.sendQueue(
                queue.tracks.mapNotNull { it.uri },
                queue.tracks.map { it.title },
                queue.tracks.map { it.artist ?: queue.artist },
                state.trackIndex,
                singleQueue,
                state.positionMs,
            )
        }
    }
    LaunchedEffect(state.repeatMode) {
        engine?.sendRepeatOne(state.repeatMode == RepeatMode.ONE)
    }
    // The full Studio snapshot rides to the service, which applies EQ,
    // preamp, ReplayGain and crossfade on its players.
    LaunchedEffect(studioConfig) {
        engine?.sendStudio(studioConfig)
    }
    // Background controls need the notification runtime permission.
    val notifPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(album.id) {
        if (album.isReal && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var liquidSheetOpen by rememberSaveable { mutableStateOf(false) }
    var queueOpen by rememberSaveable { mutableStateOf(false) }
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    var plusOpen by rememberSaveable { mutableStateOf(false) }
    var sleepOpen by rememberSaveable { mutableStateOf(false) }
    var speedOpen by rememberSaveable { mutableStateOf(false) }
    var bookmarksOpen by rememberSaveable { mutableStateOf(false) }
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    val format by PlaybackHub.format.collectAsState()
    val likedKey = remember(state.album, state.trackIndex) {
        LikedStore.keyFor(state.album, state.trackIndex)
    }
    val liked = LikedStore.isLiked(likedKey)

    fun playQueueIndex(index: Int) {
        queueOpen = false
        if (album.isReal) {
            PlaybackOrchestrator.startAlbum(
                context, state.album, index, playing = true, shuffle = state.shuffle,
            )
        } else {
            state.playTrack(index)
        }
    }

    fun shareTrack() {
        val uri = state.track.uri ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, "${state.track.title} — ${state.album.artist}")
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    val coverSwipe = rememberCoverSwipe(
        trackIndex = state.trackIndex,
        canNext = { state.previewNext() != null },
        prevChangesTrack = { state.prevChangesTrack() },
        onNext = { state.next() },
        onPrev = { state.prev() },
    )

    // Drag down anywhere to put the player away, like a card.
    val dismissDrag = remember { Animatable(0f) }
    val dragScope = rememberCoroutineScope()
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                // Pulled down, the player becomes a card: it shrinks a
                // touch and rounds its corners as it follows the finger.
                val drag = dismissDrag.value
                translationY = drag
                val p = (drag / size.height).coerceIn(0f, 1f)
                val s = 1f - 0.10f * p
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0.5f, 0f)
                if (drag > 0f) {
                    shape = RoundedCornerShape((p * 6f).coerceAtMost(1f) * 36.dp.toPx())
                    clip = true
                }
            }
            .pointerInput(Unit) {
                val threshold = 140.dp.toPx()
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dismissDrag.value > threshold) {
                            onBack()
                        } else {
                            dragScope.launch { dismissDrag.animateTo(0f, spring(dampingRatio = 0.8f)) }
                        }
                    },
                    onDragCancel = { dragScope.launch { dismissDrag.animateTo(0f) } },
                ) { change, dy ->
                    change.consume()
                    dragScope.launch { dismissDrag.snapTo((dismissDrag.value + dy).coerceAtLeast(0f)) }
                }
            }
            .semantics { contentDescription = tr(R.string.now_playing) },
    ) {
        ArtBackdrop(
            album = artAlbum,
            accent = glassTint,
            vivid = true,
            energy = rememberMusicEnergy(state.isPlaying),
        )
        val controls: @Composable (Modifier) -> Unit = { m ->
            PlayerControls(
                state = state,
                format = format,
                liked = liked,
                demo = !album.isReal,
                artistFor = artistFor,
                onToggleLike = { LikedStore.toggle(likedKey) },
                onOpenOptions = { optionsOpen = true },
                onOpenLiquid = onOpenLiquid,
                onOpenQueue = { queueOpen = true },
                onOpenLyrics = { lyricsOpen = true },
                modifier = m,
            )
        }
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ObsidianArtwork(
                        album = artAlbum,
                        onOpenLiquid = onOpenLiquid,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f)
                            .then(coverSwipe),
                        glow = glassTint,
                        playing = state.isPlaying,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                    )
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .navigationBarsPadding()
                        .padding(end = 28.dp, top = 8.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    controls(Modifier)
                }
            }
        } else {
            // The cover runs edge to edge from the top and melts into its
            // own blur; the controls sit on the lower half over a scrim.
            val heroHeight = minOf(maxWidth * 1.2f, maxHeight * 0.64f)
            PlayerHero(
                album = artAlbum,
                onOpenLiquid = onOpenLiquid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .then(coverSwipe),
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.30f to Color.Transparent,
                            0.62f to Color.Black.copy(alpha = 0.18f),
                            1f to Color.Black.copy(alpha = 0.40f),
                        ),
                    ),
            )
            controls(
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .widthIn(max = 640.dp)
                    .padding(start = 28.dp, end = 28.dp, bottom = 6.dp),
            )
        }
        PlayerGrabber(
            onBack = onBack,
            onOpenSleep = { sleepOpen = true },
            // Landscape: centred over the cover so it stays clear of the title.
            modifier = if (maxWidth > maxHeight) {
                Modifier.align(Alignment.TopStart).fillMaxWidth(0.5f)
            } else {
                Modifier.align(Alignment.TopCenter)
            },
        )
        if (queueOpen) {
            GlassSheet(tint = glassTint, onDismiss = { queueOpen = false }) {
                QueueSheet(
                    state = state,
                    onPlayTrack = ::playQueueIndex,
                    artistFor = artistFor,
                )
            }
        }
        if (optionsOpen) {
            GlassSheet(tint = glassTint, onDismiss = { optionsOpen = false }) {
                PlayerOptionsSheet(
                    state = state,
                    formatLine = format?.displayLine,
                    artAlbum = artAlbum,
                    artist = artistFor(state.trackIndex),
                    onOpenLiquid = {
                        optionsOpen = false
                        onOpenLiquid()
                    },
                    onOpenLiquidSettings = {
                        optionsOpen = false
                        liquidSheetOpen = true
                    },
                    onOpenPlus = {
                        optionsOpen = false
                        plusOpen = true
                    },
                    onShareTrack = ::shareTrack,
                    onOpenSleep = {
                        optionsOpen = false
                        sleepOpen = true
                    },
                    onOpenSpeed = {
                        optionsOpen = false
                        speedOpen = true
                    },
                    onOpenStudio = {
                        optionsOpen = false
                        onOpenStudio()
                    },
                    onOpenDriving = {
                        optionsOpen = false
                        onOpenDriving()
                    },
                    onOpenBookmarks = {
                        optionsOpen = false
                        bookmarksOpen = true
                    },
                )
            }
        }
        if (plusOpen) {
            GlassSheet(tint = glassTint, onDismiss = { plusOpen = false }) {
                PlusSheet(
                    trackKey = likedKey,
                    isLiked = liked,
                    onToggleLike = { LikedStore.toggle(likedKey) },
                )
            }
        }
        if (speedOpen) {
            GlassSheet(tint = glassTint, onDismiss = { speedOpen = false }) {
                SpeedSheet()
            }
        }
        if (bookmarksOpen) {
            GlassSheet(tint = glassTint, onDismiss = { bookmarksOpen = false }) {
                SongBookmarksSheet(
                    key = LikedStore.keyFor(state.album, state.trackIndex),
                    onSeek = {
                        state.seekTo(it)
                        if (!state.isPlaying) state.play()
                        bookmarksOpen = false
                    },
                )
            }
        }
        if (sleepOpen) {
            GlassSheet(tint = glassTint, onDismiss = { sleepOpen = false }) {
                SleepSheet(onDone = { sleepOpen = false })
            }
        }
        if (liquidSheetOpen) {
            GlassSheet(tint = glassTint, onDismiss = { liquidSheetOpen = false }) {
                LiquidSettingsSheet()
            }
        }
        if (lyricsOpen) {
            LyricsView(
                album = state.album,
                trackIndex = state.trackIndex,
                artAlbum = artAlbum,
                artist = artistFor(state.trackIndex),
                accent = glassTint,
                positionMs = { state.positionMs },
                isPlaying = { state.isPlaying },
                onSeek = { state.seekTo(it) },
                onDismiss = { lyricsOpen = false },
            )
        }
    }
}

/** Countdown chip shown under the title while a sleep timer runs. */
@Composable
private fun SleepPill(onClick: () -> Unit, tint: Color?, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val remaining = when {
        SleepTimer.endOfSong -> tr(R.string.end_of_song)
        SleepTimer.endOfAlbum -> tr(R.string.end_of_album)
        else -> SleepTimer.format(SleepTimer.remainingMs)
    }
    Row(
        modifier
            .heightIn(min = 28.dp)
            .clip(CircleShape)
            .background((tint ?: colors.content).copy(alpha = 0.22f))
            .clickable(role = Role.Button, onClickLabel = tr(R.string.change_sleep_timer)) { tick(); onClick() }
            .semantics {
                contentDescription = when {
                    SleepTimer.endOfSong -> tr(R.string.sleep_cd_song)
                    SleepTimer.endOfAlbum -> tr(R.string.sleep_cd_album)
                    else -> tr(R.string.sleep_cd_left, remaining)
                }
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Bedtime,
            contentDescription = null,
            tint = colors.content,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            remaining,
            style = type.caption.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = colors.content,
        )
    }
}

/**
 * Frosted-glass circle. The backdrop behind it is pre-blurred artwork,
 * which is what makes the translucent fill read as liquid glass.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ObsidianArtwork(
    album: Album,
    onOpenLiquid: () -> Unit,
    modifier: Modifier = Modifier,
    glow: Color? = null,
    playing: Boolean = true,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
    // The cover settles back slightly while paused and springs forward on
    // play, like a record being set down; the shadow scales with it.
    val restScale by animateFloatAsState(
        targetValue = if (playing) 1f else 0.93f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
        label = "art-rest",
    )
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "now-playing-art"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }
    Box(
        heroModifier
            .then(modifier)
            .graphicsLayer {
                scaleX = restScale
                scaleY = restScale
            }
            .shadow(
                if (glow != null) 24.dp else 12.dp,
                ArtShape,
                ambientColor = glow ?: Color.Black,
                spotColor = glow ?: Color.Black,
            )
            .clip(ArtShape)
            .coverLongPress(onOpenLiquid),
        contentAlignment = Alignment.Center,
    ) {
        // One layer: the old three-card stack with an offscreen alpha
        // mask cost three crossfades and a saveLayer every frame.
        Crossfade(targetState = art, animationSpec = tween(320), label = "hero-art") { current ->
            CoverArt(
                art = current,
                fallbackLetter = album.title.firstOrNull()?.uppercase() ?: "",
                contentDescription = tr(R.string.cover_art_for, album.title),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Edge-to-edge cover for the portrait player: cropped to fill the
 * width and faded out at the bottom into the blurred copy beneath it.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun PlayerHero(
    album: Album,
    onOpenLiquid: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
    val heroModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "now-playing-art"),
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }
    Box(
        heroModifier
            .then(modifier)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0.52f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
            .coverLongPress(onOpenLiquid),
    ) {
        Crossfade(targetState = art, animationSpec = tween(320), label = "hero-art") { current ->
            CoverArt(
                art = current,
                fallbackLetter = album.title.firstOrNull()?.uppercase() ?: "",
                contentDescription = tr(R.string.cover_art_for, album.title),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * The cover opens the visualizer on long-press only: a stray tap while
 * swiping between songs no longer throws you into a full-screen show.
 * TalkBack offers it as the long-press action.
 */
private fun Modifier.coverLongPress(onOpenLiquid: () -> Unit): Modifier = this
    .pointerInput(onOpenLiquid) {
        detectTapGestures(onLongPress = { onOpenLiquid() })
    }
    .semantics {
        onLongClick(label = tr(R.string.open_liquid)) { onOpenLiquid(); true }
    }

/** Grab handle at the top (tap to close) and the sleep countdown under it. */
@Composable
private fun PlayerGrabber(onBack: () -> Unit, onOpenSleep: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .statusBarsPadding()
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width = 72.dp, height = 28.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = tr(R.string.close_player), onClick = onBack)
                .semantics { contentDescription = tr(R.string.close_player) },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 40.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.6f)),
            )
        }
        if (SleepTimer.isActive) {
            Spacer(Modifier.height(4.dp))
            SleepPill(onClick = onOpenSleep, tint = null)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerControls(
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
