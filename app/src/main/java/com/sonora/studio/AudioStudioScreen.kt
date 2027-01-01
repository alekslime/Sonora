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
import androidx.compose.material.icons.filled.Album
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
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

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
                            description = tr(R.string.close_studio),
                            onClick = onClose,
                        )
                    }
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                        Text(tr(R.string.audio_studio), style = type.display, color = colors.ivory)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            formatLine ?: tr(R.string.studio_subtitle),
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
                        tr(R.string.studio_note),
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
    SheetGroup(title = tr(R.string.equalizer)) {
        SheetRow(
            icon = Icons.Filled.Equalizer,
            title = tr(R.string.equalizer),
            subtitle = if (config.eqEnabled) config.presetName else tr(R.string.off),
            trailing = { GlassSwitch(config.eqEnabled, label = tr(R.string.equalizer)) { AudioStudioStore.setEqEnabled(it) } },
        )
        SheetDivider()
        DeviceEqRow()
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
                tr(R.string.presets),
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
    SheetGroup(title = tr(R.string.level)) {
        SheetRow(
            icon = Icons.Filled.Tune,
            title = tr(R.string.preamp),
            subtitle = tr(R.string.preamp_hint),
            trailing = { ValueText("%+.0f dB".format(config.preampDb)) },
        )
        GlassSlider(
            value = config.preampDb,
            onValueChange = { AudioStudioStore.setPreamp(it) },
            range = AudioStudioConfig.MIN_DB..AudioStudioConfig.preampMax(config.extraBoost),
            description = tr(R.string.preamp),
            valueText = tr(R.string.decibels_format).format(config.preampDb),
            centered = true,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
        )
        SheetDivider(inset = 16.dp)
        SheetRow(
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            title = tr(R.string.extra_boost),
            subtitle = tr(R.string.extra_boost_hint, AudioStudioConfig.MAX_BOOST_DB.toInt()),
            trailing = { GlassSwitch(config.extraBoost, label = tr(R.string.extra_boost)) { AudioStudioStore.setExtraBoost(it) } },
        )
        SheetDivider(inset = 16.dp)
        SheetRow(
            icon = Icons.Filled.GraphicEq,
            title = tr(R.string.normalization),
            subtitle = tr(R.string.normalization_hint),
        )
        GlassSegmented(
            options = ReplayGainMode.entries,
            selected = config.replayGain,
            label = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
            onSelect = { AudioStudioStore.setReplayGain(it) },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = if (config.replayGain == ReplayGainMode.OFF) 14.dp else 6.dp),
        )
        if (config.replayGain != ReplayGainMode.OFF) {
            Text(
                trCount(R.plurals.loudness_measured, LoudnessScan.count),
                style = LocalSonoraTypography.current.caption,
                color = LocalSonoraColors.current.ivoryDim,
                modifier = Modifier.padding(start = 24.dp, end = 16.dp, bottom = 14.dp),
            )
        }
    }
}

@Composable
private fun PlaybackSection() {
    val config = AudioStudioStore.config
    SheetGroup(title = tr(R.string.playback)) {
        SheetRow(
            icon = Icons.Filled.AllInclusive,
            title = tr(R.string.gapless),
            subtitle = tr(R.string.gapless_hint),
            trailing = { GlassSwitch(config.gapless, label = tr(R.string.gapless)) { AudioStudioStore.setGapless(it) } },
        )
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Album,
            title = tr(R.string.vinyl_stops),
            subtitle = tr(R.string.vinyl_stops_hint),
            trailing = { GlassSwitch(config.vinylStops, label = tr(R.string.vinyl_stops)) { AudioStudioStore.setVinylStops(it) } },
        )
        if (config.vinylStops) {
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.GraphicEq,
                title = tr(R.string.vinyl_crackle),
                subtitle = tr(R.string.vinyl_crackle_hint),
                trailing = { GlassSwitch(config.vinylCrackle, label = tr(R.string.vinyl_crackle)) { AudioStudioStore.setVinylCrackle(it) } },
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Waves,
            title = tr(R.string.crossfade),
            subtitle = tr(R.string.crossfade_hint),
            trailing = { GlassSwitch(config.crossfadeEnabled, label = tr(R.string.crossfade)) { AudioStudioStore.setCrossfadeEnabled(it) } },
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
                    description = tr(R.string.crossfade_length),
                    valueText = trCount(R.plurals.seconds, config.crossfadeSecs),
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
        if (manager != null) OutputRoutes.current(manager) else listOf(tr(R.string.unknown_output))
    }
    SheetGroup(title = tr(R.string.output)) {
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
            subtitle = formatLine ?: tr(R.string.nothing_playing),
        )
    }
}

@Composable
private fun GestureSection() {
    val config = GestureConfigStore.config
    SheetGroup(title = tr(R.string.gestures)) {
        SheetRow(
            icon = Icons.Filled.TouchApp,
            title = tr(R.string.three_finger),
            subtitle = tr(R.string.three_finger_studio_hint),
            trailing = { GlassSwitch(config.enabled, label = tr(R.string.three_finger)) { GestureConfigStore.setEnabled(it) } },
        )
        if (config.enabled) {
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.SwipeUp,
                title = tr(R.string.hold_to_open_liquid),
                trailing = { ValueText("${config.holdDurationMs} ms") },
            )
            GlassSlider(
                value = config.holdDurationMs.toFloat(),
                onValueChange = { GestureConfigStore.setHoldDuration(it.toLong()) },
                range = GestureConfig.MIN_HOLD_MS.toFloat()..GestureConfig.MAX_HOLD_MS.toFloat(),
                description = tr(R.string.hold_duration),
                valueText = trCount(R.plurals.milliseconds, config.holdDurationMs.toInt()),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Vibration,
            title = tr(R.string.haptics),
            subtitle = tr(R.string.gesture_haptics_hint),
            trailing = { GlassSwitch(config.haptics, label = tr(R.string.haptics)) { GestureConfigStore.setHaptics(it) } },
        )
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Animation,
            title = tr(R.string.reduced_motion),
            subtitle = tr(R.string.reduced_motion_hint),
            trailing = { GlassSwitch(config.reducedMotion, label = tr(R.string.reduced_motion)) { GestureConfigStore.setReducedMotion(it) } },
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

/**
 * "EQ just for <the car>": the playing output gets its own EQ and preamp,
 * switched in whenever it plays; everything else shares the main one.
 */
@Composable
private fun DeviceEqRow() {
    val eq = DeviceEq.state
    val device = eq.current ?: return
    val own = eq.hasOwn(device)
    val others = eq.names.filterKeys { it != device.id }.values.sorted()
    SheetRow(
        icon = Icons.Filled.Speaker,
        title = tr(R.string.eq_for_device, device.name),
        subtitle = when {
            own -> tr(R.string.eq_for_device_on, device.name)
            others.isNotEmpty() -> tr(R.string.eq_for_device_others, others.joinToString(", "))
            else -> tr(R.string.eq_for_device_hint)
        },
        onClick = { DeviceEq.setOwn(!own) },
        trailing = { GlassSwitch(own, label = tr(R.string.eq_for_device, device.name)) { DeviceEq.setOwn(it) } },
    )
}
