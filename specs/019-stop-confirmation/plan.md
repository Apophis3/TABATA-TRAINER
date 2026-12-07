# Plan 019 — Terminar con confirmación, papelera y «Seguir esta salida»

Rutas de código relativas a `app/src/main/java/com/tuapp/tabatatrainer/`. Tests en `app/src/test/java/...` con el
mismo paquete. **Sin dependencias nuevas de Gradle.** Sí cambia Room (§2): migración con test y **copia de la base
del S22 antes de instalar**.

## §0 Base de hoy (leída el 2026-12-07)
- **Botones de parar (6):** `ui/components/SharedComponents.kt:823` (Tabata), `ui/workout/WorkoutScreen.kt:1023`,
  y los cuatro `FloatingActionButton(onClick = onStop)` de `ui/freeride/FreeRideScreen.kt` (1934, 1942, 1973, 1981).
  Un toque llama a `stopRide` / `stopWorkout` en el acto.
- **Otras salidas:** ninguna. Los servicios no llaman a `stopRide`/`stopWorkout`/`stopSelf` por su cuenta; no hay
  teclas físicas; la notificación no tiene botones; `onStartCommand` ignora el `Intent`. Las pantallas solo se
  desenlazan del servicio al salir (`onDispose`), no lo paran.
- **Tras parar la ruta:** `onViewSession` → `SessionDetail` (sin `popUpTo`). Ese es el «resumen al terminar».
- **Guardado de la ruta (`FreeRideService.saveFinalStats`):** todo sale de la **memoria** del servicio (`rideHr`,
  `rideCadence`, `gpsManager`, pasos, desnivel, `strideSpeedBins`, `sportTime`, `lapBook`), no de la base. `startRide`
  lo pone todo a cero. `totalTimeSeconds` solo cuenta segundos sin pausa (el tic no corre en pausa).
- **Borrado:** `HistoryViewModel.deleteSession` (61) y `SessionDetailScreen.deleteSession` (179) →
  `SessionDeletion.deleteWithChildren` (vueltas, puntos, lecturas, registro en bruto, sesión).
- **Consultas que listan o resumen sesiones** (`SessionDao`): `getAllSessions` (Historial, Inicio),
  `getRecentSessions`, `getCompletedSessions`, `getCompletedSessionsCount`, `getAverageHeartRateAllTime`,
  `getMaxHeartRateEver`, `getSessionsCountForDay`, `getHighestRecordedHeartRate` (sugerencia de FC máx en Ajustes).
- **Puntos GPS de la ruta:** `phase = "FREE_RIDE"`, `round = número de vuelta` (ya usado: no sirve para el tramo).
- **Mapa y exportación:** `MapComponents.kt:146` (una `Polyline`), `ExportUtils.kt:118` (un solo `<trkseg>`),
  `GaitSeriesBuilder` (no suma huecos de más de `MAX_GAP_MS`: ya no une tramos separados por horas).

## §1 Núcleo puro (Kotlin sin Android) — T-01
- `util/finish/HoldToFinish.kt`: estado de la pulsación (`progress(pressedMs, nowMs)`, completa a los **2000 ms**).
- ~~`util/finish/FinishSheetMode.kt`~~ (`NORMAL` / `ASK_DISCARD`): hecho en T-01, pero **D3 quedó anulada**
  (9.º hilo). Se borra en T-03 con su test (`FinishSheetModeTest`, 5 tests). Nadie más lo usa.
- `util/finish/TrashPolicy.kt`: `isExpired(deletedAtMs, nowMs)` (30 días) y `canContinue(session, nowMs, rideRunning)`:
  Ruta libre, la **última** sesión, no en la papelera, sin ruta en marcha, `endTime` hace ≤ **6 h**.
- `util/finish/ContinuationMerge.kt`: junta las cifras de los dos tramos (§5): suma de distancia, tiempo, pasos y
  desnivel; medias de pulso ponderadas por tiempo; máximos y mínimos; velocidad media = distancia / tiempo; zancada y
  pasos/min recalculados; zancada por velocidad sumando tramos (`StrideSpeedBins.decode` + suma + `encode`); deporte
  = el de más tiempo.
- `util/finish/ContinuationMergeSql.kt`: las sentencias de la unión de §5 (mover hijos, `segment`, renumerar vueltas
  y desplazar su distancia, borrar la sesión temporal).
