# Plan 011 — Modo bici

Estado: **borrador, pendiente de aprobación del usuario** (junto con `spec.md`). Revisado el 2026-12-03 con las
decisiones D5–D9 de la spec.

## 1. Deporte: `util/sport/` (R1) — Kotlin puro, sin Android
- `enum class RideSport { FOOT, BIKE }` y `enum class RideSportMode { AUTO, FOOT, BIKE }` con `next()` y su nombre en
  pantalla («Auto», «A pie», «Bici»), como `util/laps/ActivityLapMode`.
- `RideSportDetector(mode)`:
  - `onSecond(bikeCadenceRpm: Float?): RideSport` una vez por tic de 1 s en marcha. En AUTO lleva una ventana de los
    últimos 10 s con «cadencia > 0 sí/no»; con ≥ 3 síes pasa a BIKE y ya no cambia (RF-1.3, RF-1.4).
  - `sport: RideSport` de solo lectura; `switchedThisSecond: Boolean` para R9.
  - FOOT / BIKE forzados: `sport` fijo desde el principio (RF-1.5).
- `RideSport.ofLegacy(activityType: String, sport: String?, avgCadence: Float?): RideSport?`: el deporte de una
  sesión guardada (RF-2.2). Con `sport` guardado, ese; si no, en `FREE_RIDE` BIKE con `avgCadence > 0` y FOOT si no;
  en cualquier otro `activityType` (Tabata), null.

## 2. Room 12 → 13 (R2)
- `workout_sessions.sport TEXT` (nullable): `"FOOT" | "BIKE"`; null en las antiguas.
- `MIGRATION_12_13_STATEMENTS` con un `ALTER TABLE … ADD COLUMN`, `MIGRATION_12_13` en `ALL_MIGRATIONS` y
  `AppDatabase.version = 13` (`data/local/DatabaseMigrations.kt`, `AppDatabase.kt`, `Entities.kt`).
- Test `RideSportMigrationTest` con el patrón de `ActivityLapMigrationTest`; ajustar `LapMigrationTest` para que la
  cadena llegue a la 13.

## 3. Ajuste «Deporte» (RF-1.2)
- `util/RideSportSettings` (`@Singleton`, preferencias `ride_sport`, clave `mode`, por defecto AUTO), igual que
  `util/ActivityLapSettings`.
- `ui/components/RideSportToggle()`: pastilla debajo de `ActivityLapToggle` (vertical y horizontal), solo con la ruta
  sin iniciar. Al tocarla: Auto → A pie → Bici.
- (T-04, RF-1.7) Las tres pastillas pasan a `ui/components/RideSettingsRow()`: una `Row` de tres `SettingChip` con
  `weight(1f)` (icono + nombre corto + valor), que usa los ViewModels que ya existen (`RawLogToggleViewModel`,
  `ActivityLapToggleViewModel`, `RideSportToggleViewModel`). `FreeRideScreen` la pinta en lugar de las tres pastillas
  (vertical y horizontal). `RawLogToggle` sigue igual para la tarjeta de Config del Tabata; las pastillas sueltas
  `ActivityLapToggle()` y `RideSportToggle()` desaparecen (sus ViewModels se quedan).

## 4. `FreeRideService` (R1, R2, R9) — análisis de impacto (Clave 3)
| Punto | Cambio | Riesgo y cómo se evita |
|---|---|---|
| Campos | `sportDetector: RideSportDetector?`; `FreeRideStats.sport: RideSport = FOOT` | null fuera de ruta |
| `startRide` | Lee `RideSportSettings` y crea el detector; `sport` inicial en `_stats` | Cambiar el ajuste en marcha no afecta (RF-1.2) |
| Tic de 1 s | Antes de `updateActivityLaps`: `detector.onSecond(cadencia C1 o C2 si emite)` → `_stats.sport` | Mismo bucle y hilo; en pausa no hay tic, así que no cuenta (RF-1.3) |
| Vueltas por actividad (fase B) | Sustituye la regla RF-6.8: si `switchedThisSecond`, se descarta el tracker a pie sin `finish` y se crea el de bici con el criterio de bici (§6) | Mismo `synchronized(activityLock)`; las vueltas a pie ya añadidas no se tocan |
| Guardado (`updateSession` al Detener) | `sport = _stats.sport.name` | Se escribe con el resto de métricas, en la misma operación |
| `resetToIdle` | `sportDetector = null`, `sport = FOOT` | Sin fugas |
| `saveSensorReading` (T-05, RF-2.4) | `cadence` = `RecordedCadence.of(cadenceActive, cadence, cadence2Active, cadence2)`: C1 si emite (> 0), si no C2, si no null. Hoy es C1 con `isCadenceConnected`, que podía grabar un valor viejo de un sensor conectado pero callado | Misma fila, mismo hilo y misma condición de «no grabar si todo es null»; sin migración |
| No cambia | `onStartCommand`, `onDestroy`, `onTaskRemoved`, notificación, binder, sensores, GPS, series AUTO y MANUAL, watchdog de cadencia (sigue diciendo si el sensor emite) | — |

