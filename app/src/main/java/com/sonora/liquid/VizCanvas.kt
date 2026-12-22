package com.sonora.liquid

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * M9 show canvas, M20 sync. Runs one frame clock shared by every
 * equation (so transitions stay seamless) and pulls the signal from
 * [source] on every display frame: the live tap already blends frames
 * to the audible instant, so the picture moves at the screen's rate.
 *
 * Smoothing state persists across frames (it used to reset on every
 * capture, which is why levels jumped instead of gliding): levels rise
 * almost instantly so kicks land on the beat, and fall slower so the
 * motion stays liquid.
 */
@Composable
fun VizCanvas(
    show: VizShow,
    source: (Long) -> VizSignal,
    config: LiquidConfig,
    motionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    val initial = remember { source(SystemClock.elapsedRealtime()) }
    var render by remember { mutableStateOf(initial) }
    val currentSource by rememberUpdatedState(source)
    LaunchedEffect(motionEnabled) {
        var bands = render.bands
        val spectrum = render.frame.spectrum.copyOf()
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
            last = now
            val raw = currentSource(SystemClock.elapsedRealtime())
            bands = smoothBands(bands, raw.bands, dt, attackPerSec = 30f, releasePerSec = 8f)
            smoothSpectrum(spectrum, raw.frame.spectrum, dt)
            render = VizSignal(bands, raw.frame.copy(spectrum = spectrum.copyOf()))
            // Autonomous drift freezes under reduced motion; the picture
            // still answers the music.
            if (motionEnabled) timeSec += dt
            show.frame((dt * 1000f).toLong())
        }
    }
    val outgoing = show.outgoing
    Box(modifier.fillMaxSize()) {
        VizModeLayer(
            mode = outgoing ?: show.current,
            signal = render,
            config = config,
            timeSec = timeSec,
            alpha = 1f,
        )
        if (outgoing != null) {
            VizModeLayer(
                mode = show.current,
                signal = render,
                config = config,
                timeSec = timeSec,
                alpha = show.fade,
            )
        }
    }
}

/**
 * Per-bin follower for the spectrum: near-instant rise, slower fall.
 * Mutates [current] in place. Pure.
 */
fun smoothSpectrum(
    current: FloatArray,
    target: FloatArray,
    dtSec: Float,
    attackPerSec: Float = 40f,
    releasePerSec: Float = 10f,
) {
    for (i in current.indices) {
        current[i] = smoothBand(current[i], target.getOrElse(i) { 0f }, dtSec, attackPerSec, releasePerSec)
    }
}

@Composable
private fun VizModeLayer(
    mode: VizMode,
    signal: VizSignal,
    config: LiquidConfig,
    timeSec: Float,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val layer = modifier
        .fillMaxSize()
        .graphicsLayer { this.alpha = alpha }
    when (mode) {
        VizMode.WAVES -> Canvas(layer) {
            drawWaves(signal, config.preset, timeSec, config.intensity, config.quality)
        }
        VizMode.BARS -> BarsViz(
            signal = signal,
            preset = config.preset,
            timeSec = timeSec,
            intensity = config.intensity,
            modifier = layer,
        )
        VizMode.SCOPE -> ScopeViz(
            signal = signal,
            preset = config.preset,
            timeSec = timeSec,
            intensity = config.intensity,
            modifier = layer,
        )
        VizMode.STORM -> StormViz(
            signal = signal,
            preset = config.preset,
            timeSec = timeSec,
            intensity = config.intensity,
            modifier = layer,
        )
    }
}
