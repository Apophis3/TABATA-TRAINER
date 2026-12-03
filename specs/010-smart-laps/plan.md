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
    de GPS. *(Aclarado en la 011, R5:)* salvo que sea una parada con el GPS callado (los dos puntos a ≤ 25 m y
    lecturas en ≥ 80 % de sus segundos): entonces cada segundo es una muestra parada (`specs/011-bike-mode/plan.md` §6).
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

## 5. Fase B — en directo (R6). Diseño del 2026-12-02 (tras validar la fase A)

### 5.1 El problema: cuándo queda fija una vuelta
Los cortes son retroactivos (RF-2.2) y un tramo corto se une al anterior (RF-2.4). En directo, el tramo que acaba de
confirmarse puede quedar corto y acabar unido al anterior, y dos tramos de la misma actividad que quedan juntos se
funden. Si la vuelta anterior se guardase en el momento del corte, a veces habría que deshacerla, y RF-6.5 (directo =
detalle) no se cumpliría.

**Regla:** la vuelta del tramo anterior (L) queda **fija** cuando el tramo en curso (C) es de otra actividad y ya dura
su mínimo (`minDurationFor(C)`: 30 s en Normal, 10 s si C es parada). A partir de ahí nada de lo que pase después puede
cambiar L: C ya no es corto, y es de otra actividad, así que no se funde con L. Es la misma cuenta que
`GaitSegmenter.mergeShort`, hecha sobre la marcha. Por eso la vuelta se guarda con su inicio y su fin reales (los del
corte retroactivo), aunque aparezca en la lista `minDurationFor(C)` segundos después del cambio.

Ejemplo en Normal: corres desde 2:02 → el cambio se confirma a 2:16 (ventana de 15 s con el 80 % corriendo) → la
vuelta «Andando 0:00–2:02» queda fija a 2:32.

*(Aclarado en la T-06:)* «C ya dura su mínimo» se mide hasta el **primer cambio aún sin confirmar** dentro de C, si lo
hay, y no hasta ahora. Como el corte es retroactivo, C puede acabar cerrándose en ese segundo. Ejemplo en Normal:
corres desde 1:40 y te paras a 2:05; a 2:10 el tramo de correr lleva 30 s, pero si la parada se confirma a 2:14,
correr acaba en 2:05 (25 s, corto) y se une a la vuelta anterior. Por eso `GaitSegmenter` da también
`pendingChangeSec` (de solo lectura), además de `currentStartSec`.

### 5.2 `util/laps/ActivityLapTracker` (Kotlin puro, nuevo)
- `ActivitySecond(tSec, wallMs, distanceM, speedKmh, spm?, hr1?, hr2?, bikeCadence1?, bikeCadence2?, steps?,
  elevationGainM?)`: una por segundo, con los contadores acumulados. Da el `GaitSample` del detector.
- `ActivityLapTracker(sensitivity)`:
  - `onSecond(s): ActivityTick`, con `fixed: List<ActivityLap>` (vueltas que quedan fijas este segundo, casi siempre
    vacío) y `changedTo: GaitKind?` (cambio que se confirma este segundo, para el aviso, ver 5.6).
  - `finish(endSec, endWallMs, endDistanceM): List<ActivityLap>`: cierra con las mismas reglas que
    `GaitSegmenter.segment` (RF-2.6) y descarta una vuelta final de menos de 5 s (RF-6.6).
  - Por dentro: un `GaitSegmenter` (tramos en bruto), la unión de cortos sobre la marcha (L, C y el «tramo corto
    inicial» que se pega al primero) y los `ActivitySecond` desde el inicio de L. Al fijar L, se calculan sus métricas
    sobre esos segundos y se borran: la memoria no pasa de la duración de L + C (1 h ≈ 3600 filas pequeñas).
  - `GaitSegmenter` gana `currentStartSec` y `pendingChangeSec` (aclarado en la T-06, ver 5.1), los dos de solo
    lectura, para saber cuánto dura C con seguridad. No cambia nada más.
- `ActivityLap(kind, startSec, endSec, startM, endM, startWallMs, endWallMs, avgHr, maxHr, avgBikeCadence,
  maxSpeedKmh, steps?, elevationGainM?, cadenceSource)`: las mismas métricas que una AUTO (RF-6.3). Pulso y cadencia:
  HR1/C1 si los hay, si no HR2/C2, como `DualSlotSamples.primaryAvg`. Pasos y desnivel: diferencia de contadores, como
  `LapBlockMetrics`.

