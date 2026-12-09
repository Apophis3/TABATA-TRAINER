# Tasks 025 — Importar bloqueado con una sesión en marcha

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez, con permiso del
usuario para empezar cada una. Spec en **borrador** (2026-12-09, 16.º hilo): falta la aprobación del usuario.

- [ ] T-01 **Sesión en marcha para toda la app** (plan §1–§3): `ActiveSessionState` + tests, aviso desde
  `WorkoutService` y `FreeRideService` (sin cambiar su ciclo de vida), Ajustes y `BackupManager` lo usan, texto
  «Detén la sesión para importar». Usuario: `./gradlew test` (se esperan 820) y la prueba de plan §4.
