# Plan 024 — Ajustes desde Tabata

Estado: **APROBADO (2026-12-09)**, va con `spec.md`. Rutas relativas a `app/src/main/java/com/tuapp/tabatatrainer/`.

## §0 Base de hoy
- `navigation/NavGraph.kt`: `Screen.Settings("settings?live={live}")`, `createRoute(live)`. La abren Home
  (`live = false`) y FreeRide (`live = stats.isRunning`), las dos con `launchSingleTop`. Atrás = `popBackStack()`.
- `ui/config/ConfigScreen.kt`: `TopAppBar` con flecha atrás y, en `actions`, Historial. `canStartWorkout` = no hay
  Tabata activo en el servicio (fase `IDLE` o `FINISHED`).
- `ui/workout/WorkoutScreen.kt`: flecha de volver pintada encima (arriba a la izquierda, `onFinish` = volver a Home
  sin parar el Tabata). Barra de sensores arriba (`BACK_ARROW_CLEARANCE` a la izquierda, flecha de reconectar a la
  derecha). `WorkoutControls`: Play (`IDLE`), Terminar + Reanudar (pausa), Terminar + Pausar (en marcha), fila
  centrada. Se usa en vertical y en horizontal. El servicio se arranca con `startForegroundService` y se enlaza en un
  `DisposableEffect` (se desenlaza al salir de la pantalla).

## §1 Cambios (T-01)
- `ConfigScreen(… , onOpenSettings: (live: Boolean) -> Unit)`: `IconButton` con `Icons.Default.Settings`,
  descripción «Ajustes», tinte `VibrantOrange`, detrás del de Historial. Llama `onOpenSettings(!canStartWorkout)`.
  Los valores elegidos (`warmupTime`, `workTime`, `restTime`, `rounds`, `selectedPreset` y el GPS si va igual) pasan
  de `remember` a `rememberSaveable` (§2). De paso deja de perderse lo elegido al ir al Historial y volver. La carga de la configuración «Custom»
  guardada (`LaunchedEffect`) solo se hace la primera vez (`customConfigLoaded`, también guardable): si no, al volver
  pisaría lo elegido.
- `WorkoutScreen(… , onOpenSettings: (live: Boolean) -> Unit)`; `WorkoutMainPage` → layouts → `WorkoutControls`
  reciben `onOpenSettings: (() -> Unit)?`.
  - `WorkoutControls`: fila de tres huecos de ancho fijo: izquierda (`HoldToFinishButton` en pausa / en marcha,
    hueco vacío en `IDLE`), centro (botón grande), derecha (engranaje `secondarySize`, mismo estilo que Terminar, en
    `IDLE` y en pausa; hueco vacío en marcha). El grande queda centrado en los tres estados.
  - `live` = fase distinta de `IDLE` y `FINISHED` (la misma regla que la hoja Dispositivos de esa pantalla).
- `NavGraph.kt`: en `TabataConfig` y en `Workout`,
  `onOpenSettings = { live -> navController.navigate(Screen.Settings.createRoute(live)) { launchSingleTop = true } }`.
  Mismo código que el de FreeRide.

## §2 Análisis de impacto en el grafo (Clave 3)
- **Rutas y argumentos:** ninguno nuevo. `Screen.Settings` ya acepta `live` con valor por defecto.
- **Back stack:**
  - Home → TabataConfig → Settings → atrás → TabataConfig: su `ConfigViewModel` sigue vivo (entrada en la pila); los
    valores elegidos se guardan con `remember` en la composición → **se perderían** al volver. Hay que pasarlos a
    `rememberSaveable` (el estado guardado de la entrada de la pila sí se conserva). Se comprueba en la prueba.
  - Home → TabataConfig → Workout → Settings → atrás → Workout. `onFinish` sigue haciendo
    `popBackStack(Home, inclusive = false)`: con Settings encima no se puede llamar (Settings tapa Workout).
  - `onResumeWorkout` (TabataConfig) hace `popBackStack(route)` o navega con `popUpTo(Home)`: no cambia; Settings no
    queda nunca debajo de Workout.
  - `launchSingleTop`: dos toques seguidos al engranaje no apilan dos Ajustes.
  - Settings no navega a ningún sitio (solo hojas): no hay bucles.
- **`WorkoutService`:** al ir a Ajustes, `WorkoutScreen` sale de la composición → `unbindService`. El servicio está
  arrancado (`startForegroundService`, en primer plano) y no se para al desenlazar (no hay `onUnbind` ni `stopSelf`
  en ese camino): el Tabata sigue, igual que hoy con la flecha de volver. Al volver se enlaza otra vez; solo se
  reconfigura si está en `IDLE`/`FINISHED` (como hoy). Como el engranaje solo sale antes de empezar o en pausa, en
  Ajustes el Tabata nunca está corriendo ni puede acabar solo. Los estados de la pantalla que deben
  sobrevivir (`showFinishSheet`, `discarding`, `showDevices`) ya son `rememberSaveable`.
- **Sensores (spec 023):** `ConfigViewModel` sigue en la pila mientras se está en Ajustes → el hub sigue en marcha y
  la escucha cuenta por él (P4 de la 023). Sin cambios.
- **Fugas de memoria:** no se guardan referencias nuevas al servicio ni a la pantalla; las lambdas son las del
  `NavGraph`, como las de FreeRide.
- **`FreeRideService`, `SensorManager`, Room:** sin cambios. Sin dependencias nuevas.

## §3 Tests
- Sin lógica nueva que probar en JVM (solo UI y navegación). El recuento de tests no cambia. Prueba en el S22.

## §4 Riesgos
- Botones de abajo: pasan de «Terminar + grande» a tres huecos; el grande queda centrado y Terminar se aleja un poco
  a la izquierda. Se mira en vertical, en horizontal y en la Tab S9.
