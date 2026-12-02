# Traspaso Spec 010 — al empezar la T-07 (2026-12-02)

## Dónde estamos
- Spec 010 (vueltas por actividad: andar ↔ correr y paradas). Se trabaja en `main`. Léanse `spec.md`, `plan.md` y
  `tasks.md` de esta carpeta, más `AGENTS.md` y `docs/constitution.md`.
- **Fase A terminada y validada** (T-01 a T-05): `GaitSegmenter`, Room 12 (`stepCadence`, `label`),
  `GaitSeriesBuilder`/`GaitSummary` y la tarjeta «Tramos andando / corriendo» del detalle. RF-1.5 con < 60 pasos/min.
- **T-06 validada** (`./gradlew test` 472/472, leído del XML):
  - `util/laps/ActivityLapTracker.kt`: `ActivitySecond`, `ActivityTick(fixed, changedTo)`, `ActivityLap` y
    `ActivityLapTracker(sensitivity)` con `onSecond(s)` y `finish(endSec, endWallMs, endDistanceM)`.
    `finish` deja el tracker vacío (reutilizable) y descarta la última vuelta de < 5 s.
  - `GaitSegmenter.currentStartSec` y **`pendingChangeSec`** (aclarado en `plan.md` §5.1: «C ya dura su mínimo» se
    mide hasta el primer cambio sin confirmar, por el corte retroactivo; sin esto, 859 diferencias en 1500 salidas).
  - `LapType.ACTIVITY`, `LapBook.activityCount` y `LapBook.addActivity(lap): LapRecord`.
  - `LapData.label: GaitKind?` y `toEntity` → `label = label?.name`. **`LapData` vive en `FreeRideService.kt`**
    (fuera de la clase del servicio).
- **Añadido hoy a la spec:** RF-6.8 — si el cadenciómetro de bici emite, las vueltas por actividad se apagan para esa
  ruta (fila «Bici» en `plan.md` §5.5). Motivo: una sesión de spinning (sin GPS ni pasos) daba una vuelta «Parado»
  de toda la sesión. La idea de vueltas de bici por cadencia y pulso en interior queda en «Fuera de alcance» para una
  spec propia, con la evidencia de esa sesión.

## Siguiente: T-07 — Integración y avisos
Ver `plan.md` §5.4–§5.7 y `tasks.md`. **Antes de tocar `FreeRideService`, el análisis de impacto de la Clave 3**
(la tabla de §5.5 es el punto de partida; repasarla contra el código actual).
1. `ActivityLapSettings` (`@Singleton`, preferencias `activity_laps`, como `RawLogSettings`): `OFF | SOFT | NORMAL |
   TWITCHY`, por defecto `OFF`. `ActivityLapToggle(compact)` junto a `RawLogToggle` en `FreeRideScreen` (vertical y
   horizontal), solo con la ruta sin iniciar.
2. `FreeRideService` (§5.5): tracker creado en `startRide` tras `lapBook.reset`; `onSecond` en el tic de 1 s;
   `lapBook.addActivity` → `LapData(type = ACTIVITY, label = lap.kind, …)` → `_laps` y `lapsCount`; `finish` en
   `closePartialLaps` (fin de la pausa si se para en pausa); `null` en `resetToIdle`; regla de bici RF-6.8.
   Cosas a decidir mirando el código:
   - `spm` del `ActivitySecond`: `stepCadenceSpm.takeIf { it > 0 }`, igual que lo que se guarda en Room, para que
     el directo coincida con la fase A (RF-6.5).
   - La primera vuelta empieza en el `tSec` del primer segundo que llega (si el primer tic es 1, empieza en 1, no
     en 0). Valorar mandar un segundo `tSec = 0` al iniciar.
   - Pulso fresco (< `HR_STALE_MS`) y contadores con `currentCounters()`.
3. Aviso (§5.6): `activityEvents` (`MutableSharedFlow<GaitKind>`) con `ActivityTick.changedTo`; vibración propia
   (Corriendo 3 × 70 ms, Andando 400 ms, Parado 300-150-300 ms); `FreeRideScreen` pinta «🏃 Corriendo» /
   «🚶 Andando» / «⏸ Parado» ~1,5 s.
4. Listas y exportación (§5.7). Sitios que hoy tratan todo lo que no es AUTO como MANUAL:
   `LapRowFormatter.styleOf`/`tagOf` (estilo y etiqueta «🏃2», contraste con `contrastRatio`),
   `LapExportRows` (`typeLabel` «Actividad · Corriendo»; `typeOf("ACTIVITY")` ya devuelve ACTIVITY),
   `LapTableModel`, `LapHistoryList`. No cambian `CurrentLapModel` ni `SessionLapSummaryModel` (filtran MANUAL).
5. Tests: `LapRowFormatterTest`, `LapTableModelTest` y `LapExportTest` con la serie nueva.
6. En `tasks.md`, dejar la T-07 como «hecha, sin compilar» y pedir al usuario `./gradlew test`.

## Reglas que el usuario ya ha dejado claras
- **Este hilo ES el hilo nuevo:** no abrir otra sesión ni subagentes para la tarea, trabajar aquí.
- El agente **nunca** ejecuta Gradle ni `adb install` (tampoco `kotlinc` suelto): los bloquea un hook. Se pide al
  usuario. Para comprobar lógica antes, se puede portar a Python (`python -I`).
- **Número de tests:** leerlo de `app/build/test-results/testDebugUnitTest/TEST-*.xml` (sumar `tests`, `failures`,
  `errors` de cada `<testsuite>`). **Compilar e instalar desde Android Studio borra esa carpeta.** Pedirlo así:
  «ejecuta solo `./gradlew test` y escríbeme; no compiles ni instales hasta que te diga el total». Último total: 472.
- El S22 Ultra suele estar conectado por USB. `adb` solo en modo lectura: `adb exec-out screencap -p`,
  `uiautomator dump`, `run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db*` para copiar la base de datos
  (copiar también `-wal` y `-shm`). Ruta: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`; en Git Bash,
  `export MSYS_NO_PATHCONV=1`.
- `herramientas/gait_port.py`: port en Python de la fase A para comparar una sesión real con lo que pinta la app.
- Una tarea cada vez: al acabar la T-07 no se empieza la T-08 sin permiso.
- No meter en ningún commit `gradle/gradle-daemon-jvm.properties` ni `ver test.txt`, que son del usuario.
  `version.properties` lo sube la compilación y se puede commitear con la versión probada.
- Commit solo cuando el usuario lo pida, en `main` y con un mensaje en español como los anteriores.
