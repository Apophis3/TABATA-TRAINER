# Plan 025 — Importar bloqueado con una sesión en marcha

Estado: **BORRADOR (2026-12-09)**, va con `spec.md`. Rutas relativas a `app/src/main/java/com/tuapp/tabatatrainer/`.

## §0 Base de hoy
- `ui/settings/SettingsScreen.kt`: `rideRunning` (argumento `live` de la ruta) → `RideSettingsPanel`, `BackupSection`
  (`canImport = !rideRunning && …`, texto `BackupStatusText.IMPORT_BLOCKED`) y `DevicesSheet(liveSession = …)`.
- `data/backup/BackupManager.kt` (`@Singleton`): `importFrom(uri)` con `mutex`, sin mirar sesiones.
  `ImportResult` = `Done` / `Refused(check)` / `Failed(reason)`.
- `service/WorkoutService.kt`: `_workoutState` (`WorkoutPhase`), `serviceScope`, `onDestroy` cancela el scope.
- `service/FreeRideService.kt`: `_stats` (`isRunning` incluye la pausa), `serviceScope`, igual.
- Los dos servicios ya reciben singletons por Hilt (`BackupManager`, `RawSessionLogger`…).

## §1 Núcleo (T-01)
- `service/ActiveSessionState.kt`, `@Singleton class ActiveSessionState @Inject constructor()`:
  - `setTabata(active: Boolean)`, `setRide(active: Boolean)`; `val active: StateFlow<Boolean>` = Tabata o ruta;
    `fun isActive(): Boolean`.
  - Reglas puras en el `companion`: `tabataActive(phase: WorkoutPhase)` (≠ `IDLE` y ≠ `FINISHED`) y
    `rideActive(isRunning: Boolean)`.
- Tests `ActiveSessionStateTest`: sin nada = false; Tabata en marcha / en pausa = true; `IDLE` / `FINISHED` = false;
  ruta en marcha = true; los dos y se apaga uno = sigue true; se apagan los dos = false. Se esperan **+6** (820).

## §2 Servicios (T-01) — análisis de impacto (Clave 2 y 3)
- `WorkoutService`: `@Inject lateinit var activeSession: ActiveSessionState`. En `onCreate`, un `launch` en
  `serviceScope` que recoge `_workoutState` → `activeSession.setTabata(tabataActive(phase))`. En `onDestroy`, antes de
  cancelar el scope, `activeSession.setTabata(false)`.
- `FreeRideService`: lo mismo con `_stats` → `setRide(isRunning)`.
- **No cambia** cuándo arrancan, paran, se enlazan o se desenlazan; ni sus estados, notificaciones o guardado. Solo
  leen su propio estado y escriben en el singleton. Sin referencias al servicio guardadas fuera (no hay fuga).
- `SensorManager`, `NavGraph.kt`, Room: sin cambios. Sin dependencias nuevas.

## §3 Ajustes y copia (T-01)
- `SettingsViewModel` recibe `ActiveSessionState` y expone `sessionActive: StateFlow<Boolean>`.
- `SettingsContent`: `val live = rideRunning || sessionActive` y se usa `live` donde hoy se usa `rideRunning`
  (`RideSettingsPanel`, `BackupSection`, `DevicesSheet`).
- `BackupStatusText.IMPORT_BLOCKED` = «Detén la sesión para importar».
- `BackupManager` recibe `ActiveSessionState`; al empezar `importFrom`, si `isActive()` →
  `ImportResult.Failed(BackupStatusText.IMPORT_BLOCKED)` sin abrir el archivo (lo pinta el mismo camino que un fallo).
  Sin ciclo de dependencias: `ActiveSessionState` no depende de nada.

## §4 Prueba (usuario)
- Tabata en marcha → volver a la portada → Ajustes → Copias: «Detén la sesión para importar», botón en gris.
- Lo mismo con una Ruta Libre en pausa.
- Terminar la sesión con Ajustes abierto (desde la notificación, si se puede) → el botón se activa.
- Sin sesión: importar funciona como antes.

## §5 Riesgos
- Un servicio que muera sin `onDestroy` (proceso matado): muere todo el proceso y el singleton vuelve a false.
