package com.sonora.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonora.components.rememberTapTick
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraShapes
import com.sonora.theme.field
import androidx.compose.foundation.layout.height

/**
 * Sleep timer picker: six preset lengths in a 3x2 grid and a quiet
 * cancel row while a timer runs. Picking a length starts [SleepTimer]
 * and closes the sheet through [onDone].
 */
@Composable
fun SleepSheet(
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    ) {
        Text("Sleep timer", style = type.headline, color = colors.ivory)
        Spacer(Modifier.height(4.dp))
        Text(
            if (SleepTimer.isActive) {
                "Music pauses in ${SleepTimer.format(SleepTimer.remainingMs)}."
            } else {
                "Pause playback automatically after:"
            },
            style = type.caption,
            color = colors.ivoryDim,
        )
        Spacer(Modifier.height(16.dp))
        SleepSheetPresets.chunked(3).forEach { rowMinutes ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowMinutes.forEach { minutes ->
                    SleepChip(
                        label = "$minutes min",
                        description = "Sleep in $minutes minutes",
                        onClick = {
                            tick()
                            SleepTimer.start(minutes)
                            onDone()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        if (SleepTimer.isActive) {
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(SonoraShapes.small)
                    .clickable(role = Role.Button, onClickLabel = "Turn off sleep timer") {
                        tick()
                        SleepTimer.cancel()
                        onDone()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Turn off timer",
                    style = type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.energy,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private val SleepSheetPresets get() = SleepTimer.presetMinutes

@Composable
private fun SleepChip(
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Box(
        modifier
            .heightIn(min = 52.dp)
            .clip(SonoraShapes.medium)
            .background(colors.field)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ivory,
        )
    }
}