### 5.3 `LapBook` y `LapData`
- `LapType.ACTIVITY` y `LapBook.addActivity(lap: ActivityLap): LapRecord`, con numeración propia (`activityCount`) y
  el orden global de siempre. No toca las ventanas AUTO ni MANUAL (RF-6.2).
- `LapData.label: GaitKind? = null`; `toEntity` guarda `label = label?.name` en `lap_records.label` (Room 12, ya hecha
  en la T-02). Sin cambios en Room.

### 5.4 Ajuste «Vueltas por actividad» (RF-6.1)
- `ActivityLapSettings` (`@Singleton`, preferencias `activity_laps`, igual que `RawLogSettings`): `OFF | SOFT | NORMAL |
  TWITCHY`, por defecto `OFF`.
- `ActivityLapToggle(compact)`: una pastilla junto a `RawLogToggle` en `FreeRideScreen` (vertical y horizontal), solo
  con la ruta sin iniciar. Al tocarla pasa por Apagado → Suave → Normal → Nerviosa.
- Va aquí (D2 = a, ver 5.8). Se moverá al apartado «Vueltas» cuando exista (visión completa en `spec.md`).

### 5.5 `FreeRideService`: cambios y análisis de impacto (Clave 3)
| Punto | Cambio | Riesgo y cómo se evita |
|---|---|---|
| Campos | `activityTracker: ActivityLapTracker?` y `_activityEvents: MutableSharedFlow<GaitKind>(extraBufferCapacity = 4)` | null = Apagado: con el ajuste apagado no se ejecuta nada nuevo |
| `startRide` | Lee `ActivityLapSettings` (inyectado con Hilt, como `RawLogSettings` en `RawSessionLogger`) y crea el tracker después de `lapBook.reset` | Cambiar el ajuste con la ruta en marcha no afecta a esa ruta (RF-6.1) |
| Tic de 1 s (`startTimer`) | Después de `updateSteps` y `updateBarometerGain`, construye el `ActivitySecond` con `_stats`, `currentHr1/2` frescos (< `HR_STALE_MS`) y `currentCounters()`, y llama a `onSecond` | Mismo bucle y mismo hilo que hoy; acceso con `synchronized(tracker)`, como `strideSpeedBins`, porque `stopRide` llega desde el hilo principal |
| Vuelta fija | `lapBook.addActivity` → `LapData` con `label` → `_laps.update { it + lap }` → `lapsCount` | Igual que `addAutoLap`; no toca `manualLapsCount` ni `currentLap*` |
| Pausa / reanudar | Ninguno: en pausa no hay tic y no llegan segundos (RF-2.5) | — |
| `stopRide` → `closePartialLaps` | `tracker.finish(...)` con el fin de la pausa si se para en pausa; añade las vueltas sin vibrar ni avisar (RF-6.6) | Se llama después de `timerJob.cancel()`, como los tramos finales AUTO/MANUAL |
| Bici (RF-6.8) | En el tic, si `_stats.anyCadenceActive`, `activityTracker = null` (dentro del mismo `synchronized`) y un `Log.d` | Desde ahí no hay `onSecond` ni `finish`: sin vueltas nuevas, sin aviso ni vibración; las ya añadidas no se tocan |
| `resetToIdle` | `activityTracker = null` | Sin fugas: el tracker solo vive mientras dura la ruta |
| No cambia | `onStartCommand`, `onDestroy`, `onTaskRemoved`, notificación, binder, sensores, GPS, series AUTO y MANUAL, aviso de km, `saveSensorReading` | — |

`NavGraph.kt` no se toca. `WorkoutService` no se toca.

### 5.6 Aviso (RF-6.4)
- Vibración propia, distinta de la del km (200-100-200 ms) y de la manual (80 ms): Corriendo = 3 cortas (70 ms), Andando =
  1 larga (400 ms), Parado = 2 largas (300-150-300 ms). Sin sonido.
- `activityEvents` → `FreeRideScreen` pinta arriba «🏃 Corriendo» / «🚶 Andando» / «⏸ Parado» durante ~1,5 s (igual
  que el aviso de vuelta manual).
- Avisa **al confirmarse el cambio** (D1 = a, ver 5.8): `ActivityTick.changedTo`. La vuelta aparece en la lista cuando
  queda fija (5.1).

### 5.7 Listas y exportación (RF-6.7)
- `LapRowFormatter`: estilo propio para ACTIVITY (color con contraste comprobado por `contrastRatio`) y etiqueta con
  icono y número de su serie («🏃2», «🚶3», «⏸1»).
- `LapTableModel` (tabla de la ventana 4) y `LapHistoryList`: la serie nueva sale con su estilo. `LapExportRows`:
  tipo «Actividad · Corriendo», etc.
