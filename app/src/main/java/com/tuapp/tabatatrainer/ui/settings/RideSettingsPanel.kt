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
import com.tuapp.tabatatrainer.ui.components.RawLogToggleViewModel
import com.tuapp.tabatatrainer.ui.components.RideSportToggleViewModel
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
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
    val footMode by lapsVm.mode.collectAsState()
    val bikeMode by lapsVm.bikeMode.collectAsState()
    val bikeSensitivity by lapsVm.bikeSensitivity.collectAsState()
    val sportMode by sportVm.mode.collectAsState()

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Setting("Deporte", "Auto empieza a pie y pasa a Bici al pedalear.") {
            Options(
                RideSportMode.values().toList(), sportMode,
                { if (it == RideSportMode.AUTO) "Auto (a pie y bici)" else it.label }, sportVm::setMode
            )
        }
        Setting("Vueltas a pie", "Corta una vuelta al pasar de andar a correr o a parado.") {
            Options(ActivityLapMode.values().toList(), footMode, { it.label }, lapsVm::setMode)
        }
        Setting("Vueltas en bici", "Criterio para cortar las vueltas en bici.") {
            Options(BikeLapMode.values().toList(), bikeMode, { it.label }, lapsVm::setBikeMode)
            Caption("Sensibilidad")
            Options(
                GaitSensitivity.values().toList(), bikeSensitivity, { GaitCardFormatter.label(it) },
                lapsVm::setBikeSensitivity, enabled = bikeMode != BikeLapMode.OFF
            )
        }
        RawLogSetting(rawOn, rideRunning, rawVm::setEnabled)
    }
}

@Composable
private fun RawLogSetting(on: Boolean, rideRunning: Boolean, onChange: (Boolean) -> Unit) {
    val dim = LocalContentColor.current.copy(alpha = if (rideRunning) 0.5f else 1f)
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
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
