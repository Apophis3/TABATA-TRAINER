package com.tuapp.tabatatrainer.ui.steps

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tuapp.tabatatrainer.sensor.IdleCadenceListener
import com.tuapp.tabatatrainer.service.PedometerService
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.util.steps.DailySteps

/**
 * Spec 020, plan §5 (spec 021, plan §3): sección «Pasos del día» de Ajustes. Interruptor del podómetro propio,
 * interruptor de la bici sin sesión (spec 023, P7), meta del día y el botón para poner el widget en la pantalla de
 * inicio.
 */
@Composable
fun DailyStepsSettingsPanel() {
    val vm = hiltViewModel<DailyStepsViewModel>()
    val context = LocalContext.current
    val snapshot by vm.snapshot.collectAsState()
    val goal by vm.goal.collectAsState()
    val pedometerOn by vm.pedometerEnabled.collectAsState()
    val bikeOn by vm.bikeEnabled.collectAsState()
    val widgets by vm.widgetsPlaced.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }

    // Spec 021, P3: el podómetro necesita el permiso de actividad física (desde Android 10)
    val askActivityPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.setPedometerEnabled(true)
        } else {
            Toast.makeText(
                context, "Sin el permiso de actividad física no se pueden contar los pasos", Toast.LENGTH_LONG
            ).show()
        }
    }

    // Spec 023, P7: la escucha del cadenciómetro necesita el permiso de Bluetooth (desde Android 12)
    val askBluetoothPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.setBikeEnabled(true)
        } else {
            Toast.makeText(
                context, "Sin el permiso de Bluetooth no se puede escuchar el cadenciómetro", Toast.LENGTH_LONG
            ).show()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Caption("Pasos caminando (los cuenta la app con el sensor del móvil) + bici: 1 vuelta de pedal = 2 pasos.")

        snapshot?.let { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepsRing(s.progress, 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(DailySteps.format(s.total), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Caption(detailLine(s).replace('\n', ' ').replace(" meta", " · meta"))
                }
            }
        }

        // Spec 021, P3: podómetro propio todo el día
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Contar pasos todo el día", fontWeight = FontWeight.Medium)
                Caption(
                    if (pedometerOn) "Aviso fijo «Contando pasos» en la barra. Vuelve a arrancar solo al encender el móvil."
                    else "Apagado: no se cuentan los pasos caminando."
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = pedometerOn,
                onCheckedChange = { on ->
                    if (on && !PedometerService.hasPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    ) {
                        askActivityPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        vm.setPedometerEnabled(on)
                    }
                },
            )
        }

        // Spec 023, P7: bici sin sesión (vive en el servicio del podómetro)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Contar la bici sin abrir sesión", fontWeight = FontWeight.Medium)
                Caption(
                    when {
                        !pedometerOn -> "Necesita «Contar pasos todo el día» encendido."
                        bikeOn -> "Con el cadenciómetro Bluetooth memorizado: al pedalear se conecta solo."
                        else -> "Apagado: la bici solo cuenta con un Tabata o una Ruta libre."
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = bikeOn && pedometerOn,
                enabled = pedometerOn,
                onCheckedChange = { on ->
                    if (on && !IdleCadenceListener.hasBluetoothPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ) {
                        askBluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                        vm.setBikeEnabled(on)
                    }
                },
            )
        }

        GoalField(goal, vm::setGoal)

        Caption(
            if (widgets > 0) "Widget puesto en la pantalla de inicio ($widgets)."
            else "El widget muestra los pasos de hoy en la pantalla de inicio, como el de Samsung Health."
        )
        OutlinedButton(onClick = {
            if (!vm.requestPinWidget()) {
                Toast.makeText(
                    context,
                    "Este inicio no deja ponerlo desde aquí: mantén pulsada la pantalla de inicio → Widgets → " +
                        "Tabata Trainer → Pasos del día",
                    Toast.LENGTH_LONG
                ).show()
            }
        }, border = BorderStroke(1.dp, TabataColors.Accent)) { // Spec 022, P6
            Icon(Icons.Default.Widgets, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Poner el widget en la pantalla de inicio")
        }
    }
}

@Composable
private fun GoalField(goal: Int, onSave: (Int) -> Boolean) {
    var text by rememberSaveable { mutableStateOf(goal.toString()) }
    var error by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(goal) { text = goal.toString() }
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        onValueChange = { new -> text = new.filter(Char::isDigit).take(6); error = false },
        label = { Text("Meta de pasos del día") },
        singleLine = true,
        isError = error,
        supportingText = if (error) {
            { Text("Entre ${DailySteps.format(DailySteps.MIN_GOAL.toLong())} y ${DailySteps.format(DailySteps.MAX_GOAL.toLong())}") }
        } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            val ok = text.toIntOrNull()?.let(onSave) ?: false
            error = !ok
            if (ok) focus.clearFocus()
        }),
    )
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
