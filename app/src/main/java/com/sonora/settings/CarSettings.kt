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

/** "In the car": the cars and speakers Spindle plays on when they connect. */
@Composable
fun CarSettingsGroup(onOpenDriving: () -> Unit) {
    val context = LocalContext.current
    Spacer(Modifier.height(18.dp))
    if (!CarLink.supported(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        SheetGroup(title = "In the car") { DrivingRow(onOpenDriving) }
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
        onFailure = { Toast.makeText(context, "No Bluetooth devices found. Is Bluetooth on?", Toast.LENGTH_LONG).show() },
    )

    SheetGroup(title = "In the car") {
        DrivingRow(onOpenDriving)
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Bluetooth,
            title = "Play when connected",
            subtitle = if (devices.isEmpty()) {
                "Pick your car or speaker and Spindle carries on where you left off when it connects"
            } else {
                "Carries on where you left off when one of these connects"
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
                        Icon(Icons.Filled.Close, contentDescription = "Remove ${device.name}", tint = colors.ivory)
                    }
                },
            )
        }
        SheetDivider()
        SheetRow(
            icon = Icons.Filled.Add,
            title = if (devices.isEmpty()) "Choose a car or speaker" else "Add another",
            onClick = { add() },
        )
    }
}

@Composable
private fun DrivingRow(onOpenDriving: () -> Unit) {
    SheetRow(
        icon = Icons.Filled.DirectionsCar,
        title = "Driving mode",
        subtitle = "Big buttons and a swipe anywhere to skip",
        onClick = onOpenDriving,
        trailing = { Chevron() },
    )
}
