package com.tuapp.tabatatrainer.ui.components

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
import android.location.LocationManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.tuapp.tabatatrainer.util.RadioWarning
import com.tuapp.tabatatrainer.util.RadioWarningChoice
import com.tuapp.tabatatrainer.util.RadioWarningOutcome
import com.tuapp.tabatatrainer.util.RadioWarningStep

private const val TAG = "RadioWarning"

/**
 * Spec 014: devuelve el «Iniciar» que hay que usar en lugar de [start]. Con [requireGps] (Ruta Libre, D7) y la
 * ubicación apagada, primero un aviso de GPS. Después, si no hay Bluetooth ni pincho ANT+ (D1), dos avisos (D3).
 * «Activar GPS» / «Activar Bluetooth» lo piden al sistema y, si queda encendido, se sigue solo (D4, D7).
 * Con todo listo llama a [start] sin más (RF-1.3). Pinta sus ventanas donde se llame.
 */
@Composable
fun rememberRadioGuardedStart(requireGps: Boolean = false, start: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentStart by rememberUpdatedState(start)
    var step by remember { mutableStateOf(RadioWarningStep.NONE) }

    fun applyOutcome(outcome: RadioWarningOutcome) {
        step = outcome.step
        when (outcome.step) {
            RadioWarningStep.GPS -> Log.i(TAG, "Iniciar: sin GPS → aviso GPS")
            RadioWarningStep.FIRST -> Log.i(TAG, "Iniciar: sin Bluetooth ni ANT+ → aviso 1")
            RadioWarningStep.SECOND -> Log.i(TAG, "Iniciar: sin Bluetooth ni ANT+ → aviso 2")
            RadioWarningStep.NONE -> Unit
        }
        if (outcome.startNow) currentStart()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (isBluetoothOn(context)) {
            Log.i(TAG, "Iniciar: Bluetooth activado, iniciada")
            currentStart()
        } else {
            Log.i(TAG, "Iniciar: Bluetooth sin activar, no se inicia")
        }
    }

    // D7: al volver de la petición de ubicación (ventana de Play o ajustes) se mira de nuevo si está encendida
    fun onGpsRequestDone() {
        if (isLocationOn(context)) {
            Log.i(TAG, "Iniciar: GPS activado")
            applyOutcome(RadioWarning.afterGps(isBluetoothOn(context), isAntStickPlugged(context)))
        } else {
            Log.i(TAG, "Iniciar: GPS sin activar, no se inicia")
        }
    }

    val resolveGpsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        onGpsRequestDone()
    }
    val gpsSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        onGpsRequestDone()
    }

    fun openLocationSettings() {
        try {
            gpsSettingsLauncher.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        } catch (e: Exception) {
            Log.w(TAG, "Iniciar: no se pudieron abrir los ajustes de ubicación (${e.message})")
        }
    }

    /** D7: ventana del sistema de Google Play para encender la ubicación; si no se puede, los ajustes */
    fun requestGps() {
        val request = LocationSettingsRequest.Builder()
            .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L).build())
            .setAlwaysShow(true)
            .build()
        try {
            LocationServices.getSettingsClient(context).checkLocationSettings(request)
                .addOnSuccessListener { onGpsRequestDone() }
                .addOnFailureListener { e ->
                    if (e is ResolvableApiException) {
                        try {
                            resolveGpsLauncher.launch(IntentSenderRequest.Builder(e.resolution).build())
                        } catch (ex: Exception) {
                            Log.w(TAG, "Iniciar: no se pudo abrir la ventana de ubicación (${ex.message})")
                            openLocationSettings()
                        }
                    } else {
                        openLocationSettings()
                    }
                }
        } catch (e: Exception) {   // sin Google Play Services
            Log.w(TAG, "Iniciar: no se pudo pedir la ubicación (${e.message})")
            openLocationSettings()
        }
    }

    fun choose(choice: RadioWarningChoice) {
        val outcome = RadioWarning.next(step, choice, isBluetoothOn(context), isAntStickPlugged(context))
        if (choice == RadioWarningChoice.START_WITHOUT_GPS) Log.i(TAG, "Iniciar: sigue sin GPS")
        if (outcome.startNow && step == RadioWarningStep.SECOND) Log.i(TAG, "Iniciar: iniciada sin sensores")
        applyOutcome(outcome)
        if (outcome.requestGps) requestGps()
        if (outcome.requestBluetooth) {
            try {
                enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (e: Exception) {   // sin permiso BLUETOOTH_CONNECT o sin actividad que lo atienda
                Log.w(TAG, "Iniciar: no se pudo pedir el Bluetooth (${e.message})")
            }
        }
    }

    when (step) {
        RadioWarningStep.GPS -> AlertDialog(
            onDismissRequest = { choose(RadioWarningChoice.CANCEL) },
            title = { Text(RadioWarning.GPS_TITLE) },
            text = { Text(RadioWarning.GPS_TEXT) },
            confirmButton = {
                WarningButtons(
                    RadioWarning.ENABLE_GPS to RadioWarningChoice.ENABLE_GPS,
                    RadioWarning.START_WITHOUT_GPS to RadioWarningChoice.START_WITHOUT_GPS,
                    ::choose
                )
            }
        )
        RadioWarningStep.FIRST -> AlertDialog(
            onDismissRequest = { choose(RadioWarningChoice.CANCEL) },
            title = { Text(RadioWarning.FIRST_TITLE) },
            text = { Text(RadioWarning.FIRST_TEXT) },
            confirmButton = {
                WarningButtons(
                    RadioWarning.ENABLE_BLUETOOTH to RadioWarningChoice.ENABLE_BLUETOOTH,
                    RadioWarning.START_WITHOUT_SENSORS to RadioWarningChoice.START_WITHOUT_SENSORS,
                    ::choose
                )
            }
        )
        RadioWarningStep.SECOND -> AlertDialog(
            onDismissRequest = { choose(RadioWarningChoice.CANCEL) },
            title = { Text(RadioWarning.SECOND_TITLE) },
            text = { Text(RadioWarning.SECOND_TEXT) },
            confirmButton = {
                WarningButtons(
                    RadioWarning.ENABLE_BLUETOOTH to RadioWarningChoice.ENABLE_BLUETOOTH,
                    RadioWarning.START_ANYWAY to RadioWarningChoice.START_WITHOUT_SENSORS,
                    ::choose
                )
            }
        )
        RadioWarningStep.NONE -> Unit
    }

    return {
        applyOutcome(
            RadioWarning.onStartPressed(
                gpsRequired = requireGps,
                locationOn = isLocationOn(context),
                bluetoothOn = isBluetoothOn(context),
                antStickPlugged = isAntStickPlugged(context)
            )
        )
    }
}

