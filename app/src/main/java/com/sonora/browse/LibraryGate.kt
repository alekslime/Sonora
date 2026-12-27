package com.sonora.browse

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonora.components.ArtBackdrop
import com.sonora.components.PillButton
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.components.SonoraMark
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.rememberMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * First launch: a welcome on the drifting glass canvas, what SONORA is
 * in three lines, and the one permission it needs. The demo stays one
 * tap away so the app is fully explorable without the permission.
 */
@Composable
fun LibraryGateScreen(
    onAllowAccess: () -> Unit,
    onTryDemo: () -> Unit,
    modifier: Modifier = Modifier,
    /** Android stopped asking: access can only be turned on in settings. */
    deniedForGood: Boolean = false,
) {
    GateScaffold(
        kicker = "Welcome to Spindle",
        title = "Hear your own records",
        body = if (deniedForGood) {
            "Android won't ask again. Open Spindle's settings, tap Permissions, and allow Music and audio."
        } else {
            "Plays the music already on this phone. Allow audio access and it builds your library in seconds."
        },
        primaryLabel = if (deniedForGood) "Open settings" else "Allow access",
        onPrimary = onAllowAccess,
        secondaryLabel = "Try the demo first",
        onSecondary = onTryDemo,
        modifier = modifier,
        features = true,
    )
}

/** Permission granted, but no music files turned up on shared storage. */
@Composable
fun EmptyLibraryScreen(
    onRescan: () -> Unit,
    onTryDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GateScaffold(
        kicker = "No music found",
        title = "Your library is empty",
        body = "No playable audio turned up on this device. Copy some music onto the phone, then rescan, or explore the demo meanwhile.",
        primaryLabel = "Rescan",
        onPrimary = onRescan,
        secondaryLabel = "Try the demo",
        onSecondary = onTryDemo,
        modifier = modifier,
        breathing = false,
    )
}

/** Shown while a large library is being read (after the splash lets go). */
@Composable
fun LibraryLoadingScreen(modifier: Modifier = Modifier) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Box(modifier.fillMaxSize()) {
        ArtBackdrop(album = null, accent = null, ambient = true)
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SonoraMark(size = 96.dp)
            Spacer(Modifier.height(20.dp))
            Text("Reading your library", style = type.body, color = colors.ivoryDim)
        }
    }
}

@Composable
private fun GateScaffold(
    kicker: String,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    modifier: Modifier = Modifier,
    features: Boolean = false,
    breathing: Boolean = true,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    // Pieces rise into place one after another.
    val motion = rememberMotionEnabled()
    val steps = remember { List(4) { Animatable(if (motion) 0f else 1f) } }
    LaunchedEffect(Unit) {
        steps.forEachIndexed { i, step ->
            launch {
                delay(90L * i)
                step.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 220f))
            }
        }
    }
    fun Modifier.rise(i: Int) = graphicsLayer {
        val p = steps[i].value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 28.dp.toPx()
    }
    Box(modifier.fillMaxSize()) {
        ArtBackdrop(album = null, accent = null, ambient = true)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SonoraMark(Modifier.rise(0), size = 112.dp, breathing = breathing)
                Spacer(Modifier.height(28.dp))
                Column(
                    Modifier.rise(1).padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(kicker, style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
                    Spacer(Modifier.height(6.dp))
                    Text(title, style = type.display, color = colors.ivory, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text(body, style = type.body, color = colors.ivoryDim, textAlign = TextAlign.Center)
                }
                if (features) {
                    Spacer(Modifier.height(24.dp))
                    SheetGroup(Modifier.rise(2)) {
                        SheetRow(
                            icon = Icons.Filled.CloudOff,
                            title = "Offline, always",
                            subtitle = "No accounts, no tracking. Your music never leaves the phone.",
                        )
                        SheetDivider()
                        SheetRow(
                            icon = Icons.Filled.AutoAwesome,
                            title = "Liquid visualizer",
                            subtitle = "Hold three fingers anywhere to turn a song into light.",
                        )
                        SheetDivider()
                        SheetRow(
                            icon = Icons.Filled.Tune,
                            title = "Audio Studio",
                            subtitle = "Ten-band EQ, crossfade, gapless and volume levelling.",
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
                Column(Modifier.rise(3).padding(horizontal = 28.dp)) {
                    PillButton(primaryLabel, onPrimary, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    PillButton(secondaryLabel, onSecondary, Modifier.fillMaxWidth(), primary = false)
                }
            }
        }
    }
}