- Tests de los cinco.

## §2 Room: papelera y tramos — T-02
- **Migración (una sola, tres sentencias):**
  - `ALTER TABLE workout_sessions ADD COLUMN deletedAt INTEGER` (null = no está en la papelera).
  - `ALTER TABLE gps_points ADD COLUMN segment INTEGER NOT NULL DEFAULT 0` (en la entidad, igual que `type` /
    `typeNumber` de `LapEntity`, que ya pasaron la 9 → 10 en el móvil).
  - `ALTER TABLE workout_sessions ADD COLUMN continuesSessionId TEXT` (null = sesión normal; con id = tramo nuevo de
    «Seguir esta salida» aún sin unir, §5).
- **Versión:** la spec que se programe antes (esta o la cadencia sin ceros de la 011) hace **13 → 14**; la otra,
  14 → 15. No se atan entre sí. No hay `room-testing` ni Robolectric (y no se añaden): el SQL de la migración se
  prueba con Python sobre una copia **nueva** de la base del S22 (en el scratchpad, nunca sobre la copia guardada).
  Eso prueba el SQL, no que Room acepte el esquema: eso solo se ve al abrir la app en el S22 sin perder sesiones.
- **Visible = `deletedAt IS NULL AND continuesSessionId IS NULL`.** Las 8 consultas de §0 llevan los dos filtros.
  Con eso quedan cubiertos también Inicio (tarjeta de la última ruta) y el `isLatest` de `canContinue`, que leen
  `getAllSessions`.
- `SessionDao` nuevas: `getTrash()` (`deletedAt IS NOT NULL`), `moveToTrash(id, nowMs)` (pone `deletedAt` **y quita
  `continuesSessionId`** en el mismo `UPDATE`: un tramo en la papelera con enlace no saldría en ningún sitio),
  `restore(id)`, `getExpiredTrash(limitMs)`.
- Borrar (P5): los dos sitios de §0 pasan a `moveToTrash`. El borrado de verdad solo desde la Papelera y en la purga.
- **Purga** al abrir la app (ámbito de la app, en segundo plano): las que lleven > 30 días →
  `SessionDeletion.deleteWithChildren`.
- **Tramos sin guardar:** T-02 solo crea la columna y el filtro; no los toca. Hasta T-05 no puede haber ninguno (solo
  los crea «Seguir esta salida»). El aviso de D6 va en §5 bis.
- **Copia automática (017):** añadir el par nuevo a lo que `BackupCompat` sabe migrar; comprobar que
  `BackupMergeSql` importa una copia v13 (sin `deletedAt`, `segment` ni `continuesSessionId`) dejando los valores por
  defecto (null, 0, null). Test.

## §3 Botón de mantener y hoja de fin — T-03
- Un composable común `HoldToFinishButton` (anillo que se llena en 2 s, vibración corta al completar; si se suelta
  antes: aviso «Mantén pulsado para terminar»). Sustituye a los **6** botones de §0. Ningún otro camino termina.
- `FinishSheet` (hoja inferior, no una ruta de navegación): **Guardar** (principal), **Seguir grabando**,
  **Descartar** (pequeño y aparte). **Siempre igual**, dure o mida lo que mida (D3 anulada): nunca pregunta
  «¿Descartar?» ni cambia el orden. Estado abierto/cerrado en `rememberSaveable` (giro de pantalla). Atrás = Seguir
  grabando.
- Borrar `util/finish/FinishSheetMode.kt` y `FinishSheetModeTest.kt` (−5 tests).
- **Contratos de los servicios (añadido al programar T-03, 9.º hilo):**
  - `FreeRideService.stopRide(discard: Boolean = false, onSaved)`. `WorkoutService.stopWorkout(discard: Boolean =
    false, onSaved: (() -> Unit)? = null)` (gana el aviso de «ya guardada», en el hilo principal, como la ruta).
  - Los dos servicios reciben `SessionTrash` (inyectado). Con `discard`, tras guardar todo (vueltas incluidas) y
    **antes** de pedir la copia automática, `moveToTrash(id)`: la copia ya la lleva en la papelera.
  - `WorkoutService` toma el id de la sesión **al terminar** y se lo pasa al guardado (antes lo leía de
    `currentSessionId` dentro de la corrutina, y `resetToIdle` lo pone a null).
