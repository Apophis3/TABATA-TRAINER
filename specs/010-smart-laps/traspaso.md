# Traspaso Spec 010 — al empezar la T-02 (2026-12-02)

## Dónde estamos
- Spec 010 (vueltas por actividad: andar ↔ correr y paradas) **aprobada por el usuario** el 2026-12-02.
  Léanse `spec.md`, `plan.md` y `tasks.md` de esta carpeta, más `AGENTS.md` y `docs/constitution.md`.
- Se trabaja en `main`. Último commit: `941fb44` (T-01).
- **T-01 hecha y validada**: `util/laps/GaitSegmenter.kt` (`GaitKind`, `GaitSensitivity`, `GaitSample`,
  `GaitSegment`, `GaitClassifier`, `GaitSegmenter` con `onSample`/`finish`/`segment`/`mergeShort`).
  Prueba: `./gradlew test` → **421/421**, `GaitSegmenterTest` 22/22.
- Durante la T-01 se aclararon en la spec el RF-1.6, el RF-1.7 (pasos segundo a segundo) y el RF-2.4 (las paradas usan la
  parada mínima, no el tramo mínimo; los tramos seguidos de la misma actividad se juntan).

## Siguiente: T-02 — Guardar los pasos/min (Room 11 → 12)
Ver `plan.md` §2 y §3 y `spec.md` R5.
1. `data/local/Entities.kt`:
   - `SensorReadingEntity` (tabla `sensor_readings`): añadir `val stepCadence: Int? = null`.
   - `LapEntity` (tabla `lap_records`): añadir `val label: String? = null` (`"RUN" | "WALK" | "STOPPED"`, solo
     para la fase B).
   - Con valor por defecto, `WorkoutService.kt:1148` no necesita cambios.
2. `data/local/DatabaseMigrations.kt`:
   - Añadir `MIGRATION_11_12_STATEMENTS` (dos `ALTER TABLE … ADD COLUMN`, `INTEGER` y `TEXT`, nullable) y
     `MIGRATION_11_12`, con el mismo patrón que la 10→11.
   - Añadirla a `ALL_MIGRATIONS` (que `AppDatabase.kt:40` ya registra).
   - Actualizar la cabecera de versiones.
3. `data/local/AppDatabase.kt`: `version = 12` y el comentario. `exportSchema = false`, así que no hay carpeta de
   esquemas que actualizar.
4. `service/FreeRideService.kt`, en `saveSensorReading()` (~línea 1162):
   - Añadir `stepCadence = s.stepCadenceSpm.takeIf { it > 0 }`.
   - Salir sin guardar solo si no hay HR1, ni HR2, ni cadencia, ni pasos/min.
   - Nada más: el ciclo de vida y el tic de 1 s no se tocan (Clave 3).
5. Test `app/src/test/.../data/local/ActivityLapMigrationTest.kt`, con el patrón de `SessionStrideMigrationTest` y
   `LapMigrationTest`.
6. En `tasks.md`, dejar la T-02 como «hecha, sin compilar» y pedir al usuario `./gradlew test`.

## Reglas que el usuario ya ha dejado claras
- El agente **nunca** ejecuta Gradle ni `adb install`: los bloquea un hook. Se pide al usuario.
- El usuario no sabe sacar el número de tests. Cuando diga que ha pasado los tests, léelo tú mismo de
  `app/build/test-results/testDebugUnitTest/TEST-*.xml`, sumando `tests`, `failures` y `errors` de cada `<testsuite>`.
- Una tarea cada vez: al acabar la T-02 no se empieza la T-03 sin permiso.
- No meter en ningún commit `gradle/gradle-daemon-jvm.properties` ni `ver test.txt` (son del usuario).
- Commit solo cuando el usuario lo apruebe, en `main` y con un mensaje en español como los anteriores.
