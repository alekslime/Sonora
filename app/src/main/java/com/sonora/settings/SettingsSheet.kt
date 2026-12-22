package com.sonora.settings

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
@OptIn(ExperimentalMaterial3Api::class)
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
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: ""
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.charcoal,
        contentColor = colors.ivory,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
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
            Spacer(Modifier.height(16.dp))
            GroupLabel("Appearance")
            ThemePicker(
                selected = ThemeStore.mode,
                onSelect = { ThemeStore.replace(it) },
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                icon = Icons.Filled.Animation,
                label = "Reduce motion",
                detail = "Calmer visualizer and fewer animations",
                checked = gestures.reducedMotion,
                onToggle = { GestureConfigStore.setReducedMotion(it) },
            )
            ToggleRow(
                icon = Icons.Filled.Vibration,
                label = "Haptics",
                detail = "Light tick on taps",
                checked = gestures.haptics,
                onToggle = { GestureConfigStore.setHaptics(it) },
            )
            Spacer(Modifier.height(12.dp))
            GroupLabel("Playback")
            LinkRow(
                icon = Icons.Filled.Tune,
                label = "Audio Studio",
                detail = "Equalizer, ReplayGain, crossfade",
                onClick = {
                    onDismiss()
                    onOpenStudio()
                },
            )
            LinkRow(
                icon = Icons.Filled.Bedtime,
                label = "Sleep timer",
                detail = if (SleepTimer.isActive) "${SleepTimer.format(SleepTimer.remainingMs)} left" else "Off",
                onClick = {
                    onDismiss()
                    onOpenSleep()
                },
            )
            ToggleRow(
                icon = Icons.Filled.TouchApp,
                label = "Three-finger gestures",
                detail = "Hold anywhere for Liquid; swipe up in the player for Studio",
                checked = gestures.enabled,
                onToggle = { GestureConfigStore.setEnabled(it) },
            )
            if (onRescan != null) {
                Spacer(Modifier.height(12.dp))
                GroupLabel("Library")
                LinkRow(
                    icon = Icons.Filled.Refresh,
                    label = "Rescan library",
                    detail = "Pick up newly added music",
                    onClick = {
                        onDismiss()
                        onRescan()
                    },
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "SONORA $version · offline, no accounts, no tracking",
                style = type.caption,
                color = colors.ivoryFaint,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Text(
        text,
        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = colors.ivoryFaint,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
    )
}

/** System / Light / Dark as one segmented control. */
@Composable
private fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.content.copy(alpha = 0.07f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            val active = mode == selected
            Text(
                mode.label,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) colors.contentInverse else colors.ivoryDim,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (active) colors.content else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(mode) }
                    .semantics { this.selected = active }
                    .padding(vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    label: String,
    detail: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val colors = LocalSonoraColors.current
    SettingRow(icon = icon, label = label, detail = detail, role = Role.Switch, onClick = { onToggle(!checked) }) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.contentInverse,
                checkedTrackColor = colors.amber,
                checkedBorderColor = colors.amber,
                uncheckedThumbColor = colors.ivoryDim,
                uncheckedTrackColor = colors.content.copy(alpha = 0.08f),
                uncheckedBorderColor = colors.content.copy(alpha = 0.2f),
            ),
        )
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, detail: String, onClick: () -> Unit) {
    val colors = LocalSonoraColors.current
    SettingRow(icon = icon, label = label, detail = detail, role = Role.Button, onClick = onClick) {
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.ivoryFaint)
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    label: String,
    detail: String,
    role: Role,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = role, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.ivoryDim, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.ivory)
            Text(detail, style = type.caption, color = colors.ivoryDim)
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}
