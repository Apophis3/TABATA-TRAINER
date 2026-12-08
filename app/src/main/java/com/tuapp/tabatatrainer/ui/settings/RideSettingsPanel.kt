package com.tuapp.tabatatrainer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tuapp.tabatatrainer.ui.components.ActivityLapToggleViewModel
import com.tuapp.tabatatrainer.ui.components.PulseZoneLines
import com.tuapp.tabatatrainer.ui.components.pulseAllowed
import com.tuapp.tabatatrainer.ui.components.tabataChipColors
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.ui.components.RawLogToggleViewModel
import com.tuapp.tabatatrainer.ui.components.RideSportToggleViewModel
import com.tuapp.tabatatrainer.util.laps.ActivityLapChip
import com.tuapp.tabatatrainer.util.laps.AutoLapDistance
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.LapCriterion
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ajustes de Ruta Libre (spec 012, R5): los mismos en la pantalla Ajustes y en la hoja del engranaje (T-03). Cada
 * toque se guarda al momento en las preferencias de siempre (las pastillas de «PREPARADO» leen lo mismo). Selectores
 * segmentados: se elige la opción, no se cicla. [rideRunning]: hay ruta en marcha o en pausa (D4).
 */
@Composable
fun RideSettingsPanel(rideRunning: Boolean, modifier: Modifier = Modifier) {
    val rawVm = hiltViewModel<RawLogToggleViewModel>()
    val lapsVm = hiltViewModel<ActivityLapToggleViewModel>()
    val sportVm = hiltViewModel<RideSportToggleViewModel>()
    val rawOn by rawVm.enabled.collectAsState()
    val lapCriterion by lapsVm.criterion.collectAsState()
    val lapSensitivity by lapsVm.sensitivity.collectAsState()
    val pulseZones by lapsVm.zones.collectAsState()
    val footAutoLap by lapsVm.footAutoLap.collectAsState()
    val bikeAutoLap by lapsVm.bikeAutoLap.collectAsState()
    val sportMode by sportVm.mode.collectAsState()

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Setting("Deporte", "Auto empieza a pie y pasa a Bici al pedalear.") {
            Options(
                RideSportMode.values().toList(), sportMode,
                { if (it == RideSportMode.AUTO) "Auto (a pie y bici)" else it.label }, sportVm::setMode
            )
        }
        Setting("Vueltas", "Cortan una vuelta al cambiar de actividad. Auto: a pie por Velocidad y en bici por Pulso.") {
            Options(
                LapCriterion.values().toList(), lapCriterion, { it.label }, lapsVm::setCriterion,
                isEnabled = { pulseAllowed(it, lapCriterion, pulseZones) }
            )
            Caption(ActivityLapChip.help(lapCriterion))
            PulseZoneLines(lapCriterion, pulseZones)
            Caption(ActivityLapChip.SENSITIVITY)
            Options(
                GaitSensitivity.values().toList(), lapSensitivity, { GaitCardFormatter.label(it) },
                lapsVm::setSensitivity, enabled = lapCriterion != LapCriterion.OFF
            )
        }
        // Spec 012, RF-5.4 (T-04b): una a pie y otra en bici; con la ruta en marcha se aplica desde la última vuelta
        Setting("Vuelta automática", "Una vuelta cada cierta distancia, con aviso del km. Apagada: ni vuelta ni aviso.") {
            Caption("A pie")
            Options(AutoLapDistance.values().toList(), footAutoLap, { it.label }, lapsVm::setFootAutoLap)
            Caption("Bici")
            Options(AutoLapDistance.values().toList(), bikeAutoLap, { it.label }, lapsVm::setBikeAutoLap)
        }
        RawLogSetting(rawOn, rideRunning, rawVm::setEnabled)
    }
}

@Composable
private fun RawLogSetting(on: Boolean, rideRunning: Boolean, onChange: (Boolean) -> Unit) {
    // Spec 022, P6: título en naranja, como los demás; atenuado si no se aplica hasta la próxima ruta
    val dim = TabataColors.Accent.copy(alpha = if (rideRunning) 0.5f else 1f)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Registro bruto (pruebas)", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold, color = dim)
            Caption(if (rideRunning) "Se aplica en la próxima ruta" else "Guarda los datos en crudo de la ruta")
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun Setting(title: String, help: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TabataColors.Accent)
        Caption(help)
        content()
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.7f))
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
