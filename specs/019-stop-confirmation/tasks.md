# Tasks 019 — Terminar con confirmación, papelera y «Seguir esta salida»

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4), con permiso del usuario para empezar cada una; termina con los tests del usuario en verde (el agente lee el
total del XML). Spec aprobada por el usuario el 2026-12-07. Último total conocido (bitácora): **705**; el agente lo
relee del XML antes de empezar.

**Orden:** la papelera (T-02) va antes que la hoja (T-03) porque Descartar la necesita. «Seguir esta salida» (T-05)
va la última por ser la más delicada.

- [x] T-01 **Núcleo puro** (plan §1): `HoldToFinish`, `FinishSheetMode`, `TrashPolicy`, `ContinuationMerge`,
  `ContinuationMergeSql`, con sus tests. Usuario: solo los tests.
  **Código hecho 2026-12-07** (sin compilar), en `util/finish/`. Tests: `HoldToFinishTest` (3),
  `FinishSheetModeTest` (5), `TrashPolicyTest` (5), `ContinuationMergeTest` (6), `ContinuationMergeSqlTest` (6) →
  **+25**. SQL de la unión probado con `herramientas/merge_sql_test.py` sobre una copia de la base del S22 (une
  `2471e302` + `af005438`): 3580 puntos GPS (tramos 0 y 1), 2720 lecturas, 50 vueltas 1–50 sin repetir, series
  AUTO 1–16 / ACTIVITY 1–32 / MANUAL 1–2, distancias +326,6 m, `integrity_check` ok. **Tests del usuario: 736/736 en verde** (XML 2026-12-07 17:19 UTC, Apo-pc). **Completada.**
- [x] T-02 **Papelera en la base** (plan §2): migración (`deletedAt`, `segment`, `continuesSessionId`), filtro
  doble en las 8 consultas, mover a
  la papelera desde Historial y Detalle, purga a los 30 días, pantalla Papelera (Recuperar / Borrar ya), copia
  automática compatible. Antes: SQL de la migración probado con Python sobre una copia de la base.
  Usuario: **copiar la base del S22 antes de instalar**, tests, instalar sin desinstalar, borrar una ruta de prueba y
  recuperarla.
  **SQL de la migración probado 2026-12-07** con `herramientas/migration_sql_test.py` sobre una copia de la base del
  S22 (versión 13; 35 sesiones, 14 813 puntos GPS, 16 463 lecturas, 190 vueltas): 13 → 14 sin cambiar ningún dato
  (recuento y huella por tabla), columnas con su tipo y valor por defecto, `integrity_check` ok, las 8 consultas con el
  filtro doble dan lo mismo que antes, papelera / recuperar y tramo oculto como en el plan. Al escribir el código,
  repetir pasándole `DatabaseMigrations.kt` (lee `MIGRATION_13_14_STATEMENTS`).
  **Código hecho 2026-12-07** (sin compilar): migración 13 → 14 (`DatabaseMigrations`, `AppDatabase` v14, campos en
  `WorkoutSessionEntity` y `GpsPointEntity`); `SessionDao` con `VISIBLE_SESSION` en las 8 consultas y `getTrash`,
  `moveToTrash`, `restore`, `getExpiredTrash`; `data/local/SessionTrash.kt` (único sitio para papelera, recuperar,
  borrar de verdad y purga); Historial y Detalle → papelera (diálogo «¿Mover a la papelera?»); purga en
  `TabataApp.onCreate` (fondo); `ui/history/TrashScreen.kt` (Recuperar / Borrar ya con confirmación, «Se borra en N
  días»); ruta `trash` en `NavGraph` desde el icono del Historial. Copia automática: sin cambios (la importación ya
  migra con `ALL_MIGRATIONS`). Prueba Python repetida con las sentencias del código: todo OK.
  Tests: `TrashMigrationTest` (6) → **742/742 en verde** (XML 17:58 UTC). Instalada BUILD 224: base en v14 sin
  perder datos (35 sesiones). Usuario: a la papelera y recuperar OK (Logcat 17:59:44 «🗑️ A la papelera 997f37b8»,
  18:00:13 «♻️ Recuperada»). **Completada 2026-12-07.**
  Usuario: **copiar la base del S22 antes de instalar**, tests, instalar sin desinstalar, borrar una ruta de prueba y
  recuperarla.
- [x] T-03 **Botón de mantener y hoja de fin** (plan §3) en Ruta libre y Tabata (los 6 botones).
  Sin «¿Descartar?» (D3 anulada, 9.º hilo): la hoja es siempre la misma. Se borran `FinishSheetMode` y su test
  (−5 tests).
  **Código hecho 2026-12-07, 9.º hilo** (sin compilar): `ui/components/FinishControls.kt` nuevo
  (`HoldToFinishButton`, `FinishSheet`); los 6 botones de parar (2 en `WorkoutScreen`, 4 en `FreeRideScreen`) y el
  `ControlButtonsBar` sin uso pasan a mantener; `stopRide` / `stopWorkout` con `discard` (guardar + papelera) y
  `onSaved`; `FinishSheetMode` borrado. Tests: **737/737 en verde** (XML 2026-12-07 21:06, 78 archivos). Falta la
  prueba en el S22. **Prueba en el móvil hecha** (el usuario, 2026-12-08, 13.º hilo).
  Usuario: en casa, un toque (no termina), mantener 2 s (sale la hoja), Seguir grabando, Guardar; una ruta corta sin
  GPS (pocos segundos, 0 m) → la hoja normal, Guardar, y sale en el Historial; girar el móvil con la hoja abierta.
- [x] T-04 **Notificación con Pausa y Seguir** (plan §4) en los dos servicios.
  **Código hecho 2026-12-08, 13.º hilo** (sin compilar): `service/NotificationPause.kt` (receptor interno de la app,
  registrado en `onCreate` y quitado en `onDestroy`; botón Pausa / Seguir según el estado, nunca Parar) en
  `FreeRideService` y `WorkoutService`; texto en pausa «Pulsa Seguir para continuar». Ciclo de vida y
  `onStartCommand` sin cambios. Test nuevo `NotificationPauseActionTest` (3). Tests **781/781** (13:29).
  Instalada la 1.6.244; usuario «todo ok» (captura 13:35 con «Pausa» al desplegar la notificación, sin Parar). Logcat:
  Ruta 13:36:10 y 13:37:10 «🔔 Seguir» → «▶️ Ruta reanudada», 13:36:53 «🔔 Pausa» → «⏸️ Ruta pausada»; Tabata
  13:36:50 «🔔 Pausa». En el Logcat no hay «🔔 Seguir» del Tabata (se pudo seguir desde la app). **Completada.**
  Usuario: con la pantalla apagada, pausar y seguir desde la notificación; ver que no hay botón de parar.
- [ ] T-05 **«Seguir esta salida»** (plan §5 y §6): unión en transacción, totales sumados en pantalla, mapa y GPX por
  tramos, botón en Detalle e Inicio durante 6 h, cambio en `NavGraph`. Antes: unión probada con Python sobre una
  copia de la base (las dos rutas del 07/12). Usuario: ruta corta, Guardar, «Seguir esta salida», otra vuelta corta,
  Guardar; ver una sola salida con la suma y el mapa en dos trozos.
  **Incluye D6 (plan §5 bis):** aviso al abrir «Tienes un tramo sin guardar… ¿Unirlo?» (Unir = unión con cifras
  rehechas desde la base; No = papelera). Antes: Python sobre una copia para ver qué cifras salen exactas.
  Usuario: «Seguir esta salida», cerrar la app a la fuerza a mitad, abrirla, Unir; ver la salida con el tramo.
