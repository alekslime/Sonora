package com.sonora.studio

import androidx.compose.material.icons.filled.Smartphone
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonora.components.ArtBackdrop
import com.sonora.components.GlassEqualizer
import com.sonora.components.GlassPills
import com.sonora.components.GlassSegmented
import com.sonora.components.GlassSlider
import com.sonora.components.GlassSwitch
import com.sonora.components.HeaderIconButton
import com.sonora.components.LocalGlassTint
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.data.Album
import com.sonora.gesture.GestureConfig
import com.sonora.gesture.GestureConfigStore
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography

/**
 * Audio Studio: ten-band EQ, presets, preamp, ReplayGain,
 * gapless/crossfade, output readout and gesture preferences, in the
 * app's liquid glass. It sits on the playing cover like the rest of the
 * app; every setting drives the background engine live.
 */
@Composable
fun AudioStudioScreen(
    onClose: () -> Unit,
    sourceLabel: String,
    formatLine: String?,
    modifier: Modifier = Modifier,
    /** The playing song's album, for the backdrop; null shows the canvas. */
    album: Album? = null,
    accent: Color? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    BackHandler(onBack = onClose)
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassTint provides accent) {
        Box(modifier.fillMaxSize()) {
            ArtBackdrop(album = album, accent = accent, ambient = true)
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Cap the width so the cards don't stretch across a tablet.
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 20.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            description = "Close Audio Studio",
                            onClick = onClose,
                        )
                    }
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                        Text("Audio Studio", style = type.display, color = colors.ivory)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            formatLine ?: "Every setting shapes the playing audio live",
                            style = type.caption,
                            color = colors.ivoryDim,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    EqualizerSection()
                    Spacer(Modifier.height(20.dp))
                    LevelSection()
                    Spacer(Modifier.height(20.dp))
                    PlaybackSection()
                    Spacer(Modifier.height(20.dp))
                    OutputSection(sourceLabel = sourceLabel, formatLine = formatLine)
                    Spacer(Modifier.height(20.dp))
                    GestureSection()
                    Spacer(Modifier.height(20.dp))
                    Text(
                        "Changes apply instantly and are kept for next time.",
                        style = type.caption,
                        color = colors.ivoryFaint,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp),
                    )
                }
            }
        }
    }
}

/** Card body padding for content that isn't a [SheetRow]. */
private val CardPad = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)

@Composable
private fun EqualizerSection() {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val config = AudioStudioStore.config
    SheetGroup(title = "Equalizer") {
        SheetRow(
            icon = Icons.Filled.Equalizer,
            title = "Equalizer",
            subtitle = if (config.eqEnabled) config.presetName else "Off",
            trailing = { GlassSwitch(config.eqEnabled) { AudioStudioStore.setEqEnabled(it) } },
        )
        SheetDivider(inset = 16.dp)
        Column(CardPad) {
            GlassEqualizer(
                bands = config.bands,
                labels = AudioStudioConfig.BAND_HZ.map { if (it >= 1000) "${it / 1000}k" else "$it" },
                minDb = AudioStudioConfig.MIN_DB,
                maxDb = AudioStudioConfig.MAX_DB,
                enabled = config.eqEnabled,
                onBandChange = { i, db -> AudioStudioStore.setBand(i, db) },
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Presets",
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivoryFaint,
            )
            Spacer(Modifier.height(8.dp))
            GlassPills(
                options = AudioStudioConfig.BUILT_IN_PRESETS,
                selected = AudioStudioConfig.BUILT_IN_PRESETS.firstOrNull { it.name == config.presetName },
                label = { it.name },
                onSelect = { AudioStudioStore.applyPreset(it) },
            )
        }
    }
}

@Composable
private fun LevelSection() {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val config = AudioStudioStore.config
    SheetGroup(title = "Level") {
        SheetRow(
            icon = Icons.Filled.Tune,
            title = "Preamp",
            subtitle = "Boost or trim the whole signal",
            trailing = { ValueText("%+.0f dB".format(config.preampDb)) },
        )
        GlassSlider(
            value = config.preampDb,
            onValueChange = { AudioStudioStore.setPreamp(it) },
            range = AudioStudioConfig.MIN_DB..AudioStudioConfig.preampMax(config.extraBoost),
            description = "Preamp",
            valueText = "%+.0f decibels".format(config.preampDb),
            centered = true,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        )
        SheetDivider(inset = 16.dp)
        SheetRow(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            title = "Extra boost",
            subtitle = "Preamp up to +${AudioStudioConfig.MAX_BOOST_DB.toInt()} dB for quiet car stereos; a limiter keeps loud parts clean",
            trailing = { GlassSwitch(config.extraBoost) { AudioStudioStore.setExtraBoost(it) } },
        )
        SheetDivider(inset = 16.dp)
        SheetRow(
            icon = Icons.Filled.GraphicEq,
            title = "Volume normalization",
            subtitle = "Reads ReplayGain tags; untagged files play untouched",
        )
        GlassSegmented(
            options = ReplayGainMode.entries,
            selected = config.replayGain,
            label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            onSelect = { AudioStudioStore.setReplayGain(it) },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        )
    }
}