`NavGraph.kt` y `WorkoutService` no se tocan.

## 5. Pantalla y detalle (R3, R4, R6)
- La decisión vive en modelos puros, la UI solo pinta (constitución, punto 2):
  - `util/laps/CadenceDisplayPolicy`: recibe `sport`; en BIKE el hueco es siempre cadencia y, sin
    cadenciómetro conectado, la velocidad media de la ruta (`FreeRideStats`, RF-3.1). **Cambiado en la T-11
    (§5 quater, D19):** sin cadenciómetro, el Ritmo; a pie, siempre el Ritmo.
  - Tarjeta única o partida (RF-3.6, D10): `enum class CadenceCardLayout { SPLIT, SINGLE_C1, SINGLE_C2 }` y
    `CadenceDisplayPolicy.desired(c1Active, c2Active, current)` / `holdMs(from, to)`, copiando
    `HeartRateCardPolicy` (8 s de única a partida, 2 s el resto; sin dato de ninguno, se queda la actual). Lo que
    emite sale de `FreeRideStats.cadenceActive` / `cadence2Active` (watchdog de 5 s del servicio, que no cambia).
    En `FreeRideScreen`, `rememberCadenceCardLayout(stats)` como `rememberHeartRateCardLayout`, arrancando en
    `desired(…, SINGLE_C1)`; `CadencePaceCard` pinta la única con `LapMetricCardNoIcon` (etiqueta «C1» o «C2») y la
    partida con `SplitMetricCard` como hoy.
  - `util/laps/CurrentLapModel`: en BIKE da «Vel. media vuelta» y «Vel. máx vuelta» en vez de ritmo y pasos (RF-3.2).
    La velocidad máxima de la vuelta manual ya la lleva el servicio (`lastLapMaxSpeed`); se publica en
    `FreeRideStats.currentLapMaxSpeedKmh` (se pone al día con cada punto GPS y vuelve a 0 al abrir vuelta manual).
    Es un campo nuevo del `StateFlow`, sin cambiar nada más del servicio.
  - `LastManualLap` y la tabla en vivo de la página 4: km/h y rpm en BIKE (RF-3.3). La lista de vueltas en vivo es
    `LapTable` (página 4), que usa `LapTableModel`, y este solo lo usa el directo: `LapTableModel.headers(sport)` /
    `rows(…, sport)` cambian «Ritmo» por «Vel.» (media de la vuelta) y «Pasos» por «V. máx», en las mismas columnas;
    la columna «Cadencia» en bici es solo la del sensor (rpm). Va en la T-04 (no en la T-05). `LapHistoryList` ya no
    lo usa nadie y no se toca. Ayudas comunes en `LapRowFormatter`: `speedKmh`, `formatSpeed`, `bikeCadence`.
  - `RideSport.showsSteps` (FOOT sí, BIKE no) decide la franja de pasos (RF-3.4, RF-6.1).
- `ui/freeride/FreeRideScreen.kt`: `CadencePaceCard`, `currentLapStats`, `LastLapStrip` usan esos modelos; `StepsStrip`
  no se pinta en BIKE (RF-3.4).
- `SessionDetailViewModel` (definido al principio de `ui/session/SessionDetailScreen.kt`): en su `loadSession`, que ya
  construye la serie con `GaitSeriesBuilder.build`, se añade `sport = RideSport.ofLegacy(session.activityType,
  session.sport, session.avgCadence)` al estado, sin mover nada más. Con BIKE no hay tarjeta de zancada ni de
  andar/correr, y el ritmo pasa a velocidad (RF-4.1, RF-4.2).
