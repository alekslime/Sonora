package com.sonora.studio

import android.media.AudioDeviceInfo
import android.media.AudioManager
import com.sonora.R
import com.sonora.i18n.tr

/**
 * M4 output-route readout. Listing local output devices needs no
 * permission; failures degrade to an empty list, never a crash.
 */
object OutputRoutes {
    fun current(audioManager: AudioManager): List<String> {
        return try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .filter { it.isSink }
                .map { localName(it.type) }
                .distinct()
                .ifEmpty { listOf(tr(R.string.unknown_output)) }
        } catch (_: Exception) {
            listOf(tr(R.string.unknown_output))
        }
    }

    /** [typeName] in the phone's language, for the screen. */
    fun localName(type: Int): String {
        val english = typeName(type)
        return LOCAL[english]?.let { tr(it) } ?: english
    }

    private val LOCAL = mapOf(
        "Phone speaker" to R.string.out_speaker,
        "Earpiece" to R.string.out_earpiece,
        "Wired headset" to R.string.out_wired_headset,
        "Wired headphones" to R.string.out_wired_headphones,
        "Bluetooth audio" to R.string.out_bt_audio,
        "Bluetooth voice" to R.string.out_bt_voice,
        "BLE headset" to R.string.out_ble_headset,
        "BLE speaker" to R.string.out_ble_speaker,
        "USB audio" to R.string.out_usb_audio,
        "USB headset" to R.string.out_usb_headset,
        "Dock" to R.string.out_dock,
        "Audio output" to R.string.out_audio,
    )

    /** Human name for an [AudioDeviceInfo] type, in English. Pure and tested. */
    fun typeName(type: Int): String {
        return when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone speaker"
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth audio"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth voice"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE headset"
            AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE speaker"
            AudioDeviceInfo.TYPE_USB_DEVICE -> "USB audio"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB headset"
            AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            AudioDeviceInfo.TYPE_DOCK -> "Dock"
            AudioDeviceInfo.TYPE_FM -> "FM"
            else -> "Audio output"
        }
    }
}