@Composable
private fun PlaybackSection() {
    val config = AudioStudioStore.config
    SheetGroup(title = "Playback") {
        SheetRow(
            icon = Icons.Filled.AllInclusive,
            title = "Gapless playback",
            subtitle = "No gaps between consecutive album tracks",
            trailing = { GlassSwitch(config.gapless) { AudioStudioStore.setGapless(it) } },
        )
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Waves,
            title = "Crossfade",
            subtitle = "Fades skips and shuffle; album flow stays gapless",
            trailing = { GlassSwitch(config.crossfadeEnabled) { AudioStudioStore.setCrossfadeEnabled(it) } },
        )
        if (config.crossfadeEnabled) {
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSlider(
                    value = config.crossfadeSecs.toFloat(),
                    onValueChange = { AudioStudioStore.setCrossfadeSecs(kotlin.math.round(it).toInt()) },
                    range = AudioStudioConfig.MIN_CROSSFADE_SECS.toFloat()..AudioStudioConfig.MAX_CROSSFADE_SECS.toFloat(),
                    description = "Crossfade length",
                    valueText = "${config.crossfadeSecs} seconds",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                ValueText("${config.crossfadeSecs}s")
            }
        }
    }
}

@Composable
private fun OutputSection(sourceLabel: String, formatLine: String?) {
    val context = LocalContext.current
    val routes = remember {
        val manager = context.applicationContext.getSystemService(AudioManager::class.java)
        if (manager != null) OutputRoutes.current(manager) else listOf("Unknown output")
    }
    SheetGroup(title = "Output") {
        routes.forEachIndexed { i, route ->
            if (i > 0) SheetDivider()
            SheetRow(
                icon = when {
                    route.contains("earpiece", ignoreCase = true) -> Icons.Filled.Smartphone
                    route.contains("bluetooth", ignoreCase = true) -> Icons.Filled.Bluetooth
                    route.contains("head", ignoreCase = true) || route.contains("usb", ignoreCase = true) -> Icons.Filled.Headphones
                    else -> Icons.Filled.Speaker
                },
                title = route,
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.LibraryMusic,
            title = sourceLabel,
            subtitle = formatLine ?: "Nothing playing",
        )
    }
}

@Composable
private fun GestureSection() {
    val config = GestureConfigStore.config
    SheetGroup(title = "Gestures") {
        SheetRow(
            icon = Icons.Filled.TouchApp,
            title = "Three-finger gestures",
            subtitle = "Hold for Liquid, swipe up for Studio, down to go back",
            trailing = { GlassSwitch(config.enabled) { GestureConfigStore.setEnabled(it) } },
        )
        if (config.enabled) {
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.SwipeUp,
                title = "Hold to open Liquid",
                trailing = { ValueText("${config.holdDurationMs} ms") },
            )
            GlassSlider(
                value = config.holdDurationMs.toFloat(),
                onValueChange = { GestureConfigStore.setHoldDuration(it.toLong()) },
                range = GestureConfig.MIN_HOLD_MS.toFloat()..GestureConfig.MAX_HOLD_MS.toFloat(),
                description = "Hold duration",
                valueText = "${config.holdDurationMs} milliseconds",
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Vibration,
            title = "Haptics",
            subtitle = "Confirm gesture activation",
            trailing = { GlassSwitch(config.haptics) { GestureConfigStore.setHaptics(it) } },
        )
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Animation,
            title = "Reduced motion",
            subtitle = "Still Liquid frame instead of animation",
            trailing = { GlassSwitch(config.reducedMotion) { GestureConfigStore.setReducedMotion(it) } },
        )
    }
}

@Composable
private fun ValueText(text: String) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Text(
        text,
        style = type.body.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        color = colors.ivory,
    )
}
