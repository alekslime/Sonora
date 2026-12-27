package com.sonora.settings

import android.bluetooth.BluetoothDevice
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi

/** A car or speaker Spindle plays on when it connects. */
data class CarDevice(val id: Int, val address: String, val name: String)

/**
 * The cars and speakers picked for "Play when connected", kept by
 * Android's Companion Device Manager (Android 12 and later): the system
 * chooser picks one, and Android wakes [com.sonora.auto.CarConnectService]
 * when it connects. Nothing is stored by Spindle itself.
 */
object CarLink {

    fun supported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)

    @RequiresApi(Build.VERSION_CODES.S)
    private fun cdm(context: Context) = context.getSystemService(CompanionDeviceManager::class.java)

    @RequiresApi(Build.VERSION_CODES.S)
    fun devices(context: Context): List<CarDevice> = runCatching {
        val cdm = cdm(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            cdm.myAssociations.mapNotNull { a ->
                val address = a.deviceMacAddress?.toString()?.uppercase() ?: return@mapNotNull null
                CarDevice(a.id, address, a.displayName?.toString()?.ifBlank { null } ?: address)
            }
        } else {
            @Suppress("DEPRECATION")
            cdm.associations.map { CarDevice(-1, it.uppercase(), it.uppercase()) }
        }
    }.getOrDefault(emptyList())

    /** Opens Android's device chooser; [onChooser] gets the screen to launch. */
    @RequiresApi(Build.VERSION_CODES.S)
    fun pick(context: Context, onChooser: (IntentSender) -> Unit, onFailure: () -> Unit) {
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().build())
            .setSingleDevice(false)
            .build()
        val callback = object : CompanionDeviceManager.Callback() {
            @Deprecated("Android 13 forwards onAssociationPending here")
            override fun onDeviceFound(chooserLauncher: IntentSender) = onChooser(chooserLauncher)
            override fun onFailure(error: CharSequence?) = onFailure()
        }
        runCatching {
            @Suppress("DEPRECATION")
            cdm(context).associate(request, callback, null)
        }.onFailure { onFailure() }
    }

    /** After the chooser: start listening for the new device. */
    @RequiresApi(Build.VERSION_CODES.S)
    fun chosen(context: Context, data: Intent?) {
        val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data?.getParcelableExtra(CompanionDeviceManager.EXTRA_ASSOCIATION, AssociationInfo::class.java)
                ?.deviceMacAddress?.toString()
        } else {
            @Suppress("DEPRECATION")
            data?.getParcelableExtra<BluetoothDevice>(CompanionDeviceManager.EXTRA_DEVICE)?.address
        }
        address?.let { observe(context, it) }
        listenToAll(context)
    }

    /** Makes sure every picked device is watched; safe to repeat. */
    fun listenToAll(context: Context) {
        if (!supported(context)) return
        devices(context).forEach { observe(context, it.address) }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun remove(context: Context, device: CarDevice) {
        runCatching {
            val cdm = cdm(context)
            @Suppress("DEPRECATION")
            cdm.stopObservingDevicePresence(device.address)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && device.id >= 0) {
                cdm.disassociate(device.id)
            } else {
                @Suppress("DEPRECATION")
                cdm.disassociate(device.address)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun observe(context: Context, address: String) {
        @Suppress("DEPRECATION")
        runCatching { cdm(context).startObservingDevicePresence(address) }
    }
}
