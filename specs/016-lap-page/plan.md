# Plan 016 — Ventana «Vueltas»

## Impacto (Claves 2 y 3)
- Sin dependencias, sin Room, sin `NavGraph.kt`, sin cambios en el ciclo de vida de `FreeRideService`.
- `FreeRideService.addLap()`: una línea más en el `_stats.update` que ya pone `currentLapTimeSeconds = 0`:
  `currentLapDistanceMeters = 0f` (RF-2). El resto del servicio no cambia (`currentLapMaxSpeedKmh` sigue
  calculándose para la vuelta guardada).

## Código
- `util/laps/CurrentLapModel.kt`: `CurrentLapView` se queda con cadencia y desnivel (fuera ritmo, pasos y las
  velocidades media y máxima). Nuevo `CurrentLapModel.cells(...)` (Kotlin puro) con las casillas de D1 en orden,
  cada una con su tipo (normal, total, HR1, HR2) para que la pantalla ponga el color.
- `ui/freeride/FreeRideScreen.kt`: `currentLapStats` pinta lo que sale de `cells` (vertical y horizontal).
- Tests: `CurrentLapModelTest` (se quitan los de ritmo/pasos/velocidades de la vuelta; nuevos de `cells`).
