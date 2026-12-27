package com.sonora.nowplaying

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sonora.components.GlassPills
import com.sonora.components.GlassSwitch
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.components.rememberTapTick
import com.sonora.data.SonoraPrefs
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import kotlinx.coroutines.launch

/**
 * Sleep timer picker: preset lengths as glass pills, "end of this song",
 * the fade-out switch and, while a timer runs, a way to turn it off.
 * Picking a stop point starts [SleepTimer] and closes through [onDone].
 */
@Composable
fun SleepSheet(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("Sleep timer", style = type.headline, color = colors.ivory)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    SleepTimer.endOfSong -> "Music stops when this song ends."
                    SleepTimer.endOfAlbum -> "Music stops when this album ends."
                    SleepTimer.isActive -> "Music stops in ${SleepTimer.format(SleepTimer.remainingMs)}."
                    else -> "Stop the music after:"
                },
                style = type.caption,
                color = colors.ivoryDim,
            )
            Spacer(Modifier.height(16.dp))
            GlassPills(
                options = SleepTimer.presetMinutes,
                selected = null,
                label = { if (it >= 60) "${it / 60} hour" else "$it min" },
                onSelect = {
                    SleepTimer.start(it)
                    onDone()
                },
            )
        }
        Spacer(Modifier.height(18.dp))
        SheetGroup {
            SheetRow(
                icon = Icons.Filled.MusicNote,
                title = "End of this song",
                subtitle = "Stop as the playing song finishes",
                onClick = {
                    tick()
                    SleepTimer.startEndOfSong()
                    onDone()
                },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Album,
                title = "End of this album",
                subtitle = "Stop after the album's last song",
                onClick = {
                    tick()
                    SleepTimer.startEndOfAlbum()
                    onDone()
                },
            )
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.VolumeDown,
                title = "Fade out",
                subtitle = "Ease the music down before it stops",
                onClick = {
                    SleepTimer.fadeOut = !SleepTimer.fadeOut
                    scope.launch { SonoraPrefs.saveSleepFade(context, SleepTimer.fadeOut) }
                },
                trailing = {
                    GlassSwitch(SleepTimer.fadeOut) {
                        SleepTimer.fadeOut = it
                        scope.launch { SonoraPrefs.saveSleepFade(context, it) }
                    }
                },
            )
            if (SleepTimer.isActive) {
                SheetDivider()
                SheetRow(
                    icon = Icons.Filled.TimerOff,
                    title = "Turn off timer",
                    destructive = true,
                    onClick = {
                        tick()
                        SleepTimer.cancel()
                        onDone()
                    },
                )
            }
        }
    }
}

