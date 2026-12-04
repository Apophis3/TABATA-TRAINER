# Plan 013 — Vueltas por zonas de pulso

Estado: **borrador, pendiente de aprobación del usuario** (junto con `spec.md`, 2026-12-04). Se revisa contra el
código cuando estén cerradas la 011 y la 012: los nombres de abajo son los de `main` en `30b77f8`.

## 1. Port en Python antes del Kotlin (T-01) — `specs/013-hr-zone-laps/herramientas/hr_zone_port.py`
- Como `bike_port.py` de la 011: `python -I`, sobre una copia de la base del S22 en modo lectura (`adb exec-out
  run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db`, y `-wal` y `-shm`, en el scratchpad).
- Repite el motor de la 010 (confirmación al 80 %, corte retroactivo, tramo mínimo, unión) con un clasificador por
  zonas (D1, D5, D7) y la FC de R3+ del usuario (176).
- Mide sobre sesiones con pulso:
  - **Histéresis (D7):** cuántas vueltas salen con 0, 3 y 5 lpm, por sensibilidad. Se queda el valor que no parte
    tramos por el baile del pulso en un límite.
  - **Retraso (D6):** en la spinning `c7344122` (Intervalo 4:06–5:00 por cadencia) y en salidas con paradas
    anotadas, segundos entre el cambio de cadencia o velocidad y el cambio de zona.
  - **Sugerencia «más alta grabada» (RF-1.2):** si hay picos falsos de la banda (saltos de > 30 lpm en 1–2 s).
- Resultado en `tasks.md` (T-01) y, si cambia algún número, en la spec.

## 2. Zonas y clasificador — Kotlin puro, `util/laps/` (T-02)
- `HrZones(r3PlusHr: Int)`: límites en lpm de D1 (70 / 80 / 90 / 98 / 100 %) (`bounds`, redondeo a entero), `zoneOf(hr, previous)` con la
  histéresis de D7 (`HYSTERESIS_BPM`, el valor del port), `rangeLabel(zone)` («R1 · Umbral aeróbico · 123–140 lpm», RF-1.3); por encima del 100 %, R4.
- `GaitKind` gana `R0`, `R1`, `R2`, `R3`, `R3_PLUS`, `R4` (Pallarés, D1; en pantalla «R3+»). `STOPPED` sigue el último (los resúmenes lo ponen al final). `lap_records.label` es
  texto: sin migración (D8). Los `when` exhaustivos sobre `GaitKind` que hay que completar: `GaitCardFormatter.icon`
  y `name` (nombre «R2», icono ❤️) y `FreeRideService.announceActivity` (§5).
  `GaitSensitivity.windowFor` / `minDurationFor` ya tratan solo `STOPPED` aparte: valen tal cual.
- `HrZoneClassifier(zones)`: un `GaitClassify` (`(GaitSample, GaitKind?) -> GaitKind`) que mira `GaitSample.hr`
  (D5: el que ya trae la muestra; ver §4) y, sin pulso, devuelve el anterior (RF-2.2). Nunca `STOPPED` (D4).
- Tests: `HrZonesTest` (límites con FC de R3+ 176: R1 desde 123, R2 desde 141, R3 desde 158, R3+ desde 172, R4
  desde 177; subir al límite exacto; bajar solo 3 lpm por debajo; muy bajo = R0; 176 = R3+; 177 = R4), `HrZoneClassifierTest` (sin pulso mantiene; nunca Parado), y en `ActivityLapTrackerTest`: directo =
  diferido con el clasificador de zonas en series aleatorias, como en la 011. Los de la 010 / 011 sin cambios.

## 3. FC de R3+ (T-03) — sobre la pantalla Ajustes de la 012
- `util/HeartRateSettings` (`@Singleton`, preferencias `heart_rate`, clave `r3_plus_hr`, sin valor = null), como
  `RideSportSettings`. `r3PlusHr: StateFlow<Int?>`; `setR3PlusHr(120..230)`. Claves `birth_year` / `birth_month`
  (opcionales, D2).
- `util/laps/HrMaxSuggestions` (puro): `ageOn(birthYear, birthMonth, today)`; `byAge(age) = round(208 − 0,7 ×
  age)`; `highestRecorded(...)`. Test con el caso del usuario: septiembre de 1974 → 52 años el 2026-12-04 → 172.
- `SessionDao`: consulta nueva de solo lectura con la sesión de pulso máximo y su fecha (`getMaxHeartRateEver()` ya
  existe pero sin fecha). Sin cambios de esquema.
- Ajustes (012): apartado «Pulso» con el campo, la estimación por edad con «Usar», la más alta grabada (solo
  información) y las seis zonas (RF-1.1 a RF-1.3).
  El diseño de la pantalla sale del de la 012 cuando exista.
- Tests: `HrMaxSuggestionsTest`.

## 4. Pulso por segundo para el tracker y el detalle
- **Directo:** `ActivitySecond` ya trae `hr1` y `hr2`, pero `toGaitSample()` solo pasa `hr1`. Para D5, pone en
  `hr` el de HR1 si > 0 y, si no, el de HR2 (como ya hace con `bikeCadence`). Sin cambios en el servicio por esto.
- **Detalle:** `GaitSeriesBuilder` pone `hr = reading.heartRate` (HR1). Para D5, `heartRate ?: heartRate2` (> 0).
  `sensor_readings` ya guarda las dos columnas: sin migración.

