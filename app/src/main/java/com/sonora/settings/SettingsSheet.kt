package com.sonora.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.sonora.data.Album
import com.sonora.data.BackupManager
import com.sonora.data.BackupSummary
import com.sonora.data.CrashLog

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
import androidx.compose.material.icons.filled.Language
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
    onOpenDriving: () -> Unit = {},
    albums: List<Album>? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val gestures = GestureConfigStore.config
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickLyricsFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch { LyricsStore.setFolder(context, tree) }
    }
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun counts(s: BackupSummary) = listOf(
        plural(s.liked, "liked song"),
        plural(s.playlists, "playlist"),
        plural(s.history, "recent play"),
    ).joinToString(", ")
    val saveBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null && albums != null) scope.launch {
            runCatching { BackupManager.export(context, uri, albums) }
                .onSuccess { say("Backed up ${counts(it)}") }
                .onFailure { say("Could not save the backup") }
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && albums != null) scope.launch {
            runCatching { BackupManager.restore(context, uri, albums) }
                .onSuccess { say(if (it == null) "That file is not a Spindle backup" else "Restored ${counts(it)}") }
                .onFailure { say("Could not read the backup") }
        }
    }
    var crashCount by remember { mutableIntStateOf(CrashLog.reports(context).size) }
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
                    icon = Icons.Filled.Language,
                    title = com.sonora.i18n.tr(com.sonora.R.string.settings_language),
                    subtitle = com.sonora.i18n.Strings.currentLanguageName(),
                    onClick = { com.sonora.i18n.Strings.openLanguageSettings(context) },
                    trailing = { Chevron() },
                )
                SheetDivider(inset = 0.dp)
                SheetRow(
                    icon = Icons.Filled.Animation,
                    title = "Reduce motion",
                    subtitle = "Calmer visualizer and fewer animations",
                    onClick = { GestureConfigStore.setReducedMotion(!gestures.reducedMotion) },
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
                        SleepTimer.endOfAlbum -> "At the end of this album"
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
            CarSettingsGroup(onOpenDriving = {
                onDismiss()
                onOpenDriving()
            })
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
            if (albums != null) {
                Spacer(Modifier.height(18.dp))
                SheetGroup(title = "Your data") {
                    SheetRow(
                        icon = Icons.Filled.Backup,
                        title = "Back up",
                        subtitle = "Likes, playlists, history, stats and settings in one file",
                        onClick = { saveBackup.launch(BackupManager.suggestedName()) },
                        trailing = { Chevron() },
                    )
                    SheetDivider()
                    SheetRow(
                        icon = Icons.Filled.SettingsBackupRestore,
                        title = "Restore",
                        subtitle = "Merge a backup in; songs are found again by their tags",
                        onClick = { openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                        trailing = { Chevron() },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            SheetGroup(title = "About") {
                SheetRow(
                    icon = Icons.Filled.BugReport,
                    title = "Crash reports",
                    subtitle = if (crashCount == 0) {
                        "None saved. Reports stay on this phone until you share them"
                    } else {
                        "${plural(crashCount, "report")} saved on this phone. Tap to share"
                    },
                    onClick = {
                        if (crashCount > 0) {
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "Spindle crash reports")
                                .putExtra(Intent.EXTRA_TEXT, CrashLog.shareText(context))
                            context.startActivity(Intent.createChooser(send, "Share crash reports"))
                        }
                    },
                    trailing = if (crashCount > 0) {
                        {
                            Text(
                                "Clear",
                                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.ivoryDim,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        CrashLog.clear(context)
                                        crashCount = 0
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        null
                    },
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Spindle $version · offline, no accounts, no tracking",
                style = type.caption,
                color = colors.ivoryFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
internal fun Chevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = LocalSonoraColors.current.ivoryFaint,
        modifier = Modifier.size(22.dp),
    )
}

private fun plural(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
