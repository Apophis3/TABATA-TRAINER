# Tasks 011 — Modo bici

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4): el agente no empieza la siguiente sin que el usuario lo diga. Antes de la T-01, el usuario aprueba
`spec.md` y `plan.md` (revisados el 2026-12-03 con D5–D9).

### Fase A — la ruta sabe si es a pie o en bici
- [x] T-01 **Deporte (sin Android).** Validada el 2026-12-03: `./gradlew test` = 504/504 (18 nuevos);
  port `herramientas/sport_port.py`. `RideSport`, `RideSportMode`, `RideSportDetector` y
  `RideSport.ofLegacy(activityType, sport, avgCadence)` (`plan.md` §1; RF-1.1, RF-1.3, RF-1.4, RF-1.5, RF-2.2, D9).
  Tests: `RideSportDetectorTest` (Auto empieza a pie; 3 de 10 s pasa a bici; 2 de 10 no; un dato suelto no; fijo
  hasta el final aunque deje de pedalear; A pie / Bici forzados no cambian; `switchedThisSecond` solo en el segundo
  del cambio; sesiones antiguas `FREE_RIDE` con y sin cadencia; Tabata = sin deporte).
- [x] T-02 **Guardar el deporte.** Validada el 2026-12-03: `./gradlew test` = 511/511 (7 nuevos). Room 12 → 13 `workout_sessions.sport` (§2; RF-2.1). Tests:
  `RideSportMigrationTest` y `LapMigrationTest` hasta la 13.
- [x] T-03 **Servicio y ajuste.** Validada el 2026-12-03: `./gradlew test` = 511/511; prueba en el S22 (Auto pasa a
  Bici a los 15 s girando la biela, Logcat; base en versión 13 con `sport = BIKE` / `FOOT` y las antiguas en null). `RideSportSettings` + `RideSportToggle` (§3; RF-1.2) y `FreeRideService` (§4:
  detector en el tic, `FreeRideStats.sport`, guardado al Detener; RF-1.3, RF-1.6, RF-2.1, RF-2.3). Repasar antes la
  tabla de impacto contra el código (Clave 3). Sin la parte de fase B de §4 (vueltas por actividad), que va en la T-08.
- [ ] T-04 **Pantalla en vivo en bici** (§5 pantalla; RF-3.1 a RF-3.5, RF-6.1, D8). Tests:
  `CadenceDisplayPolicyTest` (en Bici siempre rpm, nunca ritmo; sin cadenciómetro conectado, velocidad media de la
  ruta), `CurrentLapModelTest`, `LapRowFormatterTest` con `sport = BIKE` (y a pie sin cambios).
- [ ] T-05 **Detalle en bici, tabla de vueltas, exportación y paradas** (§5 detalle, §6; RF-4.1 a RF-4.4, RF-5.1 a
  RF-5.3, D5, D7).
  - Deporte en `loadSession` de `SessionDetailViewModel`, sin mover nada más.
  - Tests: `LapTableModelTest`, `SessionLapSummaryModelTest` y `LapExportTest` con `sport = BIKE` (km/h y rpm) y a pie
    sin cambios (RF-4.4); `GaitSeriesBuilderTest`: parada real (≤ 25 m y lecturas ≥ 80 %) = parado; GPS perdido en
    marcha (> 25 m) = sin muestras; lecturas < 80 % = sin muestras; sin lecturas = sin muestras; los 16 actuales
    siguen valiendo.
  - Port en Python (`specs/011-bike-mode/herramientas/`, `python -I`): el agente copia la base del S22 en modo lectura
    (`adb exec-out run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db`, y `-wal` y `-shm`) y repite la
    comprobación de D5 sobre la salida del 03/12: los 17 huecos de parada (0–1,6 m, lecturas 96–100 %) cuentan como
    parado y el de 48 m del minuto 21 (51 %) no. La serie debe cubrir ~23 min con las dos paradas de ~6 min (RF-5.3).
- [ ] T-06 **Prueba del usuario (fase A).** Compilar, `./gradlew test`, instalar y salir en bici con el ajuste en Auto
  (y una vuelta corta andando con Auto, que debe seguir a pie). Evidencia: total de tests (leído del XML), capturas de
  la pantalla en bici parado y rodando, y el detalle de la sesión (deporte, sin zancada, tarjeta con las paradas,
  tabla de vueltas y exportación en km/h y rpm). Cubre R1 a R6.

### Fase B — vueltas por actividad en bici
- [ ] T-07 **Motor común y clasificadores (sin Android)** (§7, §9 umbrales; RF-7.1 a RF-7.4, RF-8.1, RF-8.2, D6).
  `GaitSegmenter` con clasificador, `GaitKind` nuevos, `BikeClassifier` (5 / 3 km/h y 75 / 70 rpm de partida),
  `BikeLapMode` y `ActivityLapTracker` con clasificador. Antes, umbrales fijados con `herramientas/bike_port.py` sobre
  las salidas reales. Tests: los de la 010 sin cambios, `BikeClassifierTest`, y directo = diferido con el
  clasificador de bici en series aleatorias.
- [ ] T-08 **Integración, avisos y tarjeta «Tramos en bici»** (§4 fila «Vueltas por actividad», §8; RF-9.1 a RF-9.4,
  RF-10.1 a RF-10.3). Tests: `LapRowFormatterTest`, `LapExportTest` (etiquetas de actividad de bici),
  `BikeCardFormatterTest`, `GaitSeriesBuilderTest` (serie sin GPS).
- [ ] T-09 **Prueba del usuario (fase B).** Salida en bici con Velocidad · Normal y otra con Cadencia · Normal
  (anotar paradas e intervalos reales), y una sesión corta de spinning con Cadencia. Evidencia: lista de vueltas en
  vivo, Logcat de los cortes y el detalle. Cubre R7 a R10; con lo anotado se revisan los umbrales (RF-7.4).
