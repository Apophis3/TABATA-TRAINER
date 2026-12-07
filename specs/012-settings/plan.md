# Plan 012 — Ajustes, Perfil y cambios con la ruta en marcha

Rutas de código relativas a `app/src/main/java/com/tuapp/tabatatrainer/`. Tests en `app/src/test/java/...` con el
mismo paquete. Sin dependencias nuevas de Gradle y sin migración de Room.

## §1 Perfil y zonas (Kotlin puro + preferencias) — T-01
- `util/profile/ProfileSettings.kt` (`@Singleton`, SharedPreferences `profile`, igual que `RawLogSettings`):
  `StateFlow<UserProfile>`; `setWeightKg`, `setHeightCm`, `setBirth(month, year)`, `setHrMax`, `setHrR3Plus`,
  `setHrRest` (null = borrar). Valida con `ProfileRules` y devuelve si guardó.
- `util/profile/UserProfile.kt`: `data class UserProfile(weightKg: Float?, heightCm: Int?, birthMonth: Int?,
  birthYear: Int?, hrMax: Int?, hrR3Plus: Int?, hrRest: Int?)` + `ageAt(month, year)`.
- `util/profile/ProfileRules.kt`: rangos de RF-1.1, `r3PlusAboveMax` (RF-1.3).
- `util/profile/HrZones.kt`: `enum HrZone(label, title, feel, purpose)` R0, R1, R2, R3, R3_PLUS, R4 y
  `HrZones.of(hrR3Plus)` → lista de `HrZoneRange(zone, fromBpm, toBpm?)` con los % de la 013 D1 (< 70, 70–80,
  80–90, 90–98, 98–100, > 100). Redondeo: límite inferior = `round(p × ref)` (al entero más cercano),
  superior = siguiente − 1; R3+ acaba en ref y R4 empieza en ref + 1 (con 176 da 123 / 141 / 158 / 172 / 177, como
  D7; corregido el 2026-12-06: con `ceil` R1 empezaba en 124). `zoneOf(bpm)`.
- `util/profile/HrMaxSuggestions.kt`: `byAge(age) = round(208 − 0,7 × edad)`; `highestRecorded(max, dateMs)`.
- `SessionDao`: consulta de solo lectura «la sesión con el pulso máx más alto» (`maxHeartRate`, `maxHeartRate2`,
  `startTime`). No cambia el esquema.
- Tests: `ProfileRulesTest`, `HrZonesTest`, `HrMaxSuggestionsTest`, `UserProfileTest` (edad).

## §2 Pantalla Ajustes — T-02
- `ui/settings/SettingsScreen.kt` + `SettingsViewModel.kt` (Hilt): apartados Perfil, Zonas, Ruta Libre,
  Dispositivos (RF-3.1). Campos numéricos con teclado numérico; se guarda al salir del campo o con «Hecho».
- Ruta Libre: componente común `ui/settings/RideSettingsPanel.kt` que usan la pantalla y la hoja de §3. Reutiliza
  `RawLogToggleViewModel`, `ActivityLapToggleViewModel`, `RideSportToggleViewModel` (de `ui/components/`) y los enums
  `ActivityLapMode`, `BikeLapMode`, `GaitSensitivity`, `RideSportMode`. Selectores segmentados (sin ciclar al tocar).
- Dispositivos: botón que abre `ui/devices/DevicesSheet.kt` (`screen = "Ajustes"`, `liveSession` = `live`,
  `onReconnect = null`: reconectar sigue en la flecha de cada pantalla).
- La «Vuelta automática» (RF-5.4) sale en el panel con la T-04, que crea su ajuste y la hace funcionar; en la T-02
  el panel tiene Deporte, Vueltas a pie, Vueltas en bici y Registro bruto.
- Lógica pura para los campos: `util/profile/ProfileInput.kt` (texto → vacío / no válido / número; acepta coma o
  punto; peso con coma al mostrarlo). Test: `ProfileInputTest`.
