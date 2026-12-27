package com.sonora.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonora.components.GlassPills
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.components.rememberTapTick
import com.sonora.studio.AudioStudioConfig
import com.sonora.studio.AudioStudioStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content

/** "1×, normal pitch", "1.25×, +2 pitch": the options row's summary. */
fun speedSummary(config: AudioStudioConfig): String {
    val pitch = when {
        config.pitchSemitones == 0 -> "normal pitch"
        config.pitchSemitones > 0 -> "+${config.pitchSemitones} pitch"
        else -> "${config.pitchSemitones} pitch"
    }
    return "${AudioStudioConfig.speedLabel(config.speed)}, $pitch"
}

/** Speed as one-tap choices and pitch in semitones, each independent of the other. */
@Composable
fun SpeedSheet(modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val config = AudioStudioStore.config
    Column(modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text("Speed and pitch", style = type.headline, color = colors.ivory)
            Spacer(Modifier.height(4.dp))
            Text("Changing one leaves the other alone.", style = type.caption, color = colors.ivoryDim)
            Spacer(Modifier.height(16.dp))
            Text("Speed", style = type.labelCaps, color = colors.ivoryFaint)
            Spacer(Modifier.height(8.dp))
            GlassPills(
                options = AudioStudioConfig.SPEEDS,
                selected = AudioStudioConfig.SPEEDS.firstOrNull { it == config.speed },
                label = { AudioStudioConfig.speedLabel(it) },
                onSelect = { AudioStudioStore.setSpeed(it) },
            )
            Spacer(Modifier.height(20.dp))
            Text("Pitch", style = type.labelCaps, color = colors.ivoryFaint)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton(Icons.Filled.Remove, "Lower pitch", config.pitchSemitones > -AudioStudioConfig.MAX_PITCH) {
                    tick(); AudioStudioStore.setPitch(config.pitchSemitones - 1)
                }
                Text(
                    when {
                        config.pitchSemitones == 0 -> "Normal"
                        config.pitchSemitones > 0 -> "+${config.pitchSemitones} semitones"
                        else -> "${config.pitchSemitones} semitones"
                    }.let { if (config.pitchSemitones == 1 || config.pitchSemitones == -1) it.removeSuffix("s") else it },
                    style = type.title,
                    color = colors.ivory,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                StepButton(Icons.Filled.Add, "Raise pitch", config.pitchSemitones < AudioStudioConfig.MAX_PITCH) {
                    tick(); AudioStudioStore.setPitch(config.pitchSemitones + 1)
                }
            }
        }
        if (config.speed != 1f || config.pitchSemitones != 0) {
            Spacer(Modifier.height(18.dp))
            SheetGroup {
                SheetRow(
                    icon = Icons.Filled.Restore,
                    title = "Back to normal",
                    subtitle = "1× and the recorded pitch",
                    onClick = {
                        tick()
                        AudioStudioStore.setSpeed(1f)
                        AudioStudioStore.setPitch(0)
                    },
                )
            }
        }
    }
}

@Composable
private fun StepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalSonoraColors.current
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.content.copy(alpha = if (enabled) 0.10f else 0.04f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (enabled) colors.ivory else colors.ivoryFaint)
    }
}
