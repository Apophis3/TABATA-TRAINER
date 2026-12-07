# Plan 017 — Copia de seguridad automática de las rutas

Rutas de código relativas a `app/src/main/java/com/tuapp/tabatatrainer/`. Tests en `app/src/test/java/...` con el
mismo paquete. **Sin dependencias nuevas de Gradle** (ni WorkManager: basta un ámbito de corrutinas de la app) y **sin
cambios en Room** (entidades y versión 13 igual; D6).

## §0 Base de hoy (leída el 2026-12-07)
- `data/local/AppDatabase.kt`: `tabata_trainer_db`, versión 13, migraciones 4→13 (falta la 7→8), WAL de Room.
- Tablas: `workout_sessions` (clave `id` texto), `sensor_readings`, `gps_points`, `poi_points`, `lap_records` (clave
  autonumérica y `sessionId`), `device_profiles` (clave `deviceId`). **Sin claves foráneas.**
- Guardado final: `FreeRideService.saveFinalStats` (+ `saveLaps`) y `WorkoutService.saveFinalStats`, en el
  `serviceScope` de cada servicio. Los últimos puntos GPS y lecturas se insertan en corrutinas aparte justo antes.

## §1 Núcleo puro (Kotlin sin Android) — T-01
- `data/backup/BackupName.kt`: `format(timeMs, schemaVersion)` → `tabata_20261207_1642_v13.db` (hora local);
  `parse(name)` → `BackupName(timeMs, schemaVersion)` o null (acepta el « (1)» que añade Android).
- `data/backup/BackupRetention.kt`: `toDelete(copies: List<BackupName + id>, nowMs)` → las que sobran según D4: se
  quedan las **10 más nuevas** y la **más nueva de cada uno de los 7 días anteriores** a hoy; el resto, a borrar.
- `data/backup/BackupCompat.kt`: `check(copyVersion: Int?, appVersion: Int, migratable: Set<Pair<Int,Int>>)` →
  `SAME` / `MIGRATE` / `TOO_NEW` / `TOO_OLD` / `NOT_OURS` (sin versión o sin `workout_sessions`).
- `data/backup/BackupMergeSql.kt`: a partir de las columnas de cada tabla, las sentencias para juntar una copia
  adjunta como `backup` (§4): tabla temporal `import_ids` con los `id` de sesión que no están; `INSERT` de esas
  sesiones; hijos (`sensor_readings`, `gps_points`, `poi_points`, `lap_records`) **sin la columna `id`** (Room da
  números nuevos) y solo de esas sesiones; `INSERT OR IGNORE` de `device_profiles`.
- Tests: `BackupNameTest`, `BackupRetentionTest`, `BackupCompatTest`, `BackupMergeSqlTest`.

## §2 Copia automática — T-02
- `data/backup/BackupManager.kt` (`@Singleton`, Hilt): ámbito propio `CoroutineScope(SupervisorJob() +
  Dispatchers.IO)` (vive con el proceso, no con el servicio) y un `Mutex` (una copia cada vez).
  - `requestBackup(reason)`: espera **5 s** (que acaben los últimos `insert` de GPS, lecturas y vueltas) y hace la
    copia; varias peticiones seguidas se juntan en una.
  - `backupNow()`: lo mismo sin espera (botón de Ajustes, T-03); devuelve el resultado.
  - Hacer la copia: en la caché, `VACUUM INTO` (Android 11+, SQLite ≥ 3.27) sobre la conexión de escritura de Room;
    en Android 10, `PRAGMA wal_checkpoint(FULL)` y copia del archivo. Luego `MediaStore.Files` con
    `RELATIVE_PATH = Documents/TabataTrainer/Copias/` (`IS_PENDING` mientras se escribe). Android 9 o menos: no hace
    nada (spec, casos límite).
  - Limpieza: consulta las copias propias de esa carpeta en MediaStore y borra lo que diga `BackupRetention`.
  - Estado en SharedPreferences `backup` (`lastOkMs`, `lastSessions`, `lastFile`, `lastError`) y `StateFlow<BackupStatus>`.
  - Logcat (RF-5): «💾 Copia hecha: tabata_….db (N sesiones, X KB)» / «💾 Copia fallida: <motivo>».
- Disparo: al final de `FreeRideService.saveFinalStats` (tras `saveLaps`) y de `WorkoutService.saveFinalStats`,
  `backupManager.requestBackup("Ruta Libre" / "Tabata")`.
- **Análisis de impacto (Clave 3):**
  | Punto | Riesgo | Cómo se evita |
  |---|---|---|
  | Servicios | parar antes de copiar / copiar con la sesión a medias | la copia no corre en `serviceScope` sino en el ámbito del `BackupManager`; empieza tras guardar y 5 s después |
  | Ciclo de vida | ninguno: solo una llamada más al final del guardado | no cambian `onStartCommand`, `stopSelf`, ni el enlace |
  | Base en uso | copia incoherente con WAL | `VACUUM INTO` es una lectura en una transacción (coherente); no se cierra la base |
  | Hilo principal | bloquear la interfaz | todo en `Dispatchers.IO` |
  | Proceso muerto a mitad | archivo a medias en Documentos | `IS_PENDING = 1` hasta terminar; si falla, se borra la entrada |
