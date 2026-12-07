# Plan 020 — Pasos del día con la bici

Rutas relativas a `app/src/main/java/com/tuapp/tabatatrainer/`. Tests en `app/src/test/java/...`.

## §0 Base de hoy (leída el 2026-12-07)
- Pasos: `sensor/StepCounter.kt` usa el contador del teléfono (`TYPE_STEP_COUNTER`) solo durante la Ruta libre. No
  hay lectura de Samsung ni de Health Connect.
- Cadencia: `sensor_readings.cadence` (rpm de C1, una fila por segundo con la sesión en marcha). Sin vueltas
  acumuladas guardadas.
- No hay widgets, ni `res/layout`, ni WorkManager.

## §1 Dependencia nueva (Clave 2)
- `androidx.health.connect:connect-client:1.1.0` (estable; minSdk 26 como la app). En `libs.versions.toml`
  (`healthConnect`) y en `app/build.gradle.kts`.

## §2 Núcleo puro — `util/steps/DailySteps.kt` (con tests)
- `pedalRevolutions(readings)`: por sesión y en orden de hora, entre cada lectura y la anterior,
  `rpm / 60 × min(Δt, 5 s)` si rpm > 0 (mismo cálculo que el simulacro: 1.353 vueltas el 07/12).
- `bikeSteps(vueltas) = round(2 × vueltas)` (D1). `total = pasos del móvil + pasos de bici` (D2).
- `startOfDay(now)` (medianoche local), `progress(total, meta)` (0–1), `format(n)` con punto de miles («10.200»).

## §3 Datos
- `SensorReadingDao.getCadenceReadingsBetween(from, to)`: lecturas de hoy (sesión, hora, rpm) de sesiones **fuera
  de la papelera** (un tramo de «Seguir esta salida» aún sin unir sí cuenta: es pedaleo real). Solo consulta: **sin
  cambio de esquema**.
- `data/steps/HealthConnectSteps.kt`: estado (no disponible / hay que actualizar / sin permiso / bien) y pasos de
  hoy con `aggregate(StepsRecord.COUNT_TOTAL)` (Health Connect quita los duplicados entre apps). Permisos como texto:
  `android.permission.health.READ_STEPS` y `…READ_HEALTH_DATA_IN_BACKGROUND`. Cualquier fallo → null, nunca rompe.
- `data/steps/DailyStepsSettings.kt` (SharedPreferences `daily_steps`): meta (6.000 por defecto, 1.000–100.000) y
  la última cifra del móvil leída con su día (si en segundo plano no se puede leer, el widget usa la última de hoy).
- `data/steps/DailyStepsRepository.kt`: junta todo en `DailyStepsSnapshot` (móvil, bici, total, meta, estado).

## §4 Widget — `widget/DailyStepsWidget.kt`
- `AppWidgetProvider` con `RemoteViews` (sin dependencia nueva). Anillo dibujado en un bitmap (verde sobre gris),
  cifra grande en el centro, «de 6.000», y debajo «👣 5.000 · 🚴 5.200». Fondo oscuro redondeado. Toque = abre la app.
- `res/layout/widget_daily_steps.xml`, `res/xml/daily_steps_widget_info.xml` (2×2, se puede estirar,
  `updatePeriodMillis` 30 min: el mínimo de Android), `res/drawable/widget_daily_steps_bg.xml`.
- `DailyStepsWidget.refresh(context)`: pide actualizar los widgets puestos. Se llama al abrir la app
  (`TabataApp.onCreate`), al volver a Inicio, al cambiar la meta o el permiso y **tras guardar una sesión** en
  `FreeRideService` y `WorkoutService` (junto a la copia automática; no cambia su ciclo de vida).
- Hilt: el receptor usa un `@EntryPoint` (no `@AndroidEntryPoint`).

## §5 Ajustes — sección «Pasos del día» (`ui/steps/DailyStepsSettingsPanel.kt`)
- Estado de Health Connect y botón **«Dar permiso en Health Connect»** (contrato de `PermissionController`).
- Meta del día (campo numérico).
- Botón **«Poner el widget en la pantalla de inicio»** (`requestPinAppWidget`; si el lanzador no lo admite, aviso
  con los pasos a mano).

## §6 Inicio — franja «Pasos hoy»
- `ui/steps/DailyStepsStrip.kt`: una fila fina con el anillo y la cifra total y, a la derecha, **dos niveles uno sobre
  otro: «👣 Caminando» (móvil) y «🚴 Bici»**, sin la meta (pedido del usuario, 2026-12-07). Encima del resumen, en
  vertical y en horizontal. Se recarga al volver a la pantalla. Toque = Ajustes.

## §7 Manifiesto
- Permisos de Health Connect (§3), `<queries>` del paquete de Health Connect (Android 13 y anteriores), el receptor
  del widget, y la pantalla que explica para qué se usan los pasos (`ui/steps/HealthPermissionsRationaleActivity`),
  con su `activity-alias` para Android 14+ (Health Connect la exige para mostrar el permiso).

## §8 Impacto (Clave 3)
- `NavGraph.kt`: sin cambios (la franja abre Ajustes con la navegación que ya existe en Inicio).
- Servicios: una llamada más tras guardar (`DailyStepsWidget.refresh`). Ciclo de vida igual.
- `SensorManager`: sin cambios (eso es T-02).
- Base: sin migración.

## §9 Riesgos
- Que Samsung Health no pase los pasos a Health Connect: la sección de Ajustes lo dice («0 pasos del móvil»).
- Sin el permiso de segundo plano, el widget solo trae los pasos del móvil al abrir la app (usa la última cifra).
- Huecos de cadencia en la app: menos vueltas que el Garmin hasta T-02.