- `RideSportToggleViewModel` gana `setMode(mode)` (selector segmentado); `cycle()` sigue para la pastilla.
- Zonas (cambio del 2026-12-06): `HrZones.reference(profile, mes, año)` → FC máx o, sin ella, Tanaka por edad (`ZoneReference`, `ZoneSource`); `HrZones.of(ref)` no cambia. Apartados plegables (`Section` con `rememberSaveable`).
- **Análisis de impacto en el grafo (Clave 3):**
  | Cambio | Riesgo | Cómo se evita |
  |---|---|---|
  | `Screen.Settings` (ya declarada) pasa a tener `composable`, ruta `settings?live={live}` | ninguno: destino nuevo; `live` es opcional (Bool, por defecto `false`) | Home pasa `false`; Ruta Libre (T-03) pasa `stats.isRunning` (en pausa también cuenta). Sirve para D4 y para `liveSession` de la hoja Dispositivos. No se lee el servicio desde Ajustes |
  | Home → Settings (`onNavigateToSettings`) | doble toque apila dos Ajustes | `launchSingleTop = true` |
  | Ruta Libre → Settings con ruta en marcha | `FreeRideScreen` sale de composición: `onDispose` desenlaza el servicio | el servicio está iniciado con `startForegroundService` (sigue vivo y grabando); al volver, `LaunchedEffect` lo vuelve a iniciar (idempotente: comprobar `onStartCommand` en T-03) y enlazar |
  | Atrás desde Settings | volver a Home en vez de a la ruta | `popBackStack()` simple: vuelve a la pantalla de origen |
  | Estado de la ruta (página del pager, hoja abierta) | se pierde al volver | `rememberSaveable` ya guarda la hoja; el pager vuelve a la página 1 (aceptado) |

## §2 bis Vueltas: un solo criterio — T-02b (RF-5.2, RF-5.3)
- `util/laps/LapCriterion.kt`: `enum LapCriterion(label) { OFF, SPEED, CADENCE }` (+ `HEART_RATE` en la T-02c) con
  `fromName` y `migrate(oldFoot: ActivityLapMode, oldBike: BikeLapMode, oldBikeSensitivity)` (RF-5.3).
- `GaitClassifier.bySpeedOnly(sample, previous)`: el `bySpeed` de hoy, público, ignorando los pasos (a pie · Velocidad).
- `ActivityLapSetup.of(sport, criterion, sensitivity)`: a pie Velocidad → `bySpeedOnly`, Cadencia → `classify`; bici
  Velocidad → `BikeClassifier.bySpeed`, Cadencia → `byCadence`. `needsGps` = Velocidad (en los dos). Etiqueta
  «A pie · Velocidad · Normal». Se quita el `of` viejo.
- `ActivityLapSettings`: claves nuevas `criterion` y `sensitivity` (`StateFlow`); si faltan, `LapCriterion.migrate` con
  las viejas (que se quedan, sin usar). `ActivityLapChip`: valor = criterio (la sensibilidad no cabe en la pastilla: se ve en la ventana).
- Interfaz: `RideSettingsPanel` con un solo apartado «Vueltas» (criterio + sensibilidad); `ActivityLapDialog` igual;
  `ActivityLapToggleViewModel` con `criterion`, `sensitivity`, `setCriterion`, `setSensitivity`.
- `FreeRideService.startRide()` (solo la lectura de ajustes, ~654-668): lee criterio y sensibilidad y llama al `of`
  nuevo para el deporte de inicio y para `bikeActivitySetup`. No cambia ciclo de vida ni `SensorManager` (Claves 2 y 3).
- Detalle de la sesión (`BikeLapMode` en sus tarjetas, `GaitSummary`): sin cambios.
- Tests: `LapCriterionTest` (migración, `fromName`), `ActivityLapSetupTest` reescrito al `of` nuevo, caso de
  `bySpeedOnly` en `GaitSegmenterTest`; `ActivityLapModeTest` sigue.

## §2 ter Vueltas por Pulso — T-02c
- Adelanta el núcleo de la 013 (T-02 y la parte de criterio de la T-04) con la referencia de D7 (FC máx). Plan
  detallado al empezarla, tras repasar la 013.

## §2 quater Criterio «Auto» — T-02d (RF-5.2 bis)
- `LapCriterion.AUTO("Auto")`, primero del enum y `DEFAULT`. `resolve(sport, hasZones)`: AUTO → a pie SPEED, en bici
  PULSE (sin zonas, SPEED); el resto se devuelve igual. `migrate`: el último caso («nada encendido») da `DEFAULT`.
- `ActivityLapSetup.of`: resuelve el criterio con el deporte y las zonas y construye como hasta ahora. Etiqueta
  «Bici · Auto: Pulso · Normal (FC ref. 185)» (con Auto se ve en qué se ha quedado).
- `ActivityLapChip.help(AUTO)` y `AUTO_NOTE` nuevos; `PulseZoneLines` muestra las zonas también con Auto (sin zonas,
  el aviso en gris, no en rojo: en bici cae a Velocidad). Texto de «Vueltas» en `RideSettingsPanel`.
