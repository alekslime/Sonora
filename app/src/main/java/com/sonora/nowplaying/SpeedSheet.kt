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
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/** "1×, normal pitch", "1.25×, +2 pitch": the options row's summary. */
fun speedSummary(config: AudioStudioConfig): String {
    val pitch = when {
        config.pitchSemitones == 0 -> tr(R.string.pitch_normal_short)
        else -> tr(R.string.pitch_short, "%+d".format(config.pitchSemitones))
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
            Text(tr(R.string.speed_and_pitch), style = type.headline, color = colors.ivory)
            Spacer(Modifier.height(4.dp))
            Text(tr(R.string.speed_pitch_hint), style = type.caption, color = colors.ivoryDim)
            Spacer(Modifier.height(16.dp))
            Text(tr(R.string.speed), style = type.labelCaps, color = colors.ivoryFaint)
            Spacer(Modifier.height(8.dp))
            GlassPills(
                options = AudioStudioConfig.SPEEDS,
                selected = AudioStudioConfig.SPEEDS.firstOrNull { it == config.speed },
                label = { AudioStudioConfig.speedLabel(it) },
                onSelect = { AudioStudioStore.setSpeed(it) },
            )
            Spacer(Modifier.height(20.dp))
            Text(tr(R.string.pitch), style = type.labelCaps, color = colors.ivoryFaint)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton(Icons.Filled.Remove, tr(R.string.pitch_lower), config.pitchSemitones > -AudioStudioConfig.MAX_PITCH) {
                    tick(); AudioStudioStore.setPitch(config.pitchSemitones - 1)
                }
                Text(
                    when {
                        config.pitchSemitones == 0 -> tr(R.string.pitch_normal)
                        else -> trCount(R.plurals.semitones, kotlin.math.abs(config.pitchSemitones), "%+d".format(config.pitchSemitones))
                    },
                    style = type.title,
                    color = colors.ivory,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                StepButton(Icons.Filled.Add, tr(R.string.pitch_raise), config.pitchSemitones < AudioStudioConfig.MAX_PITCH) {
                    tick(); AudioStudioStore.setPitch(config.pitchSemitones + 1)
                }
            }
        }
        if (config.speed != 1f || config.pitchSemitones != 0) {
            Spacer(Modifier.height(18.dp))
            SheetGroup {
                SheetRow(
                    icon = Icons.Filled.Restore,
                    title = tr(R.string.back_to_normal),
                    subtitle = tr(R.string.back_to_normal_hint),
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
