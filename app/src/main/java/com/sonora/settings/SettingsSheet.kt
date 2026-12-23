package com.sonora.settings

import androidx.compose.material.icons.filled.FormatQuote
import com.sonora.nowplaying.LyricsStore
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.sonora.components.SheetDivider
import com.sonora.components.SheetRow
import com.sonora.components.SheetGroup
import com.sonora.components.GlassSwitch
import com.sonora.components.GlassSegmented
import com.sonora.components.GlassSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonora.gesture.GestureConfigStore
import com.sonora.nowplaying.SleepTimer
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.ThemeMode
import com.sonora.theme.ThemeStore
import com.sonora.theme.content
import com.sonora.theme.contentInverse

/**
 * App settings in one sheet, reachable from Home and Library. Before
 * this, appearance lived only in the player's options and the gesture,
 * motion and haptics preferences had no UI at all.
 */
@Composable
fun SettingsSheet(
    onDismiss: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenSleep: () -> Unit,
    onRescan: (() -> Unit)?,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val gestures = GestureConfigStore.config
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickLyricsFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch { LyricsStore.setFolder(context, tree) }
    }
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: ""
    }
    GlassSheet(onDismiss = onDismiss, expanded = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                "Settings",
                style = type.headline,
                color = colors.ivory,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(18.dp))
            SheetGroup(title = "Appearance") {
                Column(Modifier.padding(12.dp)) {
                    GlassSegmented(
                        options = ThemeMode.entries,
                        selected = ThemeStore.mode,
                        label = { it.label },
                        onSelect = { ThemeStore.replace(it) },
                    )
                }
                SheetDivider(inset = 0.dp)
                SheetRow(
                    icon = Icons.Filled.Animation,
                    title = "Reduce motion",
                    subtitle = "Calmer visualizer and fewer animations",
                    onClick = { GestureConfigStore.setReducedMotion(!gestures.reducedMotion) },
                    iconTint = colors.sky,
                    trailing = {
                        GlassSwitch(gestures.reducedMotion) { GestureConfigStore.setReducedMotion(it) }
                    },
                )
                SheetDivider()
                SheetRow(
                    icon = Icons.Filled.Vibration,
                    title = "Haptics",
                    subtitle = "Light tick on taps",
                    onClick = { GestureConfigStore.setHaptics(!gestures.haptics) },
                    iconTint = colors.sky,
                    trailing = { GlassSwitch(gestures.haptics) { GestureConfigStore.setHaptics(it) } },
                )
            }
            Spacer(Modifier.height(18.dp))
            SheetGroup(title = "Playback") {
                SheetRow(
                    icon = Icons.Filled.Tune,
                    title = "Audio Studio",
                    subtitle = "Equalizer, ReplayGain, crossfade",
                    onClick = {
                        onDismiss()
                        onOpenStudio()
                    },
                    trailing = { Chevron() },
                )
                SheetDivider()
                SheetRow(
                    icon = Icons.Filled.Bedtime,
                    title = "Sleep timer",
                    subtitle = when {
                        SleepTimer.endOfSong -> "At the end of this song"
                        SleepTimer.isActive -> "${SleepTimer.format(SleepTimer.remainingMs)} left"
                        else -> "Off"
                    },
                    onClick = {
                        onDismiss()
                        onOpenSleep()
                    },
                    trailing = { Chevron() },
                )
                SheetDivider()
                SheetRow(
                    icon = Icons.Filled.TouchApp,
                    title = "Three-finger gestures",
                    subtitle = "Hold anywhere for Liquid; swipe up in the player for Studio",
                    onClick = { GestureConfigStore.setEnabled(!gestures.enabled) },
                    trailing = { GlassSwitch(gestures.enabled) { GestureConfigStore.setEnabled(it) } },
                )
            }
            if (onRescan != null) {
                Spacer(Modifier.height(18.dp))
                SheetGroup(title = "Library") {
                    SheetRow(
                        icon = Icons.Filled.Refresh,
                        title = "Rescan library",
                        subtitle = "Pick up newly added music",
                        onClick = {
                            onDismiss()
                            onRescan()
                        },
                        iconTint = colors.mint,
                        trailing = { Chevron() },
                    )
                    SheetDivider()
                    val folder = LyricsStore.folderName
                    SheetRow(
                        icon = Icons.Filled.FormatQuote,
                        title = "Lyrics folder",
                        subtitle = folder?.let { "Synced lyrics from \u201c$it\u201d" }
                            ?: "Choose a folder of .lrc files; lyrics in your files' tags work already",
                        onClick = { pickLyricsFolder.launch(null) },
                        iconTint = colors.mint,
                        trailing = if (folder != null) {
                            {
                                Text(
                                    "Remove",
                                    style = type.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                                    color = colors.ivoryDim,
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                            scope.launch { LyricsStore.setFolder(context, null) }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        } else {
                            { Chevron() }
                        },
                    )
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "SONORA $version · offline, no accounts, no tracking",
                style = type.caption,
                color = colors.ivoryFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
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
