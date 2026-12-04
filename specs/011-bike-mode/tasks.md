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
  tabla de impacto contra el código (Clave 3). Sin la parte de fase B de §4 (vueltas por actividad), que va en la T-09.
- [x] T-04 **Pantalla en vivo en bici** (§3 fila de ajustes, §5 pantalla; RF-1.7, RF-3.1 a RF-3.6, RF-6.1, D8, D10,
  D11). Validada el 2026-12-03: `./gradlew test` = 530/530 (19 nuevos); capturas del S22 con la fila de ajustes,
  la tarjeta de cadencia única (C1 en la spinning, C2 en la bici de carretera), la página 3 en bici y la cabecera de
  la página 4. La franja «Última vuelta» y una fila de la tabla con una vuelta real quedan para la T-06. Tests:
  `CadenceDisplayPolicyTest` (en Bici siempre rpm, nunca ritmo; sin cadenciómetro conectado, velocidad media de la
  ruta; tarjeta única con un cadenciómetro, partida con los dos, se queda sin ninguno, esperas de 8 s y 2 s),
  `CurrentLapModelTest`, `LapRowFormatterTest` y `LapTableModelTest` (tabla en vivo de la página 4) con
  `sport = BIKE` (y a pie sin cambios).
- [x] T-05 **Detalle en bici, exportación, paradas y cadencia de C1 o C2** (§4 fila `saveSensorReading`, §5 detalle,
  §6, §6 bis; RF-2.4, RF-4.1 a RF-4.4, RF-5.1 a RF-5.3, D5, D7, D12). Validada el 2026-12-03: `./gradlew test` =
  549/549 (19 nuevos); port `herramientas/stop_gap_port.py`: en `ac20a013` los 17 huecos de parada (0–1,6 m,
  96–100 %) son parado y el de 48,6 m (51 %) no; la serie pasa de 10:30 a 21:11 (lo que falta: ese hueco de 63 s,
  9 s antes del primer punto, 32 s tras el último y 12 s sin lecturas) con las paradas 5:32–11:56 y 15:23–21:10.
  `74fc985b` no tiene huecos de más de 10 s; confirma el estado de antes de RF-2.4 (0 de 110 lecturas con cadencia,
  6 vueltas `BIKE_SENSOR` con cadencia, media 24,6 rpm).
  - Deporte en `loadSession` de `SessionDetailViewModel`, sin mover nada más.
  - `RecordedCadence` y `saveSensorReading` graban C1 o, si no emite, C2 (RF-2.4). Test: `RecordedCadenceTest`.
  - Tests: `SessionLapSummaryModelTest` y `LapExportTest` con `sport = BIKE` (km/h y rpm) y a pie sin cambios
    (RF-4.4; `LapTableModelTest` pasó a la T-04); `GaitSeriesBuilderTest`: parada real (≤ 25 m y lecturas ≥ 80 %) = parado; GPS perdido en
    marcha (> 25 m) = sin muestras; lecturas < 80 % = sin muestras; sin lecturas = sin muestras; los 16 actuales
    siguen valiendo.
  - Port en Python (`specs/011-bike-mode/herramientas/`, `python -I`): el agente copia la base del S22 en modo lectura
    (`adb exec-out run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db`, y `-wal` y `-shm`) y repite la
    comprobación de D5 sobre la salida del 03/12: los 17 huecos de parada (0–1,6 m, lecturas 96–100 %) cuentan como
    parado y el de 48 m del minuto 21 (51 %) no. La serie debe cubrir ~23 min con las dos paradas de ~6 min (RF-5.3).
    Segundo caso de paradas: la ruta `74fc985b` (03/12 18:14, Bici, con GPS). De esa ruta se confirma además el estado
    de antes de RF-2.4 (lecturas por segundo sin cadencia, vueltas y media de la sesión con la de C2); la comprobación
    real de RF-2.4 es de la T-06.