- Tabla de vueltas del detalle y exportación (RF-4.4): `SessionLapSummaryModel` y `LapExportRows` reciben `sport`; en
  BIKE, velocidad media (km/h) en vez de ritmo y cadencia (rpm) en vez de pasos. A pie, mismas cabeceras y celdas que
  hoy (sus tests actuales no cambian). Tests nuevos con `sport = BIKE` en `SessionLapSummaryModelTest` y
  `LapExportTest`. (`LapTableModel` es solo del directo y se hizo en la T-04.)
- Deporte en la cabecera (RF-4.5, D13; T-06): `SessionHeader(session, sport: RideSport?)` recibe el `sport` que ya
  publica `SessionDetailViewModel` (no se toca el ViewModel). Con `sport != null`, un tercer indicador en la fila de
  «GPS», con el mismo formato (icono de 20 dp + texto `bodySmall`): `Icons.AutoMirrored.Filled.DirectionsBike` o
  `DirectionsWalk` (ya importados en el archivo) y `RideSport.label` («Bici» / «A pie»). Con null (Tabata), nada.
  Solo pantalla, sin decisión nueva: no hay test unitario nuevo (el deporte ya lo prueban `RideSportDetectorTest` y
  los de `ofLegacy`). Sin dependencias nuevas; no cambian Room, el servicio ni `NavGraph.kt`.

## 5 ter. Casilla HR2 de la página 3 (RF-3.7, D14) — T-07
- Pulsómetro asignado al hueco HR2 = `SlotStatus.deviceKey != null` del hueco HR2 (`SensorSlotsViewModel`, que la
  pantalla ya lee con `rememberSensorSlots()`). El asignador (`DualSlotAllocator`, regla 9) solo da hueco a un
  aparato guardado en el registro o aprobado en el aviso de aparato nuevo, y lo conserva aunque deje de emitir
  (regla 7): es justo la condición de D14. `deviceKey` es el aparato físico (sus señales ANT+ y BLE juntas).
- `HeartRateCardPolicy.showsHr2LapCell(hr2Slot: SlotStatus?): Boolean` (Kotlin puro). `currentLapStats(stats,
  showHr2)` quita la casilla HR2 cuando es false; `LapsPage` (vertical, 2 columnas: 4 filas) y la página 3 en
  horizontal (3 columnas: 3 + 3 + 2) la usan. `LapStatGrid` ya rellena la última fila incompleta.
- Log `FreeRideScreen`: «Ruta: casilla HR2 de la vuelta: sí / no» al cambiar (evidencia en Logcat).
- Sin cambios en el servicio, Room, `SensorManager` ni `NavGraph.kt`.
- Tests en `HeartRateCardPolicyTest`: hueco libre o null = no; aparato asignado, con dato o sin él = sí.
- **Otros sitios con HR2 en vivo (no se tocan sin decisión del usuario):**
  1. Página 1, tarjeta de pulso: ya solo enseña HR2 si emite (spec 007, R7.1); no hace falta cambiarla.
  2. Barra de sensores de Ruta: arriba en vertical (`SensorBarStyle.ROW`) y compacta en horizontal (páginas 1 y 3):
     siempre HR1 HR2 C1 C2, con «--» en el hueco vacío. Es la misma barra de Home, Config y Tabata (spec 007, R8.1).
  3. Tabata en vivo (`WorkoutScreen`): casillas «HR2» y «HR2 Máx» siempre.
  4. Hoja «Dispositivos»: enseña los cuatro huecos; es la gestión, no datos.
  No sale HR2 en: notificación, tabla de vueltas de la página 4 (una sola columna de pulso, HR1 o si no HR2),
  franja «Última vuelta».

## 5 quater. Página 1: sin «Vel. media» y «PREPARADO» con el deporte de la siguiente ruta (D19, D20) — T-11
- **Hueco «Cadencia / Ritmo»** (`util/laps/CadenceDisplayPolicy.content`, Kotlin puro; RF-3.1, RF-3.5):
  - FOOT → siempre `PACE` (antes, `CADENCE` si un cadenciómetro emitía).
  - BIKE → `CADENCE` si algún cadenciómetro emite o está conectado; si no, `PACE` (antes `AVG_SPEED`).
  - Se quitan `CadenceSlotMode.AVG_SPEED` y `avgSpeedSlot` (solo los usaba `CadencePaceCard`). `mode(…)`, que usa el
    servicio para saber si un cadenciómetro emite, no cambia.
