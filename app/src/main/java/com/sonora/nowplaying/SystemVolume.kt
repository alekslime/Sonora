package com.sonora.nowplaying

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

/** Media volume as a 0..1 fraction that follows the hardware keys. */
@Stable
class SystemVolume(private val audio: AudioManager) {
    private val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var fraction by mutableFloatStateOf(read())
        private set

    fun read(): Float = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()

    fun refresh() {
        fraction = read()
    }

    /** Sets the stream to the nearest step; the slider shows the exact drag. */
    fun set(value: Float) {
        val step = (value.coerceIn(0f, 1f) * max).roundToInt()
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0) }
        fraction = step / max.toFloat()
    }
}

/**
 * Media volume, kept in step with the volume keys through the settings
 * observer the system updates on every change (no broadcast flags).
 */
@Composable
fun rememberSystemVolume(): SystemVolume {
    val context = LocalContext.current
    val volume = remember {
        SystemVolume(context.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
    }
    DisposableEffect(volume) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = volume.refresh()
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        volume.refresh()
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return volume
}