- [ ] T-06 **Deporte en el detalle y prueba del usuario (fase A)** (§5 «Deporte en la cabecera»; RF-4.5, D13).
  - Agente: `SessionHeader` enseña «Bici» / «A pie» junto a «GPS» (rutas; Tabata nada). Sin tests nuevos: el total
    sigue en 549.
  - Usuario: compilar, `./gradlew test`, instalar y salir en bici con el ajuste en Auto (y una vuelta corta andando con
  Auto, que debe seguir a pie, con **una parada de 1 min o más quieto**). **Ubicación del móvil activada.** El
  cadenciómetro de la spinning no debe emitir durante el paseo. Evidencia: total de tests (leído del XML), capturas de
  la pantalla en bici parado y rodando, el detalle de la salida en bici («Bici» en la cabecera, sin zancada ni
  «Tramos andando / corriendo», tabla de vueltas y exportación en km/h y rpm) y el del paseo («A pie» en la cabecera y
  la parada como «Parado» en «Tramos andando / corriendo»). Las paradas de la salida en bici no tienen tarjeta en la
  fase A (RF-4.2): el agente las comprueba con `herramientas/stop_gap_port.py` sobre la base copiada. Pendiente de la T-04: pulsar
  **NUEVA VUELTA con la ruta en marcha** y, **antes de Detener**, capturar la franja «Última vuelta» de la página 3
  («Vel. media», «Cadencia» en rpm) y la fila M1 de la página 4 («Vel.», «V. máx», «Cadencia» en rpm); y una captura
  en horizontal. RF-2.4: la salida en bici con el cadenciómetro de carretera en **C2** debe tener cadencia en sus
  lecturas por segundo (el agente lo comprueba copiando la base). Cubre R1 a R6.
  - Primera prueba (2026-12-03, APK BUILD 179, sin la T-07): detalle de la bici y del paseo, Excel y port bien
    (`traspaso.md`). Falta repetirla con T-06 + T-07: total de tests (552), parada de 1 min a pie, bici con el
    cadenciómetro en C2 (RF-2.4) y las capturas en marcha.

- [ ] T-07 **Casilla HR2 solo con pulsómetro en HR2** (§5 ter; RF-3.7, D14; cambia «siguen 9 casillas» de la spec
  007, R7.2). Se programa justo después de la T-06 y se prueba en la misma salida que la repetición de la T-06.
  - Agente: `HeartRateCardPolicy.showsHr2LapCell`; página 3 con 8 o 9 casillas en vertical y en horizontal; Log al
    cambiar. Tests nuevos en `HeartRateCardPolicyTest`. Los demás sitios con HR2 en vivo (§5 ter) no se tocan.
  - Usuario: tests (total leído del XML), instalar y, con un solo pulsómetro, capturas de la página 3 en vertical y
    en horizontal (8 casillas, sin HR2) y la línea «casilla HR2 de la vuelta: no» del Logcat. Si hay una segunda
    banda a mano: encenderla a mitad de ruta, aceptarla en el aviso y ver que aparece la casilla HR2.

### Fase B — vueltas por actividad en bici
- [x] T-08 **Motor común y clasificadores (sin Android)** (§7, §9 umbrales; RF-7.1 a RF-7.4, RF-8.1, RF-8.2, D6).
  **Validada el 2026-12-04: `./gradlew test` = 568/568 (16 nuevos).** El usuario la mandó
  empezar con la T-06 y la T-07 aún sin la prueba en la calle. Port: se quedan los umbrales (RF-7.4). Nuevos
  `BikeClassifier`, `BikeLapMode` y `BikeClassifierTest` (13); 3 más en `ActivityLapTrackerTest` (directo = diferido
  en bici con los dos criterios, cadencia de C1 o C2, vueltas de bici con su cadencia). El guardado de `BikeLapMode`
  en `ActivityLapSettings` pasa a la T-09.
  `GaitSegmenter` con clasificador, `GaitKind` nuevos, `BikeClassifier` (5 / 3 km/h y 75 / 70 rpm de partida),
  `BikeLapMode` y `ActivityLapTracker` con clasificador. Antes, umbrales fijados con `herramientas/bike_port.py` sobre
  las salidas reales. Tests: los de la 010 sin cambios, `BikeClassifierTest`, y directo = diferido con el
  clasificador de bici en series aleatorias.
- [ ] T-09 **Integración, avisos y tarjeta «Tramos en bici»** (§4 fila «Vueltas por actividad», §8; RF-9.1 a RF-9.4,
  RF-10.1 a RF-10.3). Tests: `LapRowFormatterTest`, `LapExportTest` (etiquetas de actividad de bici),
  `BikeCardFormatterTest`, `GaitSeriesBuilderTest` (serie sin GPS).
- [ ] T-10 **Prueba del usuario (fase B).** Salida en bici con Velocidad · Normal y otra con Cadencia · Normal
  (anotar paradas e intervalos reales), y una sesión corta de spinning con Cadencia. Evidencia: lista de vueltas en
  vivo, Logcat de los cortes y el detalle. Cubre R7 a R10; con lo anotado se revisan los umbrales (RF-7.4).
