package com.tuapp.tabatatrainer.ui.steps

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tuapp.tabatatrainer.data.steps.HealthConnectSteps
import com.tuapp.tabatatrainer.util.steps.DailySteps

/**
 * Spec 020, plan §5: sección «Pasos del día» de Ajustes. Permiso de Health Connect, meta del día y el botón para
 * poner el widget en la pantalla de inicio.
 */
@Composable
fun DailyStepsSettingsPanel() {
    val vm = hiltViewModel<DailyStepsViewModel>()
    val context = LocalContext.current
    val snapshot by vm.snapshot.collectAsState()
    val goal by vm.goal.collectAsState()
    val background by vm.backgroundAllowed.collectAsState()
    val widgets by vm.widgetsPlaced.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }

    val askPermission = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { vm.reload() }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Caption("Pasos del móvil (Samsung Health, por Health Connect) + bici: 1 vuelta de pedal = 2 pasos.")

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

        // Health Connect
        when (snapshot?.status) {
            HealthConnectSteps.Status.OK -> {
                Caption(
                    if (background) "Health Connect: permiso dado (también en segundo plano)."
                    else "Health Connect: permiso dado. Sin el de segundo plano, el widget solo trae los pasos " +
                        "del móvil al abrir la app."
                )
                if (!background) {
                    OutlinedButton(onClick = { askPermission.launch(HealthConnectSteps.PERMISSIONS) }) {
                        Text("Permitir leer en segundo plano")
                    }
                }
            }
            HealthConnectSteps.Status.NO_PERMISSION -> {
                Caption("Falta el permiso para leer los pasos del móvil.")
                OutlinedButton(onClick = { askPermission.launch(HealthConnectSteps.PERMISSIONS) }) {
                    Text("Dar permiso en Health Connect")
                }
                TextButton(onClick = { openHealthConnect(context) }) { Text("Abrir Health Connect") }
            }
            HealthConnectSteps.Status.NEEDS_UPDATE -> {
                Caption("Hay que actualizar Health Connect.")
                OutlinedButton(onClick = { openStore(context) }) { Text("Actualizar Health Connect") }
            }
            HealthConnectSteps.Status.NOT_AVAILABLE ->
                Caption("Health Connect no está en este móvil: solo se cuentan los pasos de la bici.")
            null -> Unit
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
        }) {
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

private fun openHealthConnect(context: Context) {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        "android.health.connect.action.HEALTH_HOME_SETTINGS"
    } else {
        "androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"
    }
    runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { Toast.makeText(context, "No se pudo abrir Health Connect", Toast.LENGTH_SHORT).show() }
}

private fun openStore(context: Context) {
    val uri = Uri.parse("market://details?id=${HealthConnectSteps.PROVIDER_PACKAGE}&url=healthconnect%3A%2F%2Fonboarding")
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { Toast.makeText(context, "No se pudo abrir la tienda", Toast.LENGTH_SHORT).show() }
}
