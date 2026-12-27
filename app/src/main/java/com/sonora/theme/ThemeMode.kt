package com.sonora.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sonora.i18n.tr
import com.sonora.R

/** M15 appearance mode. */
enum class ThemeMode(private val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
    ;

    val label: String get() = tr(labelRes)
}

/** In-memory theme store; persisted alongside the other prefs. */
object ThemeStore {
    var mode by mutableStateOf(ThemeMode.SYSTEM)
        private set

    fun replace(mode: ThemeMode) {
        this.mode = mode
    }

    fun cycle() {
        mode = when (mode) {
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
        }
    }
}
