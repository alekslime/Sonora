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
import androidx.compose.material.icons.filled.AutoFixHigh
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
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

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
    onOpenTidy: () -> Unit = {},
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
        trCount(R.plurals.liked_songs_n, s.liked),
        trCount(R.plurals.playlists, s.playlists),
        trCount(R.plurals.recent_plays, s.history),
    ).joinToString(", ")
    val saveBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null && albums != null) scope.launch {
            runCatching { BackupManager.export(context, uri, albums) }
                .onSuccess { say(tr(R.string.backed_up, counts(it))) }
                .onFailure { say(tr(R.string.backup_failed)) }
        }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && albums != null) scope.launch {
            runCatching { BackupManager.restore(context, uri, albums) }
                .onSuccess { say(if (it == null) tr(R.string.not_a_backup) else tr(R.string.restored, counts(it))) }
                .onFailure { say(tr(R.string.restore_failed)) }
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
                tr(R.string.settings),
                style = type.headline,
                color = colors.ivory,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(18.dp))
            SheetGroup(title = tr(R.string.appearance)) {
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
                    title = tr(R.string.reduce_motion),
                    subtitle = tr(R.string.reduce_motion_hint),
                    onClick = { GestureConfigStore.setReducedMotion(!gestures.reducedMotion) },
                    trailing = {
                        GlassSwitch(gestures.reducedMotion, label = tr(R.string.reduce_motion)) { GestureConfigStore.setReducedMotion(it) }
                    },
                )
                SheetDivider()
                SheetRow(
                    icon = Icons.Filled.Vibration,
                    title = tr(R.string.haptics),
                    subtitle = tr(R.string.haptics_hint),
                    onClick = { GestureConfigStore.setHaptics(!gestures.haptics) },
                    trailing = { GlassSwitch(gestures.haptics, label = tr(R.string.haptics)) { GestureConfigStore.setHaptics(it) } },
                )
            }
            Spacer(Modifier.height(18.dp))
            SheetGroup(title = tr(R.string.playback)) {
                SheetRow(
                    icon = Icons.Filled.Tune,
                    title = tr(R.string.audio_studio),
                    subtitle = tr(R.string.audio_studio_hint),
                    onClick = {
                        onDismiss()
                        onOpenStudio()
                    },
                    trailing = { Chevron() },
                )
                SheetDivider()
                SheetRow(
                    icon = Icons.Filled.Bedtime,
                    title = tr(R.string.sleep_timer),
                    subtitle = when {
                        SleepTimer.endOfSong -> tr(R.string.at_end_of_song)
                        SleepTimer.endOfAlbum -> tr(R.string.at_end_of_album)
                        SleepTimer.isActive -> tr(R.string.time_left, SleepTimer.format(SleepTimer.remainingMs))
                        else -> tr(R.string.off)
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
                    title = tr(R.string.three_finger),
                    subtitle = tr(R.string.three_finger_hint),
                    onClick = { GestureConfigStore.setEnabled(!gestures.enabled) },
                    trailing = { GlassSwitch(gestures.enabled, label = tr(R.string.three_finger)) { GestureConfigStore.setEnabled(it) } },
                )
            }
            CarSettingsGroup(onOpenDriving = {
                onDismiss()
                onOpenDriving()
            })
            if (onRescan != null) {
                Spacer(Modifier.height(18.dp))
                SheetGroup(title = tr(R.string.library)) {
                    SheetRow(
                        icon = Icons.Filled.Refresh,
                        title = tr(R.string.rescan_library),
                        subtitle = tr(R.string.rescan_library_hint),
                        onClick = {
                            onDismiss()
                            onRescan()
                        },
                        trailing = { Chevron() },
                    )
                    SheetDivider()
                    SheetRow(
                        icon = Icons.Filled.AutoFixHigh,
                        title = tr(R.string.tidy_library),
                        subtitle = tr(R.string.tidy_up_row_hint),
                        onClick = {
                            onDismiss()
                            onOpenTidy()
                        },
                        trailing = { Chevron() },
                    )
                    SheetDivider()
                    val online = com.sonora.nowplaying.LyricsOnline
                    SheetRow(
                        icon = Icons.Filled.FormatQuote,
                        title = tr(R.string.lyrics_online),
                        subtitle = if (online.enabled && online.savedCount > 0) {
                            trCount(R.plurals.lyrics_online_count, online.savedCount)
                        } else {
                            tr(R.string.lyrics_online_hint)
                        },
                        onClick = {
                            val on = !online.enabled
                            online.setEnabled(context, on)
                            scope.launch { com.sonora.data.SonoraPrefs.saveLyricsOnline(context, on) }
                        },
                        trailing = {
                            GlassSwitch(online.enabled, label = tr(R.string.lyrics_online)) { on ->
                                online.setEnabled(context, on)
                                scope.launch { com.sonora.data.SonoraPrefs.saveLyricsOnline(context, on) }
                            }
                        },
                    )
                    SheetDivider()
                    val folder = LyricsStore.folderName
                    SheetRow(
                        icon = Icons.Filled.FormatQuote,
                        title = tr(R.string.lyrics_folder),
                        subtitle = folder?.let { tr(R.string.lyrics_from, it) }
                            ?: tr(R.string.lyrics_folder_hint),
                        onClick = { pickLyricsFolder.launch(null) },
                        trailing = if (folder != null) {
                            {
                                Text(
                                    tr(R.string.remove),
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
                SheetGroup(title = tr(R.string.your_data)) {
                    SheetRow(
                        icon = Icons.Filled.Backup,
                        title = tr(R.string.back_up),
                        subtitle = tr(R.string.back_up_hint),
                        onClick = { saveBackup.launch(BackupManager.suggestedName()) },
                        trailing = { Chevron() },
                    )
                    SheetDivider()
                    SheetRow(
                        icon = Icons.Filled.SettingsBackupRestore,
                        title = tr(R.string.restore),
                        subtitle = tr(R.string.restore_hint),
                        onClick = { openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                        trailing = { Chevron() },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            SheetGroup(title = tr(R.string.about)) {
                SheetRow(
                    icon = Icons.Filled.BugReport,
                    title = tr(R.string.crash_reports),
                    subtitle = if (crashCount == 0) {
                        tr(R.string.crash_none)
                    } else {
                        tr(R.string.crash_saved, trCount(R.plurals.reports, crashCount))
                    },
                    onClick = {
                        if (crashCount > 0) {
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, tr(R.string.crash_subject))
                                .putExtra(Intent.EXTRA_TEXT, CrashLog.shareText(context))
                            context.startActivity(Intent.createChooser(send, tr(R.string.crash_share)))
                        }
                    },
                    trailing = if (crashCount > 0) {
                        {
                            Text(
                                tr(R.string.clear),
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
                "Spindle $version · " + tr(R.string.about_tagline),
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

