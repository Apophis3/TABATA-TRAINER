# Plan 010 — Vueltas por actividad (andar ↔ correr y paradas)

Estado: **borrador, pendiente de aprobación del usuario** (junto con `spec.md`).

## 1. Detector `util/laps/GaitSegmenter` (R1, R2, R3)
- Kotlin puro, sin Android. Tipos:
  - `enum class GaitKind { RUN, WALK, STOPPED }`
  - `enum class GaitSensitivity(confirmSec, stopMinSec, minSegmentSec) { SOFT(25,20,45), NORMAL(15,10,30), TWITCHY(8,6,15) }`
  - `data class GaitSample(tSec: Int, distanceM: Float, speedKmh: Float, spm: Int?, hr: Int?)`
  - `data class GaitSegment(kind, startSec, endSec, startM, endM)` con `durationSec`, `distanceM`, `paceSecPerKm`.
- `classify(sample, previous: GaitKind?)`: aplica RF-1.2 a RF-1.6. `spm == null` activa el modo solo velocidad.
- **En directo:** `onSample(sample): GaitSegment?` devuelve el tramo que **se cierra** cuando un cambio queda
  confirmado (RF-2.1). Por dentro:
  - `candidate` es la primera muestra cuya clase difiere del tramo en curso. Desde ahí se cuentan los segundos de
    la clase nueva y de las demás.
  - Si en la ventana de `confirmSec` (o de `stopMinSec` si la clase nueva es STOPPED) la clase nueva llega al 80 %,
    el corte se hace en `candidate` (retroactivo, RF-2.2). Si cae por debajo y deja de ser posible llegar, el
    candidato se descarta.
  - Búfer de las últimas `max(confirmSec, stopMinSec)` muestras para saber los metros y segundos del candidato.
- `finish(endSec, endM): GaitSegment?` cierra el último tramo (RF-2.6).
- **En diferido:** `segment(samples, sensitivity): List<GaitSegment>` llama a `onSample` en bucle y a `finish`.
  Después aplica la unión de tramos cortos (RF-2.4) con `mergeShort(segments, minSegmentSec)`, que es una función
  pura. En directo, la unión se hace igual: un tramo cerrado más corto que `minSegmentSec` no se publica y se
  alarga el anterior. Así el directo y el diferido dan lo mismo (RF-6.5).
- Pausa: el servicio no le pasa muestras en pausa. Los segundos son los del cronómetro, que no avanza en pausa
  (RF-2.5).

## 2. Room 11 → 12 (R5 y la fase B)
- `sensor_readings.stepCadence INTEGER` (nullable): pasos/min de ese segundo.
- `lap_records.label TEXT` (nullable): `"RUN" | "WALK" | "STOPPED"`, solo para las vueltas `type = "ACTIVITY"`.
- Una sola migración, igual que la 10→11: `MIGRATION_11_12_STATEMENTS` con dos `ALTER TABLE … ADD COLUMN`,
  `MIGRATION_11_12`, añadirla a `ALL_MIGRATIONS` y poner `AppDatabase.version = 12`.
- Test `ActivityLapMigrationTest` con el patrón de `SessionStrideMigrationTest`.

## 3. Grabar los pasos/min (R5) — `FreeRideService.saveSensorReading`
- Añadir `stepCadence = s.stepCadenceSpm.takeIf { it > 0 }` a la fila.
- La condición de salida pasa a: no hay HR1, ni HR2, ni cadencia, **ni** pasos/min.
- No cambia nada más del servicio: ni el ciclo de vida, ni el tic de 1 s, ni las vueltas. `WorkoutService` no se
  toca (el campo nuevo queda null).

## 4. Fase A — `util/laps/GaitSeriesBuilder` y la tarjeta del detalle (R4)
- `GaitSeriesBuilder.build(points: List<GpsPointEntity>, readings: List<SensorReadingEntity>): List<GaitSample>`,
  Kotlin puro:
  - La distancia acumulada es la suma de haversine entre puntos seguidos (la de `ExportUtils`; `GpsManager` usa
    `Location.distanceTo`, que no existe en los tests JVM, y la diferencia es < 0,5 %). Un salto > 50 m/s entre dos
    puntos no suma (salto de GPS). *(Aclarado en la T-03:)* tampoco suma lo recorrido en un hueco de más de 10 s
    (pausa o pérdida de GPS: sería distancia sin tiempo dentro de un tramo) ni entre dos puntos con la misma hora.
  - Una muestra por segundo desde el primer punto: la velocidad del punto (`speed` en m/s → km/h) y la distancia se
    interpolan. Los segundos con un hueco de puntos de más de 10 s no generan muestras, porque son pausas o pérdida
    de GPS.
  - Los pasos/min y el pulso salen de la lectura de ese segundo (`timestamp / 1000`), o null si no la hay.
  - `tSec` cuenta solo los segundos con muestra, que es lo más parecido al cronómetro sin pausas.
- `GaitSummary(segments, hasSteps)` con totales por actividad. El pulso medio y los pasos/min de cada tramo se
  calculan sobre las muestras del tramo.
- `SessionDetailViewModel`: ya carga `gpsPoints`. Añadir la carga de `getReadingsForSessionSync`, un
  `MutableStateFlow<GaitSensitivity>(NORMAL)` y `gaitSummary: StateFlow<GaitSummary?>` combinados (el cálculo en
  `Dispatchers.Default`). La UI solo lo pinta (constitución, punto 2).
- `GaitSegmentsCard` en `SessionDetailScreen.kt`, después de la tarjeta de zancada: tres `FilterChip` para la
  sensibilidad, el resumen y las filas de RF-4.3 y RF-4.4, y el aviso de RF-4.5. Formatos de tiempo y ritmo
  reutilizando `PaceCalculator` y `LapRowFormatter` donde encajen.

## 5. Fase B — en directo (R6). Se diseña en detalle al llegar, con análisis de impacto (Clave 3)
- `LapType.ACTIVITY` en `LapBook` con su propia serie (`activityCount`) y `addActivity(segment, label, endWallMs)`.
  No toca las series AUTO y MANUAL.
- `ActivityLapSettings` (preferencias, mismo patrón que `RawLogSettings`) y el selector compacto
  `ActivityLapToggle`, junto a `RawLogToggle` en `FreeRideScreen` (solo antes de Iniciar).
- `FreeRideService`:
  - En `startRide` lee el ajuste (si es Apagado, no se crea el detector).
  - En el tic de 1 s, después de `updateSteps`, construye un `GaitSample` y llama a `onSample`.
  - Métricas por tramo con `DualSlotSamples` y `LapBlockMetrics`, como el AUTO.
  - Vibración por actividad y `activityEvents: SharedFlow` para el aviso.
  - En `stopRide`, `finish()` con la regla de ≥ 5 s.
  - Sin cambios en el ciclo de vida.
- `LapData`/`toEntity` llevan `label`. Revisar `LapTableModel`, `SessionLapSummaryModel`, `LapExportRows` y
  `LapRowFormatter` para la serie nueva.

## 6. Riesgos
- **Umbrales personales:** 145/135 pasos/min son valores típicos, no los del usuario. La fase A sirve para
  comprobarlos con salidas reales antes de la fase B. Si no encajan, se cambian en la spec.
- **El podómetro va con retraso** (media de 10 s, y Android puede agrupar pasos): el corte retroactivo puede caer
  unos segundos tarde. Se acepta ±5 s.
- **Room:** la migración añade dos columnas nullable con el mismo patrón que la 10→11, que ya funcionó en el móvil.
