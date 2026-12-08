package com.tuapp.tabatatrainer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.tabatatrainer.util.laps.ActivityLapChip
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.LapCriterion
import com.tuapp.tabatatrainer.util.laps.PulseZones
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ventana «Vueltas por actividad» (spec 012, RF-5.2): un criterio y una sensibilidad para a pie y bici.
 * Cada toque se guarda al momento; «Listo» solo la cierra. Textos de [ActivityLapChip].
 * Pulso (spec 013): solo se puede elegir con [zones] (FC máx o fecha de nacimiento en el Perfil); elegido, enseña las
 * seis zonas en lpm ([PulseZoneLines]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityLapDialog(
    sportMode: RideSportMode,
    criterion: LapCriterion,
    sensitivity: GaitSensitivity,
    zones: PulseZones?,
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
                Options(
                    LapCriterion.values().toList(), criterion, { it.label }, onCriterion,
                    isEnabled = { pulseAllowed(it, criterion, zones) }
                )
                Caption(ActivityLapChip.help(criterion))
                PulseZoneLines(criterion, zones)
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

/** Pulso se puede elegir con zonas; si ya está elegido sin zonas, sigue activo para poder cambiarlo */
fun pulseAllowed(option: LapCriterion, selected: LapCriterion, zones: PulseZones?): Boolean =
    option != LapCriterion.PULSE || zones != null || selected == LapCriterion.PULSE

/**
 * Spec 013, RF-1.3: con Pulso (o Auto, que en bici va por Pulso: spec 012, RF-5.2 bis) elegido, las seis zonas en lpm
 * para comprobarlas; sin zonas, qué falta en el Perfil (en rojo solo con Pulso: Auto cae a Velocidad). Con los demás,
 * nada. La usan esta ventana y `RideSettingsPanel`.
 */
@Composable
fun PulseZoneLines(criterion: LapCriterion, zones: PulseZones?) {
    if (zones == null) {
        Text(
            ActivityLapChip.PULSE_NEEDS_PROFILE,
            style = MaterialTheme.typography.bodySmall,
            color = if (criterion == LapCriterion.PULSE) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    if (criterion != LapCriterion.PULSE && criterion != LapCriterion.AUTO) return
    // Spec 022, P7: cada zona con su punto de color, como la tabla de Ajustes → Zonas
    PulseZones.ZONES.forEach { zone ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(zoneColor(zone) ?: Color.Gray, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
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
                enabled = enabled && isEnabled(option),
                colors = tabataChipColors()
            )
        }
    }
}