- **Deporte de la página 1** (`util/sport/MetricsPageLayout`, nuevo, Kotlin puro; RF-3.8):
  - `RideSportMode.startSport`: con qué deporte empieza una ruta (Auto y A pie → FOOT; Bici → BIKE).
    `RideSportDetector` pasa a usarlo para su deporte inicial (mismo resultado: lo cubren sus tests).
  - `MetricsPageLayout.sport(isRunning, rideSport, nextMode)`: en marcha o en pausa, el de la ruta; sin ruta en
    marcha, `nextMode.startSport`.
  - `showsStepsStrip(pageSport)` = `pageSport.showsSteps` (a pie siempre, también con 0 pasos; RF-3.5).
  - `showsRideSteps(rideSport)` = `rideSport.showsSteps`: si los pasos de `FreeRideStats` son de una ruta en bici (ya
    terminada), la franja sale con 0 pasos y «--» (RF-3.8, RF-6.1).
- **Pantalla** (`ui/freeride/FreeRideScreen.kt`): `rememberMetricsPageSport(stats)` lee el modo de
  `RideSportToggleViewModel` (el mismo que pinta la pastilla «Deporte» en `RideSettingsRow`) y deja en Logcat
  «Ruta: página 1 con disposición A pie / Bici» al cambiar. `MetricsPage` y `LandscapeMetricsPage` pasan ese deporte
  a `MetricsGrid` → `CadencePaceCard` y deciden la franja con él; `StepsStrip(stats, showRideSteps)`. Las páginas 2,
  3 y 4 siguen con `stats.sport` (no se tocan).
- **Análisis de impacto (Clave 3): el servicio no se toca.** Se descartó hacerlo en `FreeRideService` (poner en
  `_stats.sport` el deporte de la siguiente ruta al Detener): `stats.sport` lo leen también las páginas 3 y 4
  (`LapTablePage(laps, stats.sport)`, `CurrentLapModel.lastManual`) de la ruta terminada, que cambiarían a ritmo y
  pasos, y `stopRide` guarda `stats.sport` en la sesión (RF-2.1): cambiarlo ahí arriesga guardar el deporte
  equivocado. Además el deporte de la siguiente ruta depende de la pastilla, que se puede tocar en «PREPARADO», y el
  servicio solo la lee en `startRide`. Sin cambios en `FreeRideService`, `WorkoutService`, Room, `SensorManager`,
  `NavGraph.kt` ni Gradle.
- Tests: `CadenceDisplayPolicyTest` (a pie siempre Ritmo aunque emita; bici sin cadenciómetro, Ritmo; nunca
  «Vel. media») y `MetricsPageLayoutTest` (nuevo).

## 6. Paradas en el detalle: `GaitSeriesBuilder` (R5)
- Hoy, un hueco de más de `MAX_GAP_MS` (10 s) entre puntos no genera muestras (plan 010 §4). Cambio (RF-5.1): si los
  dos puntos que lo rodean están a ≤ `STOP_GAP_MAX_M` (25 m) **y** hay lecturas de Room en ≥ `STOP_GAP_MIN_COVERAGE`
  (80 %) de sus segundos, se genera una muestra por segundo con velocidad 0 y la distancia del último punto; si falla
  cualquiera de las dos, igual que hoy (RF-5.2). Nota «aclarado en la 011» en `specs/010-smart-laps/plan.md` §4.
- Tests nuevos en `GaitSeriesBuilderTest`: hueco corto en distancia con lecturas = parado; hueco con lecturas pero
  > 25 m (GPS perdido en marcha) = sin muestras; hueco ≤ 25 m con lecturas en < 80 % = sin muestras; hueco sin
  lecturas = sin muestras. Se revisan los 16 actuales: el que comprueba «hueco > 10 s no genera muestras» debe seguir
  valiendo sin lecturas.
- El port en Python (`specs/011-bike-mode/herramientas/`) repite la comprobación del usuario sobre la salida del 03/12
  (17 huecos de parada de 0–1,6 m con 96–100 % de lecturas; el de 48 m del minuto 21, con 51 %, fuera) y debe cubrir
  ~23 min con las dos paradas de ~6 min (RF-5.3).
- El directo no cambia: el cronómetro ya cuenta esos segundos (plan 010 §5.9, la diferencia aceptada se reduce).

