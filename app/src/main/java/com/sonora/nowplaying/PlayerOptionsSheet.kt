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
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumArtwork
import com.sonora.liquid.LiquidConfigStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.ThemeStore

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
                label = "Shuffle",
                // Off, then songs, then whole albums in a random order.
                state = when {
                    !state.shuffle -> "Off"
                    state.shuffleAlbums -> "Albums"
                    else -> "Songs"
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
                label = "Repeat",
                state = when (state.repeatMode) {
                    RepeatMode.OFF -> "Off"
                    RepeatMode.ALL -> "All"
                    RepeatMode.ONE -> "One song"
                },
                active = state.repeatMode != RepeatMode.OFF,
                onClick = { state.cycleRepeat() },
            )
            QuickToggle(
                icon = Icons.Filled.Bedtime,
                label = "Sleep",
                state = when {
                    SleepTimer.endOfAlbum -> "Album end"
                    SleepTimer.endOfSong -> "Song end"
                    SleepTimer.isActive -> SleepTimer.format(SleepTimer.remainingMs)
                    else -> "Off"
                },
                active = SleepTimer.isActive,
                onClick = onOpenSleep,
            )
        }
        Spacer(Modifier.height(16.dp))
        SheetGroup {
            SheetRow(
                icon = Icons.Filled.DirectionsCar,
                title = "Driving mode",
                subtitle = "Big buttons, swipe to skip",
                onClick = onOpenDriving,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                title = "Add to playlist",
                onClick = onOpenPlus,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Speed,
                title = "Speed and pitch",
                subtitle = speedSummary(com.sonora.studio.AudioStudioStore.config),
                onClick = onOpenSpeed,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Tune,
                title = "Audio Studio",
                subtitle = "Equalizer, ReplayGain, crossfade",
                onClick = onOpenStudio,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Share,
                title = "Share track",
                subtitle = "Send the file to another app",
                onClick = onShareTrack,
                trailing = { Chevron() },
            )
        }
        Spacer(Modifier.height(14.dp))
        SheetGroup(title = "Visuals") {
            SheetRow(
                icon = Icons.Filled.WaterDrop,
                title = "Liquid visualizer",
                subtitle = LiquidConfigStore.config.mode.label,
                onClick = onOpenLiquid,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Settings,
                title = "Visualizer settings",
                onClick = onOpenLiquidSettings,
                trailing = { Chevron() },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Palette,
                title = "Appearance",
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