- **Pantallas:** Ruta libre: Guardar → Detalle (como hoy); Descartar → vuelve atrás (`onFinish`) cuando ya está
  guardada. Tabata: Guardar → el resumen de siempre; Descartar → sin resumen, `resetToIdle` y atrás tras guardar.
  Si el Tabata acaba solo con la hoja abierta, la hoja se cierra y sale el resumen. El botón sin uso
  `ControlButtonsBar` (`SharedComponents`) también pasa a mantener, para que no quede ningún camino de un toque.
- Si se mantienen los 2 s y luego el dedo se desliza fuera del botón, al soltar se abre la hoja igual (el tiempo ya
  contó). Si se desliza antes de los 2 s, no pasa nada (ni aviso: era un deslizamiento de ventana).
- La grabación sigue con la hoja abierta (P2). Guardar → `stopRide`/`stopWorkout` (hora de fin = ese toque).
  Descartar → se guarda igual y se mueve a la papelera (se puede recuperar entera).
- Logcat: «🛑 Hoja de fin», «🛑 Guardar», «🗑️ Descartada → papelera».

## §4 Notificación con Pausa y Seguir — T-04
- En los dos servicios: botón **Pausa** grabando, **Seguir** en pausa; nunca Parar.
- `BroadcastReceiver` registrado en `onCreate` y quitado en `onDestroy` (no `PendingIntent` al servicio): una
  notificación vieja no puede arrancar un servicio muerto. Si no hay grabación en marcha, no hace nada.
- Logcat: «🔔 Pausa desde la notificación» / «🔔 Seguir desde la notificación».

## §5 «Seguir esta salida» — T-05 (la más delicada; va la última)
- **Idea:** el tramo nuevo se graba como una **ruta normal aparte** (memoria a cero, como hoy), con un enlace a la
  salida original. Al tocar **Guardar** se une a la original en **una transacción de Room**:
  - sus puntos GPS, lecturas, puntos de interés y vueltas pasan al id original; los puntos con `segment` = siguiente;
  - las vueltas se renumeran a continuación (por tipo) y su distancia de inicio/fin se desplaza con la de la original;
  - las cifras de la sesión original se recalculan con `ContinuationMerge` (§1); `endTime` = este Guardar;
  - se borra la fila de la sesión temporal.
- **Enlace (§2):** el tramo nuevo se da de alta con `continuesSessionId = <idOriginal>` **en el mismo
  `insertSession`** de `startRide` (`FreeRideService.kt:748`), no en un `UPDATE` posterior: un cierre entre los dos
  dejaría una ruta vacía visible. Mientras dura, el tramo no sale en ningún listado (filtro de §2). La unión
  (`ContinuationMergeSql`, último paso) borra la fila del tramo y el enlace desaparece con ella; no hace falta
  sentencia nueva. Descartar el tramo → `moveToTrash` (D6). Cerrarse la app → tramo sin guardar (§5 bis).
- **Por qué así:** la salida original no se toca hasta el final. Si el tramo nuevo se descarta o la app se cierra a
  medias, la original queda como estaba. Y no hay que reconstruir la memoria del servicio desde la base.
- **El hueco cuenta como pausa (D5):** sale solo: el tiempo en movimiento es la suma de los dos tramos y el total de
  reloj va del primer inicio al último fin.
- **En pantalla:** durante el tramo nuevo, los totales (distancia, tiempo, vueltas, pasos, desnivel) se muestran
  sumados a los de la original. Los avisos por km y la vuelta automática parten de la distancia que ya llevabas.
- **Vueltas:** la vuelta que estaba abierta al terminar ya quedó cerrada al Guardar la primera vez. El tramo nuevo
  empieza en la vuelta siguiente.
- **Mapa y GPX:** una línea por tramo (`segment`), un `<trkseg>` por tramo. Sin línea entre tramos.
- **Dónde aparece:** botón en `SessionDetail` y en la tarjeta de la última ruta de Inicio, si `canContinue` (§1).
  Al tocarlo abre la Ruta libre con un cartel «Continúas la salida de las HH:MM (X km)» y la opción de quitarlo;
  empieza al tocar Iniciar, como siempre.