- No cambian: `CurrentLapModel` y `SessionLapSummaryModel`, que solo miran las manuales. En el detalle, la tarjeta
  «Tramos andando / corriendo» (fase A) ya enseña los mismos tramos (RF-6.5).

### 5.8 Decisiones del usuario (2026-12-02): **D1 = (a)** avisa al confirmarse; **D2 = (a)** pastilla en Ruta
- **D1 — Cuándo avisa.** (a) Al confirmarse el cambio (15 s en Normal, 8 s en Nerviosa, 10 s en una parada Normal). Es rápido, pero si el
  tramo nuevo acaba siendo demasiado corto, la vuelta no se crea aunque haya avisado. (b) Cuando la vuelta queda fija
  (30 s en Normal, 15 s en Nerviosa, 10 s en una parada Normal). Nunca avisa en falso, pero en series de 30 s avisa casi
  al acabarlas. *Recomendado: (a).*
- **D2 — Dónde va el ajuste.** (a) Pastilla en la pantalla de Ruta, ya (5.4). (b) Un apartado «Vueltas» en los ajustes
  de cada actividad, como en la visión completa. Pero la app aún no tiene perfiles de actividad (correr, bici,
  montaña): eso es otra spec y retrasaría la fase B. *Recomendado: (a), y moverlo cuando exista el apartado «Vueltas».*

### 5.9 Diferencias aceptadas entre directo y detalle (RF-6.5)
En directo los segundos son los del cronómetro y los datos, los de `_stats`. En el detalle salen de los puntos GPS
interpolados y de las lecturas de Room. Coinciden salvo el redondeo y los huecos de GPS de más de 10 s, que el detalle
no cuenta y el directo sí.

### 5.10 Aclaraciones de la T-07 (2026-12-02, al integrar)
- **Ajuste:** el modo es `util/laps/ActivityLapMode` (`OFF | SOFT | NORMAL | TWITCHY`, Kotlin puro, con `next()` y
  su nombre en pantalla) y lo guarda `util/ActivityLapSettings` (preferencias `activity_laps`, clave `mode`). La
  pastilla `ActivityLapToggle()` va debajo de `RawLogToggle` (vertical y horizontal); no tiene versión tarjeta.
- **Segundo 0:** el primer tic del cronómetro es el segundo 1. En ese primer tic se manda antes al tracker un segundo
  `tSec = 0` (distancia 0, reloj del Iniciar, misma velocidad y pasos/min, sin pulso ni contadores) para que la primera
  vuelta empiece en 0, como las series AUTO y MANUAL y como la fase A (su primera muestra es `tSec = 0`).
- **Datos del segundo:** velocidad = `currentSpeedKmh`; pasos/min = `stepCadenceSpm.takeIf { it > 0 }` (lo mismo que
  `stepCadence` en Room); pulso solo si es fresco (< `HR_STALE_MS`, como `saveSensorReading`); contadores con
  `currentCounters()`.
- **Hilos:** `activityTracker` y todo lo que hace (incluido `lapBook.addActivity` y `_laps`) va dentro de
  `synchronized(activityLock)`. `closePartialLaps` suelta el tracker (`null`) antes de `finish`, así un tic que llegue
  tarde tras `timerJob.cancel()` ya no lo encuentra. *Riesgo previo, no cambiado:* `LapBook` no es seguro entre hilos
  y ya lo tocaban el GPS (AUTO) y el botón (MANUAL) sin cerrojo; la serie ACTIVITY añade el tic como tercer escritor.
- **Aviso:** fondo cian (`LapRowFormatter.ACTIVITY_COLOR`), debajo de los avisos de km y de vuelta manual si
  coinciden. Texto de `LapRowFormatter.activityBanner`.
- **Resumen de la tabla (ventana 4):** «Vueltas · N (A x · M y · Act z)»; «Act» solo si hay alguna. Antes las
  manuales se contaban como «todo lo que no es AUTO».
- **Exportación:** solo el Excel tiene hoja de vueltas; la columna «Tipo» dice «Actividad · Corriendo» (o
  «Actividad» si la fila no trae actividad).

## 6. Riesgos
- **Umbrales personales:** 145/135 pasos/min son valores típicos, no los del usuario. La fase A sirve para
  comprobarlos con salidas reales antes de la fase B. Si no encajan, se cambian en la spec.
- **El podómetro va con retraso** (media de 10 s, y Android puede agrupar pasos): el corte retroactivo puede caer
  unos segundos tarde. Se acepta ±5 s.
- **Room:** la migración añade dos columnas nullable con el mismo patrón que la 10→11, que ya funcionó en el móvil.