- `FreeRideService`: **sin cambios**. Ya llama a `of` con el deporte de inicio y con `RideSport.BIKE`
  (`bikeActivitySetup`) y cambia de tracker al pasar Auto a Bici (011 RF-9.3). No toca ciclo de vida, Room ni
  `SensorManager` (Claves 2 y 3).
- Tests: `LapCriterionTest` (por defecto Auto, etiquetas, `resolve`, migración sin nada → Auto),
  `ActivityLapSetupTest` (Auto a pie = Velocidad; en bici = Pulso con zonas y Velocidad sin ellas; pastilla).
- Riesgo aceptado: con Auto en bici y sin pulsómetro no hay vueltas por actividad (como Pulso). Si molesta, caer a
  Velocidad sin pulso necesita lógica en el servicio (otra tarea).

## §3 Engranaje y hoja en Ruta Libre — T-03
- `PageIndicatorBar` recibe `onOpenSettings`: icono `Icons.Default.Settings` a la derecha de los puntos, mismo
  tamaño táctil (40 dp). Visible en las cuatro ventanas (la barra ya lo está).
- `ui/freeride/RideSettingsSheet.kt`: `ModalBottomSheet` con `RideSettingsPanel` (Registro en gris si hay ruta, D4)
  y botones «Dispositivos» (abre la `DevicesSheet` que ya está en `FreeRideScreen`) y «Perfil y zonas»
  (`onOpenSettings` nuevo en `FreeRideScreen` → `navController.navigate(Screen.Settings.route)`).
- `RideSettingsRow` (pastillas de «PREPARADO») no cambia.
- Sin tests nuevos (solo interfaz); prueba con capturas.
- Hasta la T-04 el servicio solo lee los ajustes al Iniciar: lo que se cambie en la hoja con la ruta en marcha se
  guarda (D3) y se aplica en la siguiente ruta.
- **Análisis de impacto (Clave 3, hecho al empezar la T-03, 2026-12-06):**
  | Punto | Qué pasa | Decisión |
  |---|---|---|
  | `FreeRideScreen` → Settings | sale de composición: `onDispose` desenlaza; el servicio sigue vivo por `startForegroundService` (no se para ni se pausa, RF-4.3) | sin cambio |
  | Volver de Settings | `LaunchedEffect(Unit)` llama otra vez a `startForegroundService` + `bindService`; `onCreate` no se repite (servicio vivo), sí `onStartCommand` | sin cambio en el ciclo de vida |
  | `onStartCommand` | no es idempotente en la notificación: repone «Ruta Libre · Buscando sensores...» aunque haya ruta (hasta el refresco de cada 30 s; en pausa, hasta Reanudar). Ya pasaba al salir a Home y volver | `updateNotification` guarda título y texto en dos campos; `onStartCommand` usa los últimos (al crearse, los de hoy). Ni estado de la ruta ni `START_NOT_STICKY` cambian |
  | «Reconectar» en marcha (visto en la 1.ª prueba, BUILD 207) | `startSensorScanning` ponía «Sensores listos - Pulsa iniciar» con la ruta grabando (y `onStartCommand` lo repondría) | ese texto solo sin ruta (`!isRunning`) |
  | Pager y hojas | `rememberPagerState` y `rememberSaveable` sobreviven en la entrada del back stack: se vuelve a la misma ventana | la hoja se cierra antes de navegar (al volver no reaparece) |
  | Doble toque en «Perfil y zonas» | dos Settings apiladas | `launchSingleTop = true` |
  | Hoja de ajustes → Dispositivos | dos hojas modales a la vez | se cierra la de ajustes y se abre `DevicesSheet` (la de siempre, `screen = "Ruta"`) |

