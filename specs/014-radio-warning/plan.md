# Plan 014 — Aviso antes de Iniciar sin Bluetooth ni pincho ANT+

## Impacto (Claves 2 y 3)
- Sin dependencias nuevas (`activity-compose` ya está: `rememberLauncherForActivityResult`), sin Room, sin
  `NavGraph.kt`, sin cambios en `FreeRideService`, `WorkoutService` ni `SensorManager`: todo pasa en la pantalla
  **antes** de llamar a `startRide()` / `startWorkout()`. Si no hay aviso, la llamada es la misma de siempre.
- El permiso `BLUETOOTH_CONNECT` (Android 12+) ya lo pide `MainActivity`; `BluetoothAdapter.ACTION_REQUEST_ENABLE`
  lo necesita. Si falla al abrir la petición, se registra en Logcat y no se cae.

## Código
- `util/RadioWarning.kt` (Kotlin puro): `needsWarning(bluetoothOn, antStickPlugged)`, `isAntStick(vendorId)`, pasos
  del aviso (`RadioWarningStep` NONE / FIRST / SECOND y `next(step, choice)`) y los textos (RF-1.2).
- `ui/components/RadioGuardedStart.kt`: `rememberRadioGuardedStart(start): () -> Unit`. Lee el estado del Bluetooth
  (`BluetoothManager.adapter.isEnabled`) y los USB (`UsbManager.deviceList`), pinta los dos `AlertDialog` y lanza la
  petición de encender el Bluetooth.
- `FreeRideScreen` (`onStart`) y `WorkoutScreen` (los dos `onStart`) usan el lambda que devuelve.
- Tests: `RadioWarningTest`.

## GPS (D7, RF-2)
- Sin dependencias nuevas: `play-services-location` ya está (`SettingsClient.checkLocationSettings` +
  `ResolvableApiException` → `IntentSenderRequest`). Ubicación encendida: `LocationManagerCompat.isLocationEnabled`.
- `RadioWarning`: paso `GPS`, elecciones `ENABLE_GPS` / `START_WITHOUT_GPS`, `onStartPressed(...)` y `afterGps(...)`
  (qué paso sale o si empieza), textos de RF-2.2.
- `rememberRadioGuardedStart(requireGps, start)`: `FreeRideScreen` pasa `requireGps = true`; `WorkoutScreen` nada
  (por defecto `false`).
- Tests: `RadioWarningTest` (+3).