## 5. Ajuste del criterio y servicio (T-04) — análisis de impacto (Clave 3)
- **A pie:** hoy `ActivityLapMode` junta encendido y sensibilidad (Apagado / Suave / Normal / Nerviosa). Se añade
  `FootLapCriterion { GAIT, ZONES }` en las mismas preferencias `activity_laps`, clave nueva `foot_criterion`
  (GAIT por defecto): lo guardado hoy sigue valiendo igual. Con ZONES se usa la sensibilidad de `ActivityLapMode`.
- **Bici:** `BikeLapMode` gana `ZONES`. Su clasificador necesita la FC de R3+: `BikeLapMode.classifier` deja de ser fijo
  para ZONES y lo construye `ActivityLapSetup`.
- `ActivityLapSetup.of(sport, footMode, footCriterion, bikeMode, bikeSensitivity, hrZones: HrZones?)`: con ZONES y
  `hrZones == null` → null (apagado, RF-3.3). Campo nuevo `needsHr` (como `needsGps`, RF-2.2). `label` «A pie · Zonas ·
  Normal» / «Bici · Zonas · Normal». `ActivityLapChip.value` / `isOn` con el criterio (RF-3.2).
- Ventana `ActivityLapDialog` (011, RF-7.5): fila «Criterio» también a pie; «Zonas» deshabilitado con la nota y el
  botón a Ajustes si no hay FC de R3+ (RF-3.3). El botón navega con la ruta `settings` de la 012: **toca
  `NavGraph.kt`** solo si la 012 no deja ya una forma de abrir Ajustes desde la Ruta (se revisa en T-04).
- `FreeRideService`:
  | Punto | Cambio | Riesgo y cómo se evita |
  |---|---|---|
  | `startRide` | Lee también `foot_criterion` y la FC de R3+; `HrZones` una vez | Solo se leen aquí (RF-1.4) |
  | `updateActivityLaps` | Con `needsHr` y sin pulso aún, no se le manda nada al tracker (como `needsGps`); al llegar el primero, ancla de la 011 (RF-9.3) | Mismo `synchronized(activityLock)`, mismo tic |
  | Cambio a Bici en Auto | Igual que la 011: se suelta el tracker a pie y se crea el de bici aunque los dos sean Zonas (RF-3.4) | Sin cambios de lógica |
  | `announceActivity` | `R0`…`R4`: 1 a 6 pulsos cortos (RF-4.2); el banner lleva el pulso del momento | El `when` exhaustivo obliga a cubrirlos |
  | No cambia | `onStartCommand`, `onDestroy`, `onTaskRemoved`, notificación, sensores, GPS, Room, series AUTO y MANUAL | — |
- `FreeRideScreen`: el banner de actividad con «❤️ R2 · 150 lpm» (`LapRowFormatter.activityBanner`).
- `WorkoutService`, Room y `SensorManager` no se tocan.
- Tests: `ActivityLapSetupTest` (Zonas a pie y en bici; sin FC de R3+ = apagado; `needsHr`), `ActivityLapChip`,
  `LapRowFormatterTest` (banner y etiquetas «Actividad · R2»).

## 6. Detalle (T-05)
- `util/laps/HrZoneTime` (puro): tiempo por zona a partir de las lecturas por segundo y `HrZones`, **sin**
  histéresis (es tiempo en zona, no tramos), con %; segundos sin pulso fuera.
- `SessionDetailViewModel`: `hrZones` desde `HeartRateSettings`; `zoneTime` y `zoneSummary` (con
  `GaitSummary.build(samples, sensitivity, HrZoneClassifier(zones))`, que ya acepta clasificador desde la 011).
  Sin GPS, la serie de lecturas de la 011 (`buildFromReadings`), que ya trae el pulso.
- Tarjetas «Tiempo en zonas» y «Tramos por zonas» (RF-5.1, RF-5.2) con un `HrZoneCardFormatter` puro, como
  `BikeCardFormatter`.
- Tabla de vueltas del detalle y exportación: la etiqueta de zona ya llega por `label` (RF-5.3).
- Tests: `HrZoneTimeTest`, `HrZoneCardFormatterTest`, `LapExportTest` (etiqueta de zona).

## 7. Riesgos
- **Retraso del pulso (D6):** las vueltas empiezan tarde respecto al cambio de esfuerzo. Lo mide el port; corregirlo
  es una decisión aparte.
- **R4 por pulso es un convenio** (D1): por encima de la FC de R3+ también se llega por calor, cansancio o deriva
  cardiaca sin ir en R4; y R5–R6, cortos, salen como R3+ o R4 (o más abajo, por el retraso). Es una limitación del
  pulso, no de la app.
- **Muchas vueltas:** con seis zonas y el pulso cerca de un límite, Nerviosa puede dar muchas. Histéresis (D7) y
  tramo mínimo (010) lo limitan; el port da cifras por sensibilidad.
- **FC de R3+ mal puesta:** todo cae en R0 o en R4. RF-1.3 enseña los lpm de cada zona para comprobarlo; la sugerencia
  «más alta grabada» puede ser un pico falso (por eso lleva fecha y no se aplica sola).
- **FC de R3+ cambiada después (D8):** el detalle de sesiones antiguas se recalcula; las vueltas guardadas no.
- **Banda que se cae:** sin pulso se mantiene la zona (RF-2.2); una caída larga alarga la vuelta en curso.