## §4 Cambios en marcha (servicio) — T-04
**Análisis de impacto en `FreeRideService` (Claves 2 y 3).** No cambia el ciclo de vida (start / bind / stop) ni el
contrato de `SensorManager`. Cambia la lectura de ajustes: hoy solo en `startRide()`.
| Punto | Hoy | Cambio |
|---|---|---|
| `startRide()` | lee `rideSportSettings` y `activityLapSettings` una vez | igual, y además lanza `settingsJob` en `serviceScope` que escucha `combine(...)` de los `StateFlow` de ajustes (`drop(1)`) |
| `stopRide()` / `onDestroy` | — | cancela `settingsJob` (sin fugas: mismo scope del servicio) |
| hilo | el tic de 1 s toca tracker y detector bajo `activityLock` | el cambio se aplica **en el tic siguiente**: el collector solo deja la orden pendiente (`@Volatile pendingSettings`); `updateSport()` / `updateActivityLaps()` la consumen. Así detector y tracker siguen siendo de un solo hilo |
| tracker | `startActivitySetup(setup)` | nuevo `reconfigureActivityLaps(newSetup, reason)`: `tracker.finish(...)` del tramo en curso (≥ 5 s → vuelta, sin avisar, como en `stopRide`), luego `startActivitySetup(newSetup)`; el ancla sale de `ActivityLapSetup.anchorOf` (ya existe) |
| `bikeActivitySetup` | fijo al Iniciar | se recalcula con cada cambio de ajustes |
| detector | `RideSportDetector(mode)` fijo | `setMode(mode)` (forzar A pie / Bici o volver a Auto, RF-6.3) + vuelta a A pie (§5) |
| deporte guardado | `stats.sport` al Detener (`FreeRideService.kt` ~1440) | `SportTime` (segundos por deporte en el tic) → el de más tiempo (D5) |
| vuelta automática | `AutoLapTracker.LAP_METERS = 1000` | `AutoLapTracker(intervalMeters)` con `setInterval(meters, fromMeters)`; null = apagada; el intervalo depende del deporte en curso (RF-5.4) |
- Lógica pura nueva y testeable: `util/laps/ActivityLapReconfig.kt` (decide qué hacer: nada / cerrar y cambiar /
  cerrar y apagar, según deporte en curso y ajustes viejos y nuevos), `util/sport/SportTime.kt`,
  `AutoLapTracker` con intervalo. Ajustes nuevos en `ActivityLapSettings`: `footAutoLapKm`, `bikeAutoLapKm`.
- Tests: `ActivityLapReconfigTest`, `SportTimeTest`, `AutoLapTrackerTest` (intervalos 1 / 2 / 5, apagada, cambio a
  mitad), `RideSportDetectorTest` (`setMode`). Los existentes no cambian.
- **Hecho en la T-04 (2026-12-06, noche):**
  - Orden pendiente en un `AtomicReference<RideLiveSettings?>` (no `@Volatile`: `getAndSet(null)` no pierde un cambio
    que llegue mientras el tic lo lee). El collector compara con `appliedSettings` en vez de `drop(1)`: así no se
    pierde un cambio hecho entre la lectura de `startRide()` y el arranque del collector.
  - `ActivityLapReconfig.restarts` compara el criterio **efectivo** (Auto resuelto, Pulso sin zonas = Apagado) y la
    sensibilidad (solo con vueltas): Auto → Pulso yendo en bici no corta nada.
  - Las zonas del Perfil se leen al Iniciar y quedan fijas para la ruta (`rideZones`): cambiar la FC máx en marcha se
    nota en la ruta siguiente.
  - El paso automático de Auto a Bici sigue como en la 011 RF-9.3 (suelta el tramo a pie sin cerrarlo); solo los
    cambios de ajuste cierran el tramo (RF-6.1). La T-05 revisará el paso automático.
  - Deporte guardado: `SportTime` suma en el tic tras `updateSport()`; `stopRide()` hace la foto y la pasa a
    `saveFinalStats` (como las vueltas: `resetToIdle` no puede cambiarla antes de guardar). Empate → el deporte actual.
  - Vuelta automática por distancia (RF-5.4) → T-04b.
- **T-04b (2026-12-06, noche):**
  - `util/laps/AutoLapDistance.kt`: `enum { OFF, KM_1, KM_2, KM_5 }` (`km`, `label`, `fromName`, `DEFAULT` = 1 km,
    `forSport(sport, foot, bike)`). Claves `foot_auto_lap` / `bike_auto_lap` en `ActivityLapSettings` (si faltan,
    1 km: lo de siempre).
  - `AutoLapTracker(intervalKm = 1)`: `nextKm` sigue siendo el km absoluto; avanza de `intervalKm` en
    `intervalKm`; `lastLapKm` = km de la última vuelta. `setInterval(km)`: `nextKm = lastLapKm + km` y, si ya quedó
    atrás, la primera marca por delante (spec RF-5.4). null = apagada (sigue leyendo distancia y tiempo para
    interpolar bien al encenderla). `reset(intervalKm)`. Todos los cruces caen en km enteros: `AutoLapCrossing`,
    `LapBook.addAuto` y `KmAlertGate` no cambian; el aviso sale con cada cruce.
  - Hilos: el tracker solo lo toca `processGpsReading`. El tic, tras `updateSport()`, calcula
    `@Volatile autoLapDistance` (deporte en curso + ajustes aplicados) y `processGpsReading` llama a `setInterval`
    antes de `onSample` si no coincide. RF-6.2 sale solo (el ajuste de bici no se usa hasta ir en bici).
  - `RideLiveSettings` gana `footAutoLap` / `bikeAutoLap` (con valor por defecto: `ActivityLapReconfig` no cambia).
  - `closePartialLaps`: sin tramo final AUTO si la vuelta automática en vigor está apagada.
  - Interfaz: «Vuelta automática» en `RideSettingsPanel` (dos filas, A pie y Bici), vía `ActivityLapToggleViewModel`.
  - Logcat: «📏 Vuelta automática: A pie cada 1 km · Bici cada 2 km (ahora A pie)» al Iniciar; «📏 Vuelta automática
    en Ns: cada X km (Bici)» al cambiar; «📏 Vuelta automática cada X km desde el km N: siguiente en el km M» al
    aplicarla en el GPS.
  - Tests: `AutoLapTrackerTest` (+8), `AutoLapDistanceTest` (nuevo, 3) → 673.