/**
 * Spec 014, D6: los tres botones uno debajo de otro y a todo el ancho: el de activar (relleno), justo debajo el de
 * iniciar sin (con borde) y «Cancelar».
 */
@Composable
private fun WarningButtons(
    enable: Pair<String, RadioWarningChoice>,
    startWithout: Pair<String, RadioWarningChoice>,
    onChoice: (RadioWarningChoice) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onChoice(enable.second) }, modifier = Modifier.fillMaxWidth()) {
            Text(enable.first)
        }
        OutlinedButton(onClick = { onChoice(startWithout.second) }, modifier = Modifier.fillMaxWidth()) {
            Text(startWithout.first)
        }
        TextButton(onClick = { onChoice(RadioWarningChoice.CANCEL) }, modifier = Modifier.fillMaxWidth()) {
            Text(RadioWarning.CANCEL)
        }
    }
}

private fun isLocationOn(context: Context): Boolean =
    (context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager)
        ?.let { LocationManagerCompat.isLocationEnabled(it) } == true

private fun isBluetoothOn(context: Context): Boolean =
    (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true

private fun isAntStickPlugged(context: Context): Boolean = try {
    (context.getSystemService(Context.USB_SERVICE) as? UsbManager)?.deviceList?.values
        ?.any { RadioWarning.isAntStick(it.vendorId) } == true
} catch (e: Exception) {
    false
}
