# Spec 024 — Ajustes desde Tabata

Estado: **BORRADOR (2026-12-09, 16.º hilo)**, pendiente de aprobación del usuario. Plan en `plan.md` y tareas en
`tasks.md`. Rama `main`.

## Problema
- Desde Tabata no se puede ir a Ajustes (lo pidió el usuario el 09/12, 15.º hilo). Hoy Ajustes solo se abre desde la
  portada (botón «Ajustes», franja de pasos, aviso de copia) y desde Ruta Libre (engranaje → «Perfil y zonas»).
- Ni la pantalla de configurar el Tabata (`ConfigScreen`) ni la del Tabata (`WorkoutScreen`) tienen acceso: hay que
  volver a la portada, perdiendo la configuración elegida, o salir del Tabata en marcha.

## Propuestas del agente (por defecto si el usuario no dice otra cosa)
- **P1 Configurar Tabata: engranaje en la barra de arriba**, a la derecha del de Historial, mismo color naranja. Abre
  la pantalla Ajustes; atrás vuelve a la configuración con lo elegido.
- **P2 Tabata: engranaje en la fila de botones de abajo, a la derecha del botón grande**, del tamaño de «Terminar»
  (que está a la izquierda). Así no se quita sitio a la barra de sensores de arriba (ya lleva la flecha de volver a la
  izquierda y la de reconectar a la derecha).
  - Se ve **antes de empezar y en pausa**. **En marcha no se ve** (deja su hueco vacío): durante un intervalo de 20 s
    no hace falta y se evita abrirlo sin querer con la mano sudada. Para cambiar algo a mitad, se pausa.
  - Los botones quedan siempre en el mismo sitio (izquierda «Terminar», centro el grande, derecha el engranaje o su
    hueco): no saltan bajo el dedo al pausar o reanudar. El botón grande queda centrado.
  - Solo en la página principal (la del GPS no lleva botones de terminar).
- **P3 Abrir Ajustes no cambia el Tabata** (como Ruta Libre, spec 012 RF-4.3): sigue sin empezar o en pausa, con el
  tiempo donde estaba. Atrás vuelve al Tabata.
- **P4 Ajustes sabe que hay sesión en marcha** (`live`, spec 012 D4) cuando el Tabata está empezado o en pausa (y en
  la configuración, si hay un Tabata en segundo plano): no deja importar una copia, la hoja Dispositivos va en modo
  sesión y el registro bruto dice «Se aplica en la próxima ruta».
- **P5 Los cambios en Ajustes se aplican como hoy en Ruta Libre**: lo que el Tabata lee al vuelo (perfil, zonas) se
  usa desde ese momento; lo demás, en la próxima sesión. Sin cambios en los servicios.

## Requisitos
- **RF-1** Engranaje en `ConfigScreen` (P1) con `live` = Tabata activo en segundo plano (P4).
- **RF-2** Engranaje en `WorkoutScreen` (P2) con `live` = Tabata empezado o en pausa (P4), sin parar ni pausar (P3).
- **RF-3** `NavGraph.kt`: dos lambdas nuevas que navegan a la ruta de Ajustes que ya existe. Sin rutas ni argumentos
  nuevos (análisis de impacto en `plan.md` §2, Clave 3).

## Fuera de alcance
- Cambiar la pantalla Ajustes o añadir ajustes propios del Tabata.
- `WorkoutService`, `FreeRideService`, `SensorManager` y la base: sin cambios.
- **Detectado de paso (sin tocar, para otra spec si el usuario quiere):** el botón «Ajustes» de la portada abre
  siempre con `live = false`, aunque haya un Tabata o una Ruta Libre en segundo plano. Con ello se podría importar una
  copia de seguridad con una sesión grabando (`BackupManager.importFrom` no lo comprueba).
