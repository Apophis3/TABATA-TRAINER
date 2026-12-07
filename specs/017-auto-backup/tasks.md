# Tasks 017 — Copia de seguridad automática de las rutas

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4), con permiso del usuario para empezar cada una; termina con los tests del usuario en verde (el agente lee el
total del XML). Spec aprobada por el usuario el 2026-12-07. Último total antes de empezar: **680**.

- [ ] T-01 **Núcleo puro** (plan §1): `BackupName`, `BackupRetention`, `BackupCompat`, `BackupMergeSql`. Tests de los
  cuatro. Usuario: solo los tests.
  **Código hecho 2026-12-07** (sin compilar), en `data/backup/`. El SQL de la unión se probó con Python sobre copias
  de bases reales (`backup_db_20261204_1105` y `backup_db_20261206_unida_27rutas` contra la del S22 del 07/12): sin
  duplicados, hijos completos, `integrity_check` ok (la de 27 rutas trae 1 sesión que no está en el móvil:
  `ae471e2f`, 06/12 17:36, de 0 s). Tests: `BackupNameTest` (5), `BackupRetentionTest` (5), `BackupCompatTest` (7),
  `BackupMergeSqlTest` (8) → **705/705 en verde** (XML 2026-12-07 11:37).
- [ ] T-02 **Copia automática** (plan §2): `BackupManager` (VACUUM INTO, MediaStore en
  Documentos/TabataTrainer/Copias, limpieza, estado), llamada al final del guardado en `FreeRideService` y
  `WorkoutService`. Usuario: tests, instalar sin desinstalar, un Tabata corto en casa; ver el archivo desde el PC.
  El agente lee «💾 Copia hecha: …» en el Logcat.
  **Código hecho 2026-12-07** (sin compilar): `BackupManager`, `BackupStatus`; llamada en `FreeRideService` y
  `WorkoutService`. Sin tests nuevos (la lógica pura es de la T-01): **705/705 en verde** (XML 2026-12-07 11:41, ya con este código).
- [ ] T-03 **Ajustes y aviso** (plan §3): apartado «Copias de seguridad» con «Hacer copia ahora»; aviso en Home si la
  última falló. Test: `BackupStatusTextTest`. Usuario: tests, instalar, pulsar «Hacer copia ahora» (captura).
- [ ] T-04 **Importar copia** (plan §4): selector de archivos, comprobación de versión, migración en la caché y
  unión sin duplicar. Usuario: tests, instalar, importar una copia de la T-02 (0 nuevas) y una antigua.