## 6 bis. Cadencia segundo a segundo de C1 o C2 (RF-2.4, D12) — T-05
- `util/sport/RecordedCadence.of(c1Active, c1Rpm, c2Active, c2Rpm): Float?` (Kotlin puro): C1 si emite y > 0; si no,
  C2 si emite y > 0; si no, null. La usa `saveSensorReading` (fila nueva de la tabla de §4).
- `sensor_readings.cadence` sigue siendo una sola columna: sin migración. Todo lo que ya lee esa columna (detalle,
  `GaitSeriesBuilder`, port) recibe así la cadencia del cadenciómetro que se esté usando, esté en C1 o en C2.
- Test `RecordedCadenceTest`: solo C1, solo C2, los dos (gana C1), C1 conectado pero callado y C2 emitiendo (C2),
  ninguno (null), 0 rpm (null).

## 7. Fase B: motor común y clasificadores de bici (R7, R8)
- `GaitSegmenter` gana un parámetro `classifier: (GaitSample, GaitKind?) -> GaitKind`, por defecto el de a pie
  (`GaitClassifier.classify`), sin cambiar nada más: los 24 tests de `GaitSegmenterTest` y los de
  `ActivityLapTrackerTest` siguen igual (RF-8.2).
- `GaitSample` gana `bikeCadence: Float?` (null por defecto). `ActivitySecond.toGaitSample()` le pone la de C1 o, si
  no hay, la de C2 (como RF-2.4).
- `GaitKind` gana `RIDE`, `INTERVAL`, `RECOVERY`. `STOPPED` es común y pasa al final del enum (los resúmenes la ponen
  la última; a pie el orden Corriendo, Andando, Parado no cambia). `lap_records.label` es texto: sin migración.
  `GaitSegmenter.windowFor` y `minDurationFor` ya tratan solo `STOPPED` aparte: valen tal cual.
- Los `when` sobre `GaitKind` que deben cubrir todos los casos: `GaitCardFormatter.icon` / `name` (textos de RF-9.2,
  T-08) y `FreeRideService.announceActivity`, que en la T-08 no vibra con las de bici (aún no llegan: no hay tracker
  de bici) y en la T-09 gana sus vibraciones (§8). Es la única línea del servicio que toca la T-08.
- `util/laps/BikeClassifier`: `bySpeed` (RF-7.2) y `byCadence` (RF-7.3) con sus constantes.
- `ActivityLapMode` sigue para a pie. Nuevo `BikeLapMode { OFF, SPEED, CADENCE }` (T-08, con su clasificador) +
  sensibilidad, guardado en `ActivityLapSettings` con claves aparte (`bike_mode`, `bike_sensitivity`) en la T-09
  (son preferencias de Android). La pastilla `ActivityLapToggle` enseña el
  de a pie o el de bici según el deporte elegido; en Auto, los dos (el de bici entra al pasar a Bici).
- `ActivityLapTracker` recibe el clasificador; para métricas usa el mismo `ActivitySecond`, que ya trae
  `bikeCadence1/2`.

## 8. Fase B: integración (R9, R10)
- Servicio: con `sport = BIKE` desde el inicio, el tracker se crea ya con el clasificador de bici. En Auto, ver la
  tabla de §4. El segundo 0 se manda igual que en la 010 (plan 010 §5.10) para que la primera vuelta empiece en 0.
- Avisos: `VIBRATION_RIDE` (2 cortas), `VIBRATION_INTERVAL` (3 largas), `VIBRATION_RECOVERY` (1 larga suave);
  `STOPPED` usa la de la 010. Textos en `LapRowFormatter.activityBanner` e iconos en `LapRowFormatter`/`LapExportRows`
  («Actividad · Intervalo», etc.).
- Detalle: `GaitSeriesBuilder.buildFromReadings(readings)` para sesiones sin GPS (velocidad 0, distancia 0: así
  `BikeClassifier.byCadence` da Parado sin cadencia, RF-7.3).
  `BikeSegmentsCard` con selector Velocidad / Cadencia + sensibilidad; textos en un `BikeCardFormatter` puro.

### 8 bis. Detalle de la T-09 (D16, D17)
- **Ajustes** (`util/ActivityLapSettings`): claves nuevas `bike_mode` (`BikeLapMode`, Apagado por defecto) y
  `bike_sensitivity` (`GaitSensitivity`, Normal por defecto) en las mismas preferencias `activity_laps`; `bikeMode` /
  `bikeSensitivity` como `StateFlow`. La de a pie no cambia.
