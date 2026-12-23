package com.sonora.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * M0 motion principles: motion communicates physicality and state changes.
 * Settling uses a slightly underdamped spring so movement feels weighty;
 * screen transitions are short fades, never playful.
 */
object SonoraMotion {
    /** Snap-to-selection and programmatic selection. */
    fun <T> settle() = spring<T>(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = 0.86f,
    )

    /** Selection emphasis, scrim and control fades. */
    fun <T> gentle(durationMillis: Int = 260) = tween<T>(
        durationMillis = durationMillis,
        easing = EmphasisEasing,
    )

    /** Screen enter/exit (mini-player and overlays). */
    const val SCREEN_MILLIS = 220

    /** Tab-to-tab cross-fade: fast enough to feel instant. */
    const val TAB_MILLIS = 120

    /** Push/pop of detail pages and the player. */
    const val PUSH_MILLIS = 200

    val EmphasisEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.2f, 1.0f)
}

/**
 * False when the user turned animations off (developer options or the
 * accessibility "Remove animations" switch, which zeroes the same
 * scale). Decorative motion checks this and snaps instead.
 */
@Composable
fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) != 0f
    }
}
