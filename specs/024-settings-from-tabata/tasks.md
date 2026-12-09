# Tasks 024 — Ajustes desde Tabata

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez, con permiso del
usuario para empezar cada una. Spec **aprobada** el 2026-12-09 (16.º hilo): «Sí, aprobada».

- [ ] T-01 **Engranaje en Tabata** (plan §1 y §2): `ConfigScreen` (barra de arriba, valores con `rememberSaveable`),
  `WorkoutScreen` / `WorkoutControls` (tres huecos, engranaje antes de empezar y en pausa) y `NavGraph.kt` (dos
  lambdas). Usuario: `./gradlew test` (mismo recuento que antes, 814) y prueba en el S22:
  1. Configurar Tabata: cambiar tiempos → engranaje → Ajustes → atrás: siguen los tiempos elegidos.
  2. Tabata antes de empezar: engranaje → Ajustes → atrás → Play funciona.
  3. Tabata en marcha: no hay engranaje; pausa → engranaje → Ajustes (Copias: importar bloqueado) → atrás: sigue en
     pausa, con el tiempo donde estaba; reanudar.
  4. Vertical y horizontal; si se puede, la Tab S9.
  Evidencia: capturas de las pantallas y `logcat -d` sin errores de la app.
  **Código hecho 2026-12-09, 16.º hilo** (sin compilar): `ConfigScreen` (engranaje tras Historial, valores con
  `rememberSaveable`, «Custom» guardada solo la primera vez), `WorkoutScreen` (`openSettings` con `live`;
  `WorkoutControls` en tres huecos: Terminar · grande · engranaje en `IDLE` y pausa) y `NavGraph.kt` (dos
  `onOpenSettings` iguales al de FreeRide). Sin tests nuevos. **Tests del usuario 814/814 en verde** (XML 2026-12-09 17:50, APOHP).
  **Instalada la 1.6.299** (18:00:16): Logcat 18:00–18:07 sin errores ni cierres; no se abrió ningún Tabata.
  **Falta la prueba del usuario** (pasos 1–4).
