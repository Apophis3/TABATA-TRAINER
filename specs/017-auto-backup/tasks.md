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
  **Prueba 2026-12-07 (BUILD 218, instalada 11:44 sin desinstalar):** Tabata de 61 s → Logcat 11:45:59 «💾 Copia
  hecha: tabata_20261207_1145_v13.db (33 sesiones, 2184 KB; Tabata)»; archivo en
  `/sdcard/Documents/TabataTrainer/Copias/` (2,2 MB). Copia leída en el PC: v13, `integrity_check` ok, 33 sesiones
  (la última, el Tabata), sin cierres. Desde el Explorador de Windows la carpeta es **Documents** (no «Documentos»)
  y puede no salir hasta desconectar y volver a conectar el USB (caché de MTP). **Ojo:** el S22 estaba con el USB en
  «solo carga» (`sys.usb.config = sec_charging,adb`): así Windows no ve los archivos del móvil; hay que elegir
  «Transferir archivos» en la notificación USB del móvil.
  Nota para la T-04: `device_profiles` está vacía en el móvil (0 filas): los sensores emparejados no se guardan
  ahí, así que importar «sensores» no traerá nada hasta revisarlo.
- [ ] T-03 **Ajustes y aviso** (plan §3): apartado «Copias de seguridad» con «Hacer copia ahora»; aviso en Home si la
  última falló. Test: `BackupStatusTextTest`. Usuario: tests, instalar, pulsar «Hacer copia ahora» (captura).
  **Código hecho 2026-12-07** (sin compilar): `BackupStatusText` (nuevo), apartado «Copias de seguridad» en
  `SettingsScreen` (+ `SettingsViewModel.backupNow`), `BackupWarning` en `HomeScreen` (+ `HomeViewModel.backupFailed`).
  «Importar copia…» sale en gris con «Importar copia: próximamente». Tests: `BackupStatusTextTest` (4) → **709/709 en
  verde** (XML 2026-12-07 11:50).
  **Prueba 2026-12-07 (BUILD 220, instalada 11:53 sin desinstalar):** «Hacer copia ahora» dos veces → Logcat
  11:53:45 y 11:53:52 «💾 Copia hecha: tabata_20261207_1153_v13.db (33 sesiones, 2184 KB; botón de Ajustes)»; en
  la carpeta, `tabata_20261207_1153_v13.db` y `tabata_20261207_1153_v13 (1).db` (nombre repetido, caso límite
  aceptado). Sin cierres.
- [ ] T-04 **Importar copia** (plan §4): selector de archivos, comprobación de versión, migración en la caché y
  unión sin duplicar. Usuario: tests, instalar, importar una copia de la T-02 (0 nuevas) y una antigua.
  **Cambio de diseño al empezarla (plan §4):** la unión por `ATTACH` de la T-01 apagaría el WAL de la base de Room
  (Android trata aparte `ATTACH` en `execSQL`). Se sustituye por copia fila a fila en una transacción de Room:
  `BackupImport` (nuevo, puro) en lugar de `BackupMergeSql` (borrado con su test, −8). Lógica probada con Python
  sobre bases reales (sin duplicados, hijos completos, `integrity_check` ok).
  **Código hecho 2026-12-07** (sin compilar): `BackupManager.importFrom` (caché → comprobación de versión →
  migración con Room si hace falta → copia fila a fila; pide una copia nueva si entra algo), `ImportResult`, textos,
  botón «Importar copia…» en Ajustes (selector del sistema; en gris con ruta en marcha). Tests: `BackupImportTest`
  (9), `BackupStatusTextTest` +1 → total esperado **711** (709 − 8 + 9 + 1).
