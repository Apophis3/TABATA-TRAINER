# Tasks 010 — Vueltas por actividad (andar ↔ correr y paradas)

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4): el agente no empieza la siguiente sin que el usuario lo diga.

### Fase A — en diferido
- [x] T-01 **Detector.** *(Validada 2026-12-02: `./gradlew test` 421/421, `GaitSegmenterTest` 22/22.)* `GaitSegmenter` (clasificar, cortes con confirmación al 80 %, corte retroactivo, paradas,
  unión de tramos cortos, sensibilidades, modo solo velocidad). Tests: `GaitSegmenterTest`, con series sintéticas
  (andar → correr → parar, parpadeo que no corta, histéresis 135–145, corte en el segundo exacto, tramo corto
  unido, `onSample` en bucle = `segment`).
- [x] T-02 **Guardar pasos/min.** *(Validada 2026-12-02: `./gradlew test` 427/427, `ActivityLapMigrationTest` 6/6.
  También se ajustó `LapMigrationTest` (7/7) para que ignore `label` y la cadena llegue a la 12.)* Room 11→12 (`sensor_readings.stepCadence`, `lap_records.label`) y
  `saveSensorReading`. Tests: `ActivityLapMigrationTest`.
- [x] T-03 **Series desde Room.** *(Validada 2026-12-02: `./gradlew test` 443/443, `GaitSeriesBuilderTest` 16/16. Aclarado en
  `plan.md` §4 que los huecos de más de 10 s y los puntos con la misma hora no suman distancia.)* `GaitSeriesBuilder` y `GaitSummary`. Tests: `GaitSeriesBuilderTest` (huecos de GPS,
  saltos, segundos sin lectura, sesión sin pasos).
- [x] T-04 **Tarjeta en el detalle.** *(Validada 2026-12-02: `./gradlew test` 450/450, `GaitCardFormatterTest` 7/7, y
  la tarjeta en el S22 con una salida real: con Nerviosa, andar 0:24 → correr 0:42 → andar 1:31, como lo hizo el
  usuario; con Normal, los 24 s iniciales se unen al correr por el tramo mínimo, RF-2.4. Los textos salen de
  `GaitCardFormatter`; la cabecera de pasos/min es «ppm» para que no se parta.)* `SessionDetailViewModel` y `GaitSegmentsCard`.
- [x] T-05 **Prueba del usuario (fase A).** *(Validada 2026-12-02 con 1.6.169: tests en verde según el usuario (el
  total no se pudo leer: la compilación borra `test-results`) y, en el S22, Normal ya muestra andar 2:02 · correr 2:06 ·
  **parado 0:15** · andar 0:41 · correr 0:32 · andar 0:56 · correr 0:37 · andar 0:55 · correr 0:34 · andar 0:33 ·
  parado 0:13, igual que el port en Python con < 60. Salida del 2026-12-02 11:48, 9:33, 1,27 km. El usuario recuerda: 2' andar,
  2' correr, 30" parado, 30" andar, 30" correr, 1' andar, 30" correr y final casi parado. Normal en el S22: andar 2:02 ·
  correr 2:21 · andar 0:41 · correr 0:32 · andar 0:56 · correr 0:37 · andar 0:55 · correr 0:34 · andar 0:36 · parado
  0:10; Suave: 2:02 / 3:34 / 3:48. Un port en Python del cálculo da lo mismo tramo a tramo. Fallo: la parada del
  minuto 4 (velocidad 0 de 4:05 a 4:21) no sale en Normal: los pasos/min (media de 10 s) siguen entre 102 y 36 diez
  segundos después de pararse y RF-1.5 exige < 20; solo quedan 8 s de «parado». Con < 60 saldría 4:08–4:23 en Normal
  y Nerviosa sin cambiar nada más. **Aprobado por el usuario:** RF-1.5 pasa a < 60 (`GaitClassifier.STOP_MAX_SPM`),
  +2 tests en `GaitSegmenterTest`; sin compilar, pendiente de `./gradlew test` (esperados 454) y de ver la sesión.)* Compilar, `./gradlew test`, instalar y salir: 3 min andando, 3 min
  corriendo, 30 s parado, 2 min andando y 1 min corriendo. Evidencia: número de tests y capturas de la tarjeta con
  Suave, Normal y Nerviosa (anotar en qué minuto real cambiaste). Abrir también una sesión antigua (aviso «solo
  velocidad»).

### Fase B — en directo (diseño en `plan.md` §5, 2026-12-02; D1 = avisa al confirmarse, D2 = pastilla en Ruta)
- [x] T-06 *(Validada 2026-12-02: `./gradlew test` **472/472** leído del XML, 0 fallos (454 + 18:
  `ActivityLapTrackerTest` 14, `LapBookTest` +3, `LapMigrationTest` +1). **Aclarado en `plan.md` §5.1:** «C ya dura su
  mínimo» se mide hasta el primer cambio sin confirmar, por el corte retroactivo; `GaitSegmenter` da también
  `pendingChangeSec`. Comprobado antes con un port en Python: 0 diferencias con `segment` en 1500 salidas aleatorias,
  y 859 sin esa regla. `LapData` vive en `FreeRideService.kt`, pero solo se tocó la data class y `toEntity`, no el
  servicio.)* **Lógica de la serie ACTIVITY (sin Android).** `ActivityLapTracker` (§5.2), `GaitSegmenter.currentStartSec`,
  `LapType.ACTIVITY` + `LapBook.addActivity` y `LapData.label`/`toEntity` (§5.3). Tests: `ActivityLapTrackerTest`
  (directo = `GaitSegmenter.segment` en series aleatorias, cuándo queda fija una vuelta, tramo corto que se une,
  `finish` y ≥ 5 s, métricas por tramo) y `LapBookTest` (la serie nueva no mueve AUTO ni MANUAL).
- [x] T-07 *(Validada 2026-12-02: `./gradlew test` **486/486** leído del XML, 0 fallos (472 + 14:
  `LapRowFormatterTest` +5, `LapTableModelTest` +3, `LapExportTest` +2 y `ActivityLapModeTest` 4, nuevo).
  Aclaraciones en `plan.md` §5.10. La prueba en el móvil es la T-08.)* **Integración y avisos.** `ActivityLapSettings`/`ActivityLapToggle` (§5.4), `FreeRideService` (§5.5,
  incluida la regla de bici RF-6.8), vibración y aviso (§5.6), lista, tabla y exportación (§5.7). Tests: `LapRowFormatterTest`, `LapTableModelTest` y
  `LapExportTest` con la serie nueva.
- [ ] T-08 **Prueba del usuario (fase B).** La misma salida con el ajuste en Normal. Evidencia: capturas de la lista
  de vueltas en vivo, Logcat de los cortes y comprobar que las vueltas AUTO y MANUAL no cambian. Además, una sesión
  corta de spinning con el ajuste encendido: no debe salir ninguna vuelta de actividad (RF-6.8).
