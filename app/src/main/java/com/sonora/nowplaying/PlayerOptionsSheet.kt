package com.sonora.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.QuickToggle
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.data.toMinSec
import com.sonora.i18n.trCount
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.List
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumArtwork
import com.sonora.liquid.LiquidConfigStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.ThemeStore
import com.sonora.i18n.tr
import com.sonora.R

/**
 * The player's "..." sheet: which song it is about, three quick toggles
 * (shuffle, repeat, sleep), then grouped actions in glass cards and the
 * file's format at the foot.
 */
@Composable
fun PlayerOptionsSheet(
    state: NowPlayingState,
    formatLine: String?,
    onOpenLiquid: () -> Unit,
    onOpenLiquidSettings: () -> Unit,
    onOpenPlus: () -> Unit = {},
    onShareTrack: () -> Unit = {},
    onOpenSleep: () -> Unit = {},
    onOpenSpeed: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onOpenDriving: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    modifier: Modifier = Modifier,
    artAlbum: Album = state.album,
    artist: String = state.track.artist ?: state.album.artist,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(artAlbum, ArtSize.THUMB)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(
                art = art,
                fallbackLetter = "",
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    state.track.title,
                    style = type.title.copy(fontWeight = FontWeight.Bold),
                    color = colors.ivory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "$artist · ${artAlbum.title}",
                    style = type.caption,
                    color = colors.ivoryDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickToggle(
                icon = Icons.Filled.Shuffle,
                label = tr(R.string.shuffle),
                // Off, then songs, then whole albums in a random order.
                state = when {
                    !state.shuffle -> tr(R.string.off)
                    state.shuffleAlbums -> tr(R.string.albums)
                    else -> tr(R.string.songs)
                },
                active = state.shuffle,
                onClick = {
                    when {
                        !state.shuffle -> state.setShuffleMode(on = true, byAlbum = false)
                        !state.shuffleAlbums -> state.setShuffleMode(on = true, byAlbum = true)
                        else -> state.setShuffleMode(on = false, byAlbum = false)
                    }
                },
            )
            QuickToggle(
                icon = if (state.repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                label = tr(R.string.repeat),
                state = when (state.repeatMode) {
                    RepeatMode.OFF -> tr(R.string.off)
                    RepeatMode.ALL -> tr(R.string.repeat_all)
                    RepeatMode.ONE -> tr(R.string.repeat_one_song)
                },
                active = state.repeatMode != RepeatMode.OFF,
                onClick = { state.cycleRepeat() },
            )
            QuickToggle(
                icon = Icons.Filled.Bedtime,
                label = tr(R.string.sleep),
                state = when {
                    SleepTimer.endOfAlbum -> tr(R.string.album_end)
                    SleepTimer.endOfSong -> tr(R.string.song_end)
                    SleepTimer.isActive -> SleepTimer.format(SleepTimer.remainingMs)
                    else -> tr(R.string.off)
                },
                active = SleepTimer.isActive,
                onClick = onOpenSleep,
            )
        }
        Spacer(Modifier.height(16.dp))
        SheetGroup {
            SheetRow(
                icon = Icons.Filled.DirectionsCar,
                title = tr(R.string.driving_mode),
                subtitle = tr(R.string.driving_mode_hint),
                onClick = onOpenDriving,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                title = tr(R.string.add_to_playlist),
                onClick = onOpenPlus,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Speed,
                title = tr(R.string.speed_and_pitch),
                subtitle = speedSummary(com.sonora.studio.AudioStudioStore.config),
                onClick = onOpenSpeed,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Tune,
                title = tr(R.string.audio_studio),
                subtitle = tr(R.string.audio_studio_hint),
                onClick = onOpenStudio,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Share,
                title = tr(R.string.share_track),
                subtitle = tr(R.string.share_track_hint),
                onClick = onShareTrack,
                trailing = { Chevron() },
            )
        }
        Spacer(Modifier.height(14.dp))
        BookmarkRows(state, onOpenBookmarks)
        Spacer(Modifier.height(14.dp))
        SheetGroup(title = tr(R.string.visuals)) {
            SheetRow(
                icon = Icons.Filled.WaterDrop,
                title = tr(R.string.liquid_visualizer),
                subtitle = LiquidConfigStore.config.mode.label,
                onClick = onOpenLiquid,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Settings,
                title = tr(R.string.visualizer_settings),
                onClick = onOpenLiquidSettings,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Palette,
                title = tr(R.string.appearance),
                subtitle = ThemeStore.mode.label,
                onClick = { ThemeStore.cycle() },
            )
        }
        if (formatLine != null) {
            Text(
                formatLine,
                style = type.mono,
                color = colors.ivoryFaint,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Chevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = LocalSonoraColors.current.ivoryFaint,
        modifier = Modifier.size(22.dp),
    )
}

/**
 * Bookmark the moment, mark a favorite part (start now, end on a second
 * visit), and the song's bookmarks. Times are read when tapped.
 */
@Composable
private fun BookmarkRows(state: NowPlayingState, onOpenBookmarks: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val key = LikedStore.keyFor(state.album, state.trackIndex)
    val marking = BookmarkStore.marking?.takeIf { it.first == key }
    val count = BookmarkStore.items.count { it.key == key }
    fun toast(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    SheetGroup(title = tr(R.string.bookmarks)) {
        SheetRow(
            icon = Icons.Filled.Bookmark,
            title = tr(R.string.bookmark_moment),
            subtitle = tr(R.string.at_time, state.positionMs.toMinSec()),
            onClick = {
                val mark = BookmarkStore.addMoment(key, state.positionMs)
                toast(tr(R.string.bookmark_saved, mark.startMs.toMinSec()))
            },
        )
        SheetDivider()
        if (marking == null) {
            SheetRow(
                icon = Icons.Filled.Star,
                title = tr(R.string.part_start),
                subtitle = tr(R.string.part_start_hint, state.positionMs.toMinSec()),
                onClick = {
                    BookmarkStore.startPart(key, state.positionMs)
                    toast(tr(R.string.part_started, state.positionMs.toMinSec()))
                },
            )
        } else {
            SheetRow(
                icon = Icons.Filled.Star,
                title = tr(R.string.part_end),
                subtitle = tr(R.string.time_range, marking.second.toMinSec(), state.positionMs.toMinSec()),
                onClick = {
                    val part = BookmarkStore.endPart(key, state.positionMs)
                    toast(part?.let { tr(R.string.part_saved, it.timeLabel()) } ?: tr(R.string.part_too_short))
                },
                trailing = {
                    androidx.compose.material3.TextButton(onClick = { BookmarkStore.cancelPart() }) {
                        Text(tr(R.string.cancel), color = LocalSonoraColors.current.ivoryDim)
                    }
                },
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.AutoMirrored.Filled.List,
            title = tr(R.string.song_bookmarks),
            subtitle = if (count > 0) trCount(R.plurals.bookmarks_n, count) else null,
            onClick = onOpenBookmarks,
            trailing = { Chevron() },
        )
    }
}
