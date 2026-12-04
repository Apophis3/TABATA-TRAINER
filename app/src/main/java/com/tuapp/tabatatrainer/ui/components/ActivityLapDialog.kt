package com.tuapp.tabatatrainer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.tabatatrainer.util.laps.ActivityLapChip
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ventana «Vueltas por actividad» (spec 011, RF-7.5, D16): lo del deporte elegido (a pie, en bici o las dos en Auto).
 * Cada toque se guarda al momento; «Listo» solo la cierra. Qué secciones salen lo decide [ActivityLapChip].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityLapDialog(
    sportMode: RideSportMode,
    footMode: ActivityLapMode,
    bikeMode: BikeLapMode,
    bikeSensitivity: GaitSensitivity,
    onFootMode: (ActivityLapMode) -> Unit,
    onBikeMode: (BikeLapMode) -> Unit,
    onBikeSensitivity: (GaitSensitivity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(ActivityLapChip.TITLE) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (ActivityLapChip.showsFoot(sportMode)) {
                    SectionTitle(ActivityLapChip.FOOT_SECTION)
                    Options(ActivityLapMode.values().toList(), footMode, { it.label }, onFootMode)
                }
                if (ActivityLapChip.showsBike(sportMode)) {
                    SectionTitle(ActivityLapChip.BIKE_SECTION)
                    Caption(ActivityLapChip.BIKE_CRITERION)
                    Options(BikeLapMode.values().toList(), bikeMode, { it.label }, onBikeMode)
                    Caption(ActivityLapChip.BIKE_SENSITIVITY)
                    Options(
                        GaitSensitivity.values().toList(), bikeSensitivity, { GaitCardFormatter.label(it) },
                        onBikeSensitivity, enabled = bikeMode != BikeLapMode.OFF
                    )
                }
                if (sportMode == RideSportMode.AUTO) {
                    Text(
                        ActivityLapChip.AUTO_NOTE,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Listo") } }
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Options(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                enabled = enabled
            )
        }
    }
}
