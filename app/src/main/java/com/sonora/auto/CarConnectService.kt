package com.sonora.auto

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.annotation.RequiresApi
import com.sonora.playback.PlaybackHub
import com.sonora.playback.SessionResume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Android binds this when a car or speaker picked in Settings connects
 * (Companion Device Manager). Being a companion app is also what lets
 * Spindle start playback from the background on Android 12 and later.
 */
@RequiresApi(Build.VERSION_CODES.S)
class CarConnectService : CompanionDeviceService() {

    @Deprecated("Android 13 calls the AssociationInfo version, which lands here too")
    override fun onDeviceAppeared(address: String) = CarStart.deviceConnected(this)

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceAppeared(associationInfo: AssociationInfo) = CarStart.deviceConnected(this)

    @Deprecated("See onDeviceAppeared")
    override fun onDeviceDisappeared(address: String) = Unit

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onDeviceDisappeared(associationInfo: AssociationInfo) = Unit
}

/** Process-wide, so a quick unbind cannot cancel a pending start. */
object CarStart {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pending: Job? = null
    private var lastStartMs: Long? = null

    fun deviceConnected(context: Context) {
        if (pending?.isActive == true) return
        val app = context.applicationContext
        pending = scope.launch {
            // Bluetooth audio needs a few seconds after the link comes up.
            val until = SystemClock.elapsedRealtime() + CarStartPolicy.SETTLE_MS
            while (SystemClock.elapsedRealtime() < until) {
                val now = SystemClock.elapsedRealtime()
                if (PlaybackHub.isPlaying.value) return@launch
                if (CarStartPolicy.shouldStart(false, bluetoothOutput(app), now, lastStartMs)) {
                    if (SessionResume.last(app)) lastStartMs = now
                    return@launch
                }
                delay(750)
            }
        }
    }

    private fun bluetoothOutput(context: Context): Boolean {
        val audio = context.getSystemService(AudioManager::class.java) ?: return false
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }
}