- Sin tests nuevos con Android (la lógica está en §1). Prueba del usuario: un Tabata corto en casa → archivo en
  `Documentos/TabataTrainer/Copias` visible desde el PC y la línea del Logcat.
- **Hecho (2026-12-07):** `BackupManager` + `BackupStatus` / `BackupResult` (`data/backup/`). Peticiones por un
  `Channel` CONFLATED: espera 5 s y junta las que lleguen. Tipo MIME `application/octet-stream` (MediaStore no cambia
  la extensión `.db`). Tag del Logcat `BackupManager`. En los servicios, solo `@Inject backupManager` y
  `requestBackup("Ruta Libre" / "Tabata")` al final de `saveFinalStats` (tras `saveLaps` en Ruta Libre).

## §3 Ajustes «Copias de seguridad» y aviso en Home — T-03
- `SettingsScreen`: apartado plegable nuevo **«Copias de seguridad»** tras «Dispositivos» (RF-3.1 de la 012 pasa a
  cinco apartados). Contenido: «Última copia: hoy 16:42 (27 sesiones)» (o «Aún no hay copias»), «Carpeta:
  Documentos/TabataTrainer/Copias», botón **«Hacer copia ahora»** (con «Copiando…» y el resultado) y **«Importar
  copia…»** (en gris hasta la T-04).
- `SettingsViewModel` lee `BackupManager.status`; el texto de la fecha sale de una función pura (`BackupStatusText`,
  test).
- Home: si `lastError` es más nuevo que `lastOkMs`, una línea discreta «La última copia falló» que lleva a Ajustes
  (D2). Sin diálogos.
- Tests: `BackupStatusTextTest`.

## §4 Importar copia — T-04
- **Cambio al empezar la T-04 (2026-12-07):** la unión con `ATTACH DATABASE` de §1 no se usa. En Android,
  `SQLiteDatabase.execSQL` trata aparte las sentencias `ATTACH`: **apaga el WAL** de esa base para el resto de la vida
  de la app (`disableWriteAheadLogging`, y ya no deja volver a encenderlo) y falla si hay una transacción abierta. Con
  la base de Room eso cambia cómo trabaja toda la app. Tampoco vale abrir otra conexión a la base de Room (cambiaría el
  modo de diario del archivo con Room abierto). **En su lugar, copia fila a fila** dentro de una transacción de Room:
  - `data/backup/BackupImport.kt` (puro, sustituye a `BackupMergeSql`, que se borra con su test): `plan(...)` con los
    `id` de sesión y de sensor de la copia y del móvil y las columnas de cada tabla en los dos → `BackupImportPlan`
    (sesiones nuevas en el orden de la copia, cuántas ya estaban, sensores nuevos, columnas a copiar por tabla: las
    comunes; las hijas sin `id`). `select(tabla, columnas, clave, n)` → `SELECT … WHERE clave IN (?, …)`. Mismas
    reglas que §1: nombres validados, sin `workout_sessions` o sin `id` / `sessionId` / `deviceId` no se importa.
  - Lectura de la copia con `SQLiteDatabase` propio (archivo de la caché); escritura con
    `database.runInTransaction { openHelper.writableDatabase.insert(...) }` (todo o nada), de 500 en 500 `id`. Room
    avisa solo al Historial al cerrar la transacción (sus disparadores ven los `insert`).
- `ActivityResultContracts.OpenDocument` (`*/*`) desde Ajustes → la `Uri` va al `BackupManager.importFrom(uri)`.
- Pasos: copiar a la caché → abrir con `SQLiteDatabase` (si no abre o no es SQLite: `NOT_OURS`) → `PRAGMA
  user_version` y tabla `workout_sessions` → `BackupCompat.check` con la versión de la base del móvil y
  `DatabaseMigrations.ALL_MIGRATIONS`:
  - `MIGRATE`: abrir la copia de la caché con `Room.databaseBuilder(…, ruta absoluta)` y las mismas migraciones,
    abrir la base (migra) y cerrarla.
  - `TOO_NEW` / `TOO_OLD` / `NOT_OURS`: mensaje de la spec y fuera.
- Resultado: «Importadas N sesiones (M ya estaban)» (y «, K sensores» si hay) y en el Logcat «💾 Importada copia
  <archivo>: N nuevas, M ya estaban, K sensores». Si entra alguna sesión, se pide una copia nueva (`requestBackup`),
  para que la última copia ya las lleve.
- Con una ruta en marcha o en pausa (`rideRunning`) el botón sale en gris con «Detén la ruta para importar» (spec,
  casos límite). Un Tabata en marcha no deja llegar a Ajustes.
- Prueba del usuario: importar una copia de la T-02 → «Importadas 0 sesiones (33 ya estaban)»; importar
  `backup_db_20261206_unida_27rutas` (pasada al móvil) → «Importadas 1 sesión (26 ya estaban)» (la `ae471e2f`, de 0 s).
- Tests: `BackupImportTest` (sustituye a `BackupMergeSqlTest`), textos nuevos en `BackupStatusTextTest`.

## §5 Riesgos aceptados
- Si Android mata el proceso en los 5 s de espera, esa sesión se copia con la siguiente (o con «Hacer copia ahora»).
- Tras reinstalar con otra firma, las copias viejas no se limpian solas (spec, casos límite).
- Copias de antes de la v4 o de la v7 no se pueden importar (no hay migración 7→8).