- **Registro en bruto (008):** el tramo nuevo escribe su propio archivo; al unir, se renombra a `<idOriginal>-t<n>`
  (comprobar que `rawLogger.start` no machaca un archivo existente).
- Logcat: «➕ Seguir salida <id> (tramo n)», «➕ Tramo unido: +X m, +Y s, Z vueltas».

## §5 bis Tramo sin guardar (D6) — dentro de T-05
- **Qué es:** fila con `continuesSessionId IS NOT NULL` que no se está grabando: la app se cerró o el móvil se apagó
  durante el tramo, sin Guardar.
- **Por qué al abrir no puede haber un tramo grabándose:** los dos servicios viven en el mismo proceso que la app
  (el manifiesto no tiene `android:process`) y `onStartCommand` devuelve `START_NOT_STICKY` y no reanuda nada. Si el
  proceso arranca, cualquier tramo anterior está muerto.
- **Protección contra la carrera:** `TabataApp.onCreate` toma la hora **antes** de mirar, y solo cuentan tramos con
  `startTime` anterior. Así no se ofrece unir un tramo que el usuario acaba de empezar.
- **Aviso** (Inicio, al abrir): «Tienes un tramo sin guardar (HH:MM–HH:MM) de la salida de las HH:MM. ¿Unirlo?»
  con **Unir** y **No**. Si la salida original ya no existe o está en la papelera, no se ofrece Unir: el tramo va a la
  papelera como ruta aparte.
  - **Unir:** se calculan las cifras del tramo **desde la base** (no hay memoria del servicio): distancia y tiempo en
    movimiento con los puntos GPS, pulso y cadencia con las lecturas. Fin del tramo = la última hora con dato. Luego la
    misma unión de §5 (`ContinuationMerge` + `ContinuationMergeSql`) en una transacción.
  - **No:** `moveToTrash` (quita el enlace; ruta aparte en la papelera).
- **Antes de programarlo:** comprobar con Python sobre una copia de la base qué cifras se pueden rehacer exactas (en
  especial pasos, desnivel, zancada por velocidad, tiempo por deporte y la vuelta abierta) y decírselo al usuario.
- Logcat: «🧩 Tramo sin guardar <id> (HH:MM–HH:MM)», «🧩 Unido» / «🧩 A la papelera».

## §6 Análisis de impacto (Clave 3)
- **`NavGraph.kt`:** dos cambios.
  1. Ruta nueva **Papelera** (`trash`), abierta desde Historial; atrás vuelve al Historial.
  2. `freeride` pasa a `freeride?continue={sessionId}` (argumento opcional, como `settings?live={live}`). Sin
     argumento se comporta igual que hoy. Desde `SessionDetail`, «Seguir esta salida» navega con
     `popUpTo(Home)` para no apilar Detalle → Ruta → Detalle.
  - La hoja de fin no es una ruta: no toca la pila.
- **`FreeRideService`:** `startRide` gana un parámetro opcional con los totales de la salida original (para mostrar
  sumado y sembrar km y vuelta automática). `stopRide` no cambia por dentro; tras `saveFinalStats`, si hay enlace,
  se hace la unión de §5. `onStartCommand` sigue igual (el receptor de §4 va aparte).
- **`WorkoutService`:** solo §3 y §4. Su ciclo de vida no cambia (§3: `stopWorkout` gana `discard` y `onSaved`; el
  guardado recibe el id tomado al terminar).
- **`SensorManager`:** sin cambios.
- **Copia automática:** se pide tras la unión, no antes (que la copia lleve la salida ya junta).

## §7 Riesgos y cómo se comprueban
- **Unión a medias:** todo en una transacción. Las sentencias SQL se generan en Kotlin puro (testeable) y se prueban
  con Python sobre una copia de la base, como en la 017 T-01.
- **Cifras de la salida unida:** comprobar con la salida del 07/12 (las sesiones `2471e302` y `af005438` unidas a
  mano en una copia): distancia y tiempo = la suma; vueltas seguidas sin repetir número.
- **Consultas sin el filtro:** revisión una a una de las 8 de §0 y prueba en el S22: una ruta en la papelera no sale
  en Historial, Inicio, estadísticas ni en la sugerencia de FC máx.