## §5 Auto abierto — T-05
- Port en Python `specs/012-settings/herramientas/auto_back_port.py` (`python -I`) sobre la base copiada del S22 en
  solo lectura (ruta del 2026-12-06 y las de bici del 03–04/12): por segundo, cadencia de bici (`sensor_readings.cadence`)
  y pasos/min (`stepCadence`). Prueba W = 20 / 30 / 45 y P = 10 / 20: ningún paso a A pie en paradas de bici y paso
  correcto en los ratos andando. Resultado en `tasks.md`.
- `RideSportDetector`: en Auto y en Bici, ventana de W s con `(cadencia > 0, pasos/min > 0)`; sin cadencia en la
  ventana y pasos en ≥ P s → A pie (`switchedThisSecond`). `onSecond(bikeCadenceRpm, stepsPerMin)`.
- `FreeRideService.updateSport()`: pasa `stepCadenceSpm`; el cambio a A pie usa `reconfigureActivityLaps` (RF-7.3).
- Tests en `RideSportDetectorTest`: vuelta a A pie; semáforo sin pasos sigue en Bici; un paso suelto no; vuelve a
  Bici; forzados no cambian.
- **Port (2026-12-07, base del S22 copiada en `backup_db_20261207/`, 13 rutas con cadencia del 02 al 06/12):**
  | W / P | Resultado |
  |---|---|
  | 20 / 10 | paso falso de 3 s en `ac910cf9` (1569 s A pie, 1572 s Bici: paradas con pasos sueltos y pedaladas) |
  | 20 / 20, 30 / 20, 45 / 20 | sin pasos falsos; vuelta a A pie en el rato andando de `ac910cf9` (≈ 225–300 s) a los 245 / 255 / 270 s |
  | 30 / 10, 45 / 10 | además pasan a A pie con 13 s de pasos al final de `ac20a013` (bajarse de la bici) |
  - Elegido **W = 30, P = 20**: sin falsos y tolera huecos de hasta 10 s en el podómetro (20 / 20 exige pasos en todos
    los segundos). En las paradas en bici de todas las rutas no hay nunca 20 s con pasos sin cadencia.
  - `25f09889` (06/12, andar y luego bici) solo prueba la ida: pasa a Bici a los 259 s, igual que hoy.
  - Límite: el servicio no guarda la fila si no hay ningún dato; ese segundo cuenta como sin cadencia ni pasos (igual
    que en el móvil: el tic sí corre).
- **Hecho (2026-12-07):** `RideSportDetector.onSecond(rpm, stepsPerMin = null)` con `BACK_WINDOW_SEC = 30` y
  `BACK_MIN_STEP_SEC = 20`; `switchedThisSecond` en los dos sentidos. `FreeRideService.updateSport()` pasa
  `stepCadenceSpm` y, al volver a A pie, `reconfigureActivityLaps(ActivityLapSetup.of(FOOT, …), "paso a A pie")`
  (cierra el tramo de bici como vuelta). El paso a Bici sigue con la 011 RF-9.3 (suelta el tramo a pie sin vuelta).
  Sin cambios de ciclo de vida, Room ni `SensorManager`.

## §6 Riesgos y casos límite aceptados
- Cambiar ajustes muy seguido: cada cambio cierra un tramo; tramos < 5 s no se guardan (como hoy al Detener).
- Pausa: sin tic no se aplica nada; se aplica al Reanudar, en el primer tic.
- Las pastillas de «PREPARADO» y la hoja escriben los mismos ajustes: siempre coinciden.
