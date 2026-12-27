package com.sonora.settings

import android.app.Activity
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.theme.LocalSonoraColors
import com.sonora.i18n.tr
import com.sonora.R

/** tr(R.string.in_the_car): the cars and speakers Spindle plays on when they connect. */
@Composable
fun CarSettingsGroup(onOpenDriving: () -> Unit) {
    val context = LocalContext.current
    Spacer(Modifier.height(18.dp))
    if (!CarLink.supported(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        SheetGroup(title = tr(R.string.in_the_car)) { DrivingRow(onOpenDriving) }
        return
    }
    val colors = LocalSonoraColors.current
    var devices by remember { mutableStateOf(CarLink.devices(context)) }
    fun refresh() {
        devices = CarLink.devices(context)
    }
    LaunchedEffect(Unit) { CarLink.listenToAll(context) }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) CarLink.chosen(context, result.data)
        refresh()
    }
    fun add() = CarLink.pick(
        context,
        onChooser = { chooser.launch(IntentSenderRequest.Builder(it).build()) },
        onFailure = { Toast.makeText(context, tr(R.string.no_bluetooth), Toast.LENGTH_LONG).show() },
    )

    SheetGroup(title = tr(R.string.in_the_car)) {
        DrivingRow(onOpenDriving)
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Bluetooth,
            title = tr(R.string.play_when_connected),
            subtitle = if (devices.isEmpty()) {
                tr(R.string.play_when_connected_hint)
            } else {
                tr(R.string.play_when_connected_on)
            },
            onClick = { add() },
        )
        devices.forEach { device ->
            SheetDivider()
            SheetRow(
                icon = Icons.Filled.Speaker,
                title = device.name,
                trailing = {
                    IconButton(onClick = {
                        CarLink.remove(context, device)
                        refresh()
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = tr(R.string.remove_x, device.name), tint = colors.ivory)
                    }
                },
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Add,
            title = if (devices.isEmpty()) tr(R.string.choose_car) else tr(R.string.add_another),
            onClick = { add() },
        )
    }
}

@Composable
private fun DrivingRow(onOpenDriving: () -> Unit) {
    SheetRow(
        icon = Icons.Filled.DirectionsCar,
        title = tr(R.string.driving_mode),
        subtitle = tr(R.string.driving_mode_settings_hint),
        onClick = onOpenDriving,
        trailing = { Chevron() },
    )
}
