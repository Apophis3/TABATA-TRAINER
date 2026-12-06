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
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.LapCriterion
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ventana «Vueltas por actividad» (spec 012, RF-5.2): un criterio y una sensibilidad para a pie y bici.
 * Cada toque se guarda al momento; «Listo» solo la cierra. Textos de [ActivityLapChip].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityLapDialog(
    sportMode: RideSportMode,
    criterion: LapCriterion,
    sensitivity: GaitSensitivity,
    onCriterion: (LapCriterion) -> Unit,
    onSensitivity: (GaitSensitivity) -> Unit,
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
                SectionTitle(ActivityLapChip.CRITERION)
                Options(LapCriterion.values().toList(), criterion, { it.label }, onCriterion)
                Caption(ActivityLapChip.help(criterion))
                SectionTitle(ActivityLapChip.SENSITIVITY)
                Options(
                    GaitSensitivity.values().toList(), sensitivity, { GaitCardFormatter.label(it) },
                    onSensitivity, enabled = criterion != LapCriterion.OFF
                )
                if (sportMode == RideSportMode.AUTO) Caption(ActivityLapChip.AUTO_NOTE)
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