- **Qué tracker toca** (`util/laps/ActivityLapSetup`, Kotlin puro): `ActivityLapSetup.of(sport, footMode, bikeMode,
  bikeSensitivity)` → null (apagado) o `(sport, sensitivity, classifier, needsGps, label)`. A pie: la sensibilidad
  de `ActivityLapMode` y `GaitClassifier`; en bici: la de bici y el clasificador de `BikeLapMode`; `needsGps` solo
  con Velocidad (RF-9.4).
- **Pastilla y ventana** (RF-7.5): `ActivityLapChip.value(sportMode, footMode, bikeMode)` y `isOn(…)` (Kotlin puro)
  dan el texto y el color. `ActivityLapToggleViewModel` gana `bikeMode`, `bikeSensitivity`, `sportMode` y los
  `set…`; `RideSettingsRow` abre `ActivityLapDialog` (en `ui/components/`), un `AlertDialog` con filas de
  `FilterChip`, como el selector de la tarjeta de tramos.
- **Servicio** (`FreeRideService`; sustituye la fila «Vueltas por actividad» de §4):
  | Punto | Cambio | Riesgo y cómo se evita |
  |---|---|---|
  | `startRide` | Lee también `bikeMode` / `bikeSensitivity`; `activitySetup = ActivityLapSetup.of(sport inicial, …)` y el tracker con su clasificador; `rideGpsSeen = false` | Solo se leen aquí, como hoy (RF-6.1) |
  | `updateSport` | Devuelve si el deporte cambió este segundo | Mismo tic |
  | `updateActivityLaps(switched)` | Se quita RF-6.8. Si `switched`: se suelta el tracker a pie sin `finish` y se crea el de bici (RF-9.3). Con `needsGps` y sin punto GPS aún, no se le manda nada. El primer segundo de cada tracker va precedido del segundo ancla: fin de la última vuelta de actividad del libro (`LapBook`), o 0 | Mismo `synchronized(activityLock)`; las vueltas ya añadidas no se tocan |
  | `saveGpsPoint` | `rideGpsSeen = true` (`@Volatile`) con la ruta en marcha | Solo una bandera |
  | `announceActivity` | Vibraciones de `RIDE`, `INTERVAL`, `RECOVERY` (la de Recuperación con amplitud baja) | — |
  | `resetToIdle` | `activitySetup = null` | Sin fugas |
  Al Detener, como hoy: el tracker que haya se cierra con `finish`. `NavGraph.kt`, `WorkoutService`, Room y
  `SensorManager` no se tocan.
- **Detalle** (R10): `GaitSeriesBuilder.build` pone también `bikeCadence` (la de la lectura de ese segundo, > 0; a pie
  no cambia nada: `GaitClassifier` no la mira). `buildFromReadings(readings)`: una muestra por segundo con lectura,
  velocidad 0 y distancia 0. `GaitSummary.build(samples, sensitivity, classifier)` y `GaitSegmentStats.avgBikeCadence`.
  `SessionDetailViewModel`: en bici con < 2 puntos GPS, la serie sale de las lecturas y `bikeHasGps = false`;
  `bikeCriterion` (Velocidad al abrir, no se guarda) y `bikeSummary`. `BikeCardFormatter`: título, criterios,
  resumen («🚴 Rodando · 3 tramos · 22:10 · 8,40 km»; sin GPS, sin km), filas (duración, distancia, km/h, pulso,
  rpm) y el aviso «Sin GPS: usa Cadencia», que en Velocidad sin GPS sustituye al resumen y las filas (RF-10.3).

## 8 ter. Hueco que representa la sesión o la vuelta (RF-2.5, D18) — T-09 bis
- `DualSlotSamples.primarySlot()` (Kotlin puro): el primer hueco con alguna lectura > 0; si ninguno la tiene, el
  primero con lecturas (como antes); si no hay lecturas, null. `primaryAvg` / `primaryMax` y el pulso mínimo de la
  sesión ya lo usan: sesión (`FreeRideService` al Detener), vueltas manuales y AUTO (`LapRecord.toLapData`) y vueltas
  por actividad (`ActivityLapTracker`, que ya solo añade lecturas > 0: allí no cambia nada).
