# Traspaso Spec 010 — al empezar la T-06 (2026-12-02)

## Dónde estamos
- Spec 010 (vueltas por actividad: andar ↔ correr y paradas). Se trabaja en `main`. Léanse `spec.md`, `plan.md` y
  `tasks.md` de esta carpeta, más `AGENTS.md` y `docs/constitution.md`.
- **Fase A terminada y validada** (T-01 a T-05):
  - T-01 `util/laps/GaitSegmenter.kt` (detector, cortes retroactivos, `mergeShort`).
  - T-02 Room 12: `sensor_readings.stepCadence` y `lap_records.label`; `FreeRideService.saveSensorReading` guarda los
    pasos/min.
  - T-03 `GaitSeriesBuilder` y `GaitSummary`.
  - T-04 tarjeta «Tramos andando / corriendo» en `SessionDetailScreen` (`GaitCardFormatter`).
  - T-05 prueba real del usuario (salida del 2026-12-02 11:48). Tras ella, **RF-1.5 pasó de < 20 a < 60 pasos/min**
    (`GaitClassifier.STOP_MAX_SPM = 60`): la media de 10 s del podómetro tarda ~10 s en bajar al pararse.
- Fuera de la spec 010, en el mismo día: spec 007 R7.3 (la fila HR2 del detalle solo sale si hubo segunda persona).
- Tests: **454** esperados tras la T-05 (el último total leído del XML fue 450).
- **Diseño de la fase B hecho y aprobado** en `plan.md` §5. Decisiones del usuario (§5.8): **D1 = el aviso sale al
  confirmarse el cambio**; **D2 = el ajuste va en una pastilla en la pantalla de Ruta**, junto a «Registro bruto».

## Siguiente: T-06 — Lógica de la serie ACTIVITY (sin Android)
Ver `plan.md` §5.1–§5.3 y `tasks.md`.
1. `GaitSegmenter`: añadir solo un `currentStartSec` de solo lectura (inicio del tramo en curso). Nada más.
2. `util/laps/ActivityLapTracker.kt` (nuevo):
   - `ActivitySecond`, `ActivityTick(fixed, changedTo)`, `ActivityLap` y `ActivityLapTracker(sensitivity)` con
     `onSecond` y `finish`.
   - **Regla clave (§5.1):** la vuelta del tramo anterior L queda fija cuando el tramo en curso C es de otra actividad
     y ya dura `minDurationFor(C.kind)`. Es `mergeShort` hecho sobre la marcha: tramo corto inicial pegado al primero,
     corto que se une a L y tramos de la misma actividad que se funden.
   - `changedTo` = el cambio confirmado por el `GaitSegmenter` ese segundo (D1 = a).
   - Métricas por vuelta sobre los `ActivitySecond` guardados desde el inicio de L. Al fijar L se borran.
   - `finish` sigue las reglas de `GaitSegmenter.segment` y descarta una vuelta final de menos de 5 s (RF-6.6).
3. `LapBook`: `LapType.ACTIVITY`, `activityCount`, `addActivity(lap)`, sin tocar AUTO ni MANUAL.
4. `LapData.label: GaitKind? = null` y `toEntity` → `label = label?.name`. Room no cambia.
5. Tests:
   - `ActivityLapTrackerTest`. El más importante: en series aleatorias (como el test aleatorio de `GaitSegmenterTest`),
     las vueltas de `onSecond`+`finish` deben ser **iguales** a `GaitSegmenter.segment`. Además: cuándo queda fija,
     tramo corto unido, `finish` y la regla de ≥ 5 s, y métricas.
   - `LapBookTest` con la serie nueva.
   - Ojo: `LapType` gana un valor. Revisar los `when` y los `if (type == AUTO) … else …` que tratan todo lo que no es
     AUTO como MANUAL (`LapRowFormatter`, `LapExportRows.typeOf`, …). En la T-06 solo lo que no compile o rompa
     tests; el resto es de la T-07.
6. En `tasks.md`, dejar la T-06 como «hecha, sin compilar» y pedir al usuario `./gradlew test`.
- **No tocar `FreeRideService` en la T-06** (es la T-07, con el análisis de impacto de §5.5).

## Reglas que el usuario ya ha dejado claras
- **Este hilo ES el hilo nuevo:** no abrir otra sesión ni subagentes para la tarea, trabajar aquí.
- El agente **nunca** ejecuta Gradle ni `adb install`: los bloquea un hook. Se pide al usuario.
- El usuario no sabe sacar el número de tests. Hay que leerlo de
  `app/build/test-results/testDebugUnitTest/TEST-*.xml`, sumando `tests`, `failures` y `errors` de cada `<testsuite>`.
  **Al compilar e instalar desde Android Studio se borra esa carpeta:** leerla justo después de `./gradlew test`, o
  pedir al usuario que avise antes de compilar.
- El S22 Ultra suele estar conectado por USB. Se puede usar `adb` en modo lectura: `adb exec-out screencap -p`,
  `uiautomator dump` para leer textos, `run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db*` para copiar
  la base de datos, y taps para navegar. Ruta de adb: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`; en Git Bash,
  `export MSYS_NO_PATHCONV=1`.
- `specs/010-smart-laps/herramientas/gait_port.py`: port 1:1 en Python del cálculo de la fase A. Sirve para comparar
  una sesión real copiada del móvil con lo que pinta la app (`python -I gait_port.py <ruta a tabata_trainer_db>`).
- Una tarea cada vez: al acabar la T-06 no se empieza la T-07 sin permiso.
- No meter en ningún commit `gradle/gradle-daemon-jvm.properties` ni `ver test.txt`, que son del usuario.
  `version.properties` lo sube la compilación y se puede commitear con la versión probada.
- Commit solo cuando el usuario lo pida, en `main` y con un mensaje en español como los anteriores.
