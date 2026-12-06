package com.tuapp.tabatatrainer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tuapp.tabatatrainer.util.laps.ActivityLapChip
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.FootLapCriterion
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.HrZones
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ventana «Vueltas por actividad» (spec 011, RF-7.5, D16): lo del deporte elegido (a pie, en bici o las dos en Auto).
 * Cada toque se guarda al momento; «Listo» solo la cierra. Qué secciones salen lo decide [ActivityLapChip].
 *
 * Spec 013 (decisión del agente, 2026-12-04, antes de la pantalla Ajustes de la 012): a pie, «Criterio» Andar-correr /
 * Zonas; en bici, «Zonas» entre los criterios; y, al final, la FC de R3+ con las seis zonas en lpm (RF-1.1, RF-1.3).
 * Sin FC de R3+, «Zonas» no se puede elegir (RF-3.3).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityLapDialog(
    sportMode: RideSportMode,
    footMode: ActivityLapMode,
    bikeMode: BikeLapMode,
    bikeSensitivity: GaitSensitivity,
    footCriterion: FootLapCriterion,
    r3PlusHr: Int?,
    onFootMode: (ActivityLapMode) -> Unit,
    onFootCriterion: (FootLapCriterion) -> Unit,
    onR3PlusHr: (Int?) -> Unit,
    onBikeMode: (BikeLapMode) -> Unit,
    onBikeSensitivity: (GaitSensitivity) -> Unit,
    onDismiss: () -> Unit
) {
    val zonesAllowed = r3PlusHr != null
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
                    Caption(ActivityLapChip.FOOT_CRITERION)
                    Options(
                        FootLapCriterion.values().toList(), footCriterion, { it.label }, onFootCriterion,
                        isEnabled = { it != FootLapCriterion.ZONES || zonesAllowed }
                    )
                    Caption(ActivityLapChip.FOOT_SENSITIVITY)
                    Options(ActivityLapMode.values().toList(), footMode, { it.label }, onFootMode)
                }
                if (ActivityLapChip.showsBike(sportMode)) {
                    SectionTitle(ActivityLapChip.BIKE_SECTION)
                    Caption(ActivityLapChip.BIKE_CRITERION)
                    Options(
                        BikeLapMode.values().toList(), bikeMode, { it.label }, onBikeMode,
                        isEnabled = { it != BikeLapMode.ZONES || zonesAllowed }
                    )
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
                HeartRateSection(r3PlusHr, onR3PlusHr)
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

/**
 * Spec 013, RF-1.1 / RF-1.3: FC de R3+ (se guarda al escribir un valor válido, 120–230; vacío la borra) y, con ella,
 * las seis zonas en lpm para comprobarlas.
 */
@Composable
private fun HeartRateSection(r3PlusHr: Int?, onR3PlusHr: (Int?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(r3PlusHr?.toString() ?: "") }
    SectionTitle(ActivityLapChip.HR_SECTION)
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(3)
            text = digits
            val value = digits.toIntOrNull()
            when {
                digits.isEmpty() -> onR3PlusHr(null)
                value != null && HrZones.isValid(value) -> onR3PlusHr(value)
            }
        },
        label = { Text(ActivityLapChip.R3_PLUS_FIELD) },
        suffix = { Text("lpm") },
        singleLine = true,
        isError = text.isNotEmpty() && text.toIntOrNull()?.let { HrZones.isValid(it) } != true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
    Caption(ActivityLapChip.R3_PLUS_HELP)
    val zones = r3PlusHr?.let { HrZones(it) }
    if (zones == null) {
        Caption(ActivityLapChip.ZONES_NEED_HR)
    } else {
        HrZones.ZONES.forEach { zone ->
            Text(zones.rangeLabel(zone), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Options(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
    isEnabled: (T) -> Boolean = { true }
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                enabled = enabled && isEnabled(option)
            )
        }
    }
}