- Sin cambios en Room, el servicio, `SensorManager` ni `NavGraph.kt`. El pulso no graba ceros: en la práctica no cambia.
- Tests en `DualSlotSamplesTest`: C1 solo con ceros y C2 con datos → C2; los dos con datos → C1; los dos solo con
  ceros → C1 (media 0, como antes). Los actuales siguen valiendo.

## 8 quater. Cadencia media sin ceros y «con paradas» (RF-2.6 a RF-2.8, D21) — T-12
- **Por qué cambia el cálculo:** hoy `DualSlotSamples` suma **cada mensaje** del sensor (no cada segundo), con
  ceros. En la ruta del 07/12 eso dio 11,7 rpm; el Garmin, por segundo y con ceros, 33,9; sin ceros, 52,4.
- **Núcleo puro (nuevo, con tests):** media de una lista de valores por segundo (`Float?`, null = sin dato) → media
  pedaleando (> 0) y media con paradas (no null). Sin Android.
- **Servicios:** cada segundo, por hueco, si el cadenciómetro emite se anota su rpm (también 0) para la sesión y las
  vueltas; si no emite, nada. Ruta libre (`FreeRideService`, tictac de 1 s) y Tabata (`WorkoutService`). Las vueltas
  por actividad (`ActivityLapTracker`) igual. Cambio del cálculo, no del ciclo de vida de los servicios.
- **Room:** campo nuevo `avgCadenceWithStops` (Float?, null en lo ya grabado) en `workout_sessions` y `lap_records`;
  migración **15 → 16** (la 13 → 14 la usó la papelera de la 019, `2e2c15c`, y la 14 → 15 el podómetro propio de la 021, `0e0be89`) con test de migración. Contratos de `SensorManager` sin cambios.
- **Excel:** columna «Cadencia media con paradas» en el resumen (Ruta y Tabata) y en la tabla de vueltas.
- **RF-2.8 (aprobada):** recalcular al abrir y al exportar desde `sensor_readings` (ya guardan solo cadencias > 0, así
  que su media es justo la sin ceros) y las horas de cada vuelta; no se guarda nada (constante `CADENCE_CALC_VERSION`
  preparada por si un día se guarda). Cobertura = filas con cadencia / segundos en marcha. En la ruta del 07/12, con
  la base copiada: 1205 filas con cadencia, media 48,2 rpm; cubre ~26 % de 4649 s (paradas + hueco del ANT+).
- **Copia antes de escribir:** el usuario copia la base del S22 (o la copia automática de la spec 017) antes de
  instalar la versión con la migración 15 → 16.
- **Comprobación:** la ruta del 07/12 (base copiada) y el FIT del Garmin: sin ceros ≈ 48–52 rpm.

## 9. Riesgos
- **Umbrales:** 5 / 3 km/h y 75 / 70 rpm son valores de partida (D6). Se fijan con un port en Python
  (`herramientas/bike_port.py`, `python -I`) sobre la salida del 03/12 y las siguientes, antes de la T-08.
- **Cadenciómetro intermitente:** en la salida del 03/12 hay rodajes de 80 s sin dato. Por eso RF-7.3 cuenta «sin dato
  y rodando» como Recuperación y no como Parado, y Auto exige 3 de 10 s pero no lo pierde nunca.
- **Una sola cadencia segundo a segundo:** desde la T-05 (RF-2.4) se graba C1 o, si no emite, C2. Las rutas grabadas
  antes con el cadenciómetro en C2 (p. ej. la del 03/12 17:41) no tienen cadencia por segundo: el detalle por
  cadencia no tendrá datos en ellas.
- **C1 un rato y C2 el resto (aceptado, 2026-12-03):** la cadencia media guardada de la sesión (`primaryAvg`) elige un
  hueco para toda la ruta (C1 si dio alguna lectura), y RF-2.4 elige cada segundo. Si C1 emite un rato (p. ej. el
  sensor de la spinning se despierta en casa) y C2 el resto, la media guardada es la de C1 y las lecturas por segundo
  casi todas de C2; la cadencia media del detalle, que se recalcula con las lecturas, enseña entonces la de C2. Con un
  solo cadenciómetro emitiendo (el caso normal) dan lo mismo.
- **«Emite» = dato en los últimos 5 s (aceptado, 2026-12-03, no se cambia ahora):** si el cadenciómetro deja de mandar
  al dejar de pedalear, durante hasta 5 s se puede grabar su último rpm en vez de 0. Ya pasaba con C1.
- **Room:** una columna nullable, mismo patrón que las dos últimas migraciones.
