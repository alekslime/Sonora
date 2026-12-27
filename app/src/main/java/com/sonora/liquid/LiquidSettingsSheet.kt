package com.sonora.liquid

import com.sonora.components.GlassSegmented
import com.sonora.components.GlassSlider
import com.sonora.components.GlassSwitch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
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
import android.os.SystemClock
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.playback.PlaybackHub
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraShapes
import com.sonora.i18n.tr
import com.sonora.R

/**
 * M3 Liquid settings content (hosted in a bottom sheet from Now Playing):
 * opening equation, auto-cycle, palette preset, response intensity and
 * render quality.
 */
@Composable
fun LiquidSettingsSheet(modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val config = LiquidConfigStore.config
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
    ) {
        Text(tr(R.string.visualizer), style = type.headline, color = colors.ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            tr(R.string.visualizer_hint),
            style = type.caption,
            color = colors.ivoryDim,
        )
        Spacer(Modifier.height(16.dp))
        SignalReadout()
        Spacer(Modifier.height(16.dp))
        Text(tr(R.string.equation), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(8.dp))
        VizMode.entries.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { mode ->
                    ModeChip(
                        mode = mode,
                        selected = config.mode == mode,
                        onSelect = { LiquidConfigStore.setMode(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(SonoraShapes.small)
                .background(colors.charcoal)
                .clickable(
                    role = Role.Switch,
                    onClickLabel = if (config.autoCycle) tr(R.string.auto_cycle_off) else tr(R.string.auto_cycle_on),
                    onClick = { LiquidConfigStore.setAutoCycle(!config.autoCycle) },
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                tr(R.string.auto_cycle),
                style = type.body,
                color = colors.ivory,
                modifier = Modifier.weight(1f),
            )
            GlassSwitch(config.autoCycle, label = tr(R.string.auto_cycle)) { LiquidConfigStore.setAutoCycle(it) }
        }
        Spacer(Modifier.height(16.dp))
        Text(tr(R.string.preset), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(8.dp))
        LiquidPreset.entries.chunked(2).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { preset ->
                    PresetChip(
                        preset = preset,
                        selected = config.preset == preset,
                        onSelect = { LiquidConfigStore.setPreset(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(tr(R.string.intensity), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        GlassSlider(
            value = config.intensity,
            onValueChange = { LiquidConfigStore.setIntensity(it) },
            range = 0f..1f,
            description = tr(R.string.intensity),
            valueText = tr(R.string.percent_x, (config.intensity * 100).toInt()),
        )
        Spacer(Modifier.height(6.dp))
        Text(tr(R.string.quality), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(8.dp))
        GlassSegmented(
            options = LiquidQuality.entries,
            selected = config.quality,
            label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            onSelect = { LiquidConfigStore.setQuality(it) },
        )
    }
}

/**
 * M10 analyzer readout: whether the visualizer is hearing live audio
 * or idle (paused, or demo playback on the mock), with the session and capture age that
 * prove it. Recomposes on every capture while live.
 */
@Composable
private fun SignalReadout(modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val live by PlaybackHub.vizSignal.collectAsState()
    val active by PlaybackHub.vizActive.collectAsState()
    val sessionId by PlaybackHub.audioSessionId.collectAsState()
    val ageMs = live?.let { SystemClock.elapsedRealtime() - it.frame.atMs }
    val (status, tint) = when {
        live != null && ageMs != null && ageMs < 500L -> "Live" to colors.mint
        live != null -> "Stale" to colors.sun
        else -> "Idle" to colors.ivoryDim
    }
    Column(modifier.fillMaxWidth()) {
        Text(tr(R.string.signal), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(SonoraShapes.small)
                .background(colors.charcoal)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(10.dp))
            Text(status, style = type.body, color = colors.ivory)
            Spacer(Modifier.weight(1f))
            Text(
                "session $sessionId · analyzer ${if (active) "on" else "off"}" +
                    (ageMs?.let { " · ${it}ms" } ?: ""),
                style = type.mono,
                color = colors.ivoryDim,
            )
        }
    }
}

@Composable
private fun ModeChip(
    mode: VizMode,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Text(
        mode.label,
        style = type.caption,
        color = if (selected) colors.ivory else colors.ivoryDim,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(SonoraShapes.small)
            .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.charcoal)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun PresetChip(
    preset: LiquidPreset,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        modifier
            .clip(SonoraShapes.small)
            .background(if (selected) colors.accent.copy(alpha = 0.18f) else colors.charcoal)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
            listOf(preset.deep, preset.body, preset.accent).forEach { swatch ->
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatch),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            preset.label,
            style = type.caption,
            color = if (selected) colors.ivory else colors.ivoryDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
