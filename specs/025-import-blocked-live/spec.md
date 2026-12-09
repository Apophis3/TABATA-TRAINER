# Spec 025 — Importar bloqueado con una sesión en marcha, se entre por donde se entre a Ajustes

Estado: **BORRADOR (2026-12-09, 16.º hilo)**, pendiente de aprobación del usuario. Plan en `plan.md` y tareas en
`tasks.md`. Rama `main`.

## Problema
- La spec 017 dice: «Importar con una ruta o un Tabata en marcha: el botón sale en gris». Su plan (§ importar) daba
  por hecho que «un Tabata en marcha no deja llegar a Ajustes». No es así:
  - La portada abre Ajustes siempre con `live = false`, aunque haya un Tabata o una Ruta Libre en marcha o en pausa
    en segundo plano (la flecha de volver de las dos pantallas deja la sesión corriendo).
  - Desde la 024 también se llega desde Configurar Tabata y desde el Tabata (esas dos sí pasan `live`).
- Ajustes solo sabe si hay sesión por el argumento `live` de la ruta, que pone quien la abre.
- Importar **no borra nada**: añade a la base las sesiones de la copia que no están, en una transacción. Pero hacerlo
  mientras se graba no está probado (la transacción frena las escrituras en directo de la sesión) y la spec 017 lo
  prohíbe. Además el texto dice «Detén la **ruta** para importar» también con un Tabata.
- `BackupManager.importFrom` no comprueba nada: depende solo de la pantalla.

## Propuestas del agente (por defecto si el usuario no dice otra cosa)
- **P1 Un solo sitio que sabe si hay sesión en marcha:** `ActiveSessionState` (único en la app). `WorkoutService`
  avisa cuando su Tabata está empezado o en pausa (fase distinta de sin empezar y terminado); `FreeRideService`,
  cuando su ruta está en marcha o en pausa. Al morir el servicio, deja de contar. Solo memoria: si muere el proceso,
  mueren también los servicios.
- **P2 Ajustes lo mira siempre:** hay sesión si lo dice `ActiveSessionState` **o** el argumento `live` (como hoy).
  Vale para importar, registro bruto («Se aplica en la próxima ruta») y la hoja Dispositivos. Se entra por donde se
  entre, y si la sesión acaba con Ajustes abierto, el botón se activa solo.
- **P3 Doble cerrojo:** `BackupManager.importFrom` también lo mira y no importa si hay sesión, por si algún camino se
  salta la pantalla. Resultado: «Detén la sesión para importar».
- **P4 Texto:** «Detén la **sesión** para importar» (vale para Tabata y Ruta Libre; es lo que ya decía la spec 017).
- **P5 Qué no cuenta como sesión:** Ruta Libre esperando el play, Tabata sin empezar, Tabata terminado con su resumen
  en pantalla. Ahí se puede importar, como hoy.

## Requisitos
- **RF-1** `ActiveSessionState` con tests (P1, P5).
- **RF-2** Los dos servicios lo avisan sin cambiar su ciclo de vida (P1).
- **RF-3** Ajustes (P2, P4) y `BackupManager` (P3) lo usan.

## Fuera de alcance
- `NavGraph.kt` y el argumento `live`: sin cambios (sigue sirviendo; se suma a P1).
- Cambiar cómo importa la copia (spec 017).
- La base de datos: sin cambios.
