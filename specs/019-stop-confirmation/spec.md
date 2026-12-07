# Spec 019 — Terminar con confirmación, papelera y «Seguir esta salida»

Estado: **APROBADA (2026-12-07).** El usuario decidió D1–D5 y aceptó las propuestas P1–P7 («Acepto las
propuestas»). Falta `plan.md` y `tasks.md`. Toca el ciclo de vida de `FreeRideService` / `WorkoutService`, Room y `NavGraph.kt`: necesita análisis de
impacto (Clave 3) y `plan.md` antes de programar.

## Problema
- Salida en bici del 2026-12-07: la ruta `2471e302` (243 s) se terminó sin querer y quedó partida de la buena
  (`af005438`, 4649 s). Hoy un toque en Parar cierra la sesión en el acto y no hay forma de seguirla.
- Borrar una sesión desde el historial o el detalle la elimina en el acto (`sessionDao.deleteSession`), sin
  vuelta atrás.

## Decisiones del usuario (2026-12-07, literales)
- **D1** Terminar se hace **manteniendo pulsado 2 segundos**. Nunca con un botón físico ni desde la notificación:
  la notificación solo ofrece **Pausa** y **Seguir**.
- **D2** Al soltar sale una hoja con tres opciones: **Guardar** (la principal), **Seguir grabando**, y **Descartar**
  (pequeña y separada de las otras).
- ~~**D3**~~ **Anulada por el usuario (2026-12-07, 9.º hilo).** Ya no se pregunta «¿Descartar?» nunca, dure lo que
  dure o mida lo que mida (antes: < 1 min o < 100 m). La hoja de fin es siempre la misma (D2) y Guardar es siempre la
  principal. Usuario: «yo descarto aquellas sesiones que yo quiera. Tú no me tienes nunca que proponer nada… Es un
  entrenamiento más que tengo registrado». Caso que lo motivó: rodillo / spinning / Tabata en interior, sin GPS
  (0 m), con pulso y tiempo: es un entrenamiento válido y se guarda como cualquier otro.
- **D4** Lo descartado va a una **papelera durante 30 días**; no se borra en el acto.
- **D5** Durante **6 horas** después de terminar, ofrece **«Seguir esta salida»**. Continúa en un **tramo nuevo**, y
  el tiempo entre medias **cuenta como pausa**.

- **D6 (2026-12-07, 8.º hilo) Tramo sin guardar.** Si durante un tramo de «Seguir esta salida» la app se cierra o
  el móvil se apaga (sin tocar Guardar), al volver a abrir la app **avisa**: «Tienes un tramo sin guardar (HH:MM–HH:MM)
  de la salida de las HH:MM. ¿Unirlo?».
  - **Unir:** el tramo se une a la salida original igual que con Guardar. Sus cifras se rehacen con lo grabado
    segundo a segundo (puntos GPS y lecturas de sensores); las que no se puedan rehacer exactas se dicen antes de
    programar. El hueco hasta la siguiente continuación cuenta como pausa. Las 6 h de «Seguir esta salida» cuentan
    desde el final del tramo recuperado.
  - **No:** el tramo va a la **papelera** como ruta aparte (30 días para recuperarlo), no se borra.
  - **Descartar a mano durante un tramo:** también a la papelera, como cualquier ruta descartada.
  - La salida original no se toca en ningún caso hasta que se une.
  Usuario: «lo tengo dentro de una mochila… cuando yo vuelva a encender el móvil y la aplicación, debería de decirme
  que queda pendiente un borrador. Entonces yo le diría que sí, se uniría a la primaria». Propuestas del «No» y del
  Descartar aceptadas («Sí, apúntalo»).

## Propuestas del agente (aceptadas por el usuario el 2026-12-07)
- **P1 Pulsación de 2 s:** el botón Parar muestra un anillo que se llena en 2 s. Si se suelta antes, no pasa nada y
  sale un aviso corto «Mantén pulsado para terminar». Vibración corta al completar los 2 s.
- **P2 Mientras la hoja está abierta, la grabación sigue** (no se pierde nada si se tarda en elegir). La hora de fin
  es la del toque en Guardar.
- ~~**P3**~~ y ~~**P4**~~ **Anuladas con D3** (9.º hilo): no hay variante «¿Descartar?» de la hoja.
- **P5 Papelera también para el historial:** borrar desde el historial o el detalle de la sesión también la manda a
  la papelera (mismo comportamiento en toda la app).
- **P6 Notificación:** botón **Pausa** mientras graba y **Seguir** mientras está en pausa. Nunca Parar. Hoy la
  notificación no tiene botones y no hay teclas físicas (volumen, auriculares) que paren nada; esto debe seguir así.
- **P7 «Seguir esta salida»:** aparece en el resumen al terminar y en Inicio (tarjeta de la última ruta) durante 6 h.
  Solo para Ruta libre (en Tabata no tiene sentido continuar una serie terminada).
  - Reabre la **misma sesión** (mismo id) con un tramo nuevo: distancia, tiempo en movimiento y vueltas siguen desde
    donde estaban.
  - El hueco entre el fin y la continuación cuenta como **pausa**: suma al tiempo total, no al tiempo en movimiento,
    y no suma distancia.
  - En el mapa, los tramos **no se unen con una línea** (podrías haber vuelto en coche).

## Requisitos (borrador)
- **RF-1** Botón Terminar de pulsación larga (D1, P1) en Ruta libre y en Tabata. Ningún otro camino para terminar.
- **RF-2** Hoja de fin con Guardar / Seguir grabando / Descartar (D2, P2). Una sola hoja, sin variante
  «¿Descartar?» (D3 anulada): una sesión sin metros (interior, sin GPS) se guarda igual que cualquier otra.
- **RF-3** Notificación con Pausa y Seguir (D1, P6) en los dos servicios.
- **RF-4** Papelera de 30 días (D4, P5): pantalla Papelera (desde Historial) con **Recuperar** y **Borrar ya**.
  Al abrir la app se borran de verdad las sesiones con más de 30 días en la papelera.
- **RF-5** «Seguir esta salida» durante 6 h (D5, P7), con aviso de tramo sin guardar al abrir la app (D6).

## Cambios en la base (Room, requieren copia previa)
- `workout_sessions.deletedAt: Long?` — null = visible; con fecha = en la papelera. Historial, estadísticas,
  exportación filtran por `deletedAt IS NULL` (2026-12-07: y `continuesSessionId IS NULL`). La copia automática
  (017) copia la base entera, papelera incluida; al importar una copia, cada sesión conserva su `deletedAt`.
- `gps_points.segment: Int` (0 por defecto) — tramo del punto, para no unir tramos en el mapa ni sumar distancia
  entre ellos.
- `workout_sessions.continuesSessionId: String?` (añadida 2026-12-07, 8.º hilo) — null = sesión normal; con un id =
  es el **tramo nuevo de «Seguir esta salida»** que aún no se ha unido a esa salida. Se escribe en el mismo alta de la
  sesión al empezar el tramo. Una sesión es **visible** solo si `deletedAt IS NULL AND continuesSessionId IS NULL`:
  así el tramo a medias no sale en Historial, Inicio, estadísticas ni en «la última ruta». Al Guardar, la unión
  borra la fila del tramo y el enlace desaparece con ella.
- Tramo sin guardar: ver **D6**. Mandar un tramo a la papelera **quita el enlace** (si no, no saldría ni en
  Historial ni en la Papelera).
- Versión: **una sola migración** con las tres columnas: 13 → 14 si esta spec se programa antes que la cadencia media
  sin ceros (011), o 14 → 15 si la 011 sale antes. Antes de instalar, el usuario copia la base del S22 (regla del usuario: «Si vas a escribir
  algo en la base de datos, haz antes una copia»).

## Análisis de impacto (Clave 3, para el plan)
- **`FreeRideService`:** `stopRide` (guardar puntos pendientes, cerrar vueltas, estadísticas finales) pasa a
  llamarse solo desde Guardar. «Seguir esta salida» necesita un arranque nuevo que cargue el estado de una sesión
  guardada (distancia, tiempos, número de vuelta, vueltas inteligentes de la 010, deporte de la 011). Riesgo: contar
  dos veces o perder la vuelta abierta. Es la parte más delicada.
- **`WorkoutService`:** solo RF-1, RF-2 y RF-3; su ciclo de vida no cambia.
- **Notificación:** acciones con `PendingIntent` hacia el servicio; si el servicio ya no existe, no deben arrancarlo.
- **`NavGraph.kt`:** una ruta nueva, Papelera. La hoja de fin es una hoja dentro de la pantalla, no una ruta: no
  toca la pila de pantallas.
- **Copia automática (017) e importación:** una copia restaurada trae `deletedAt`; las copias antiguas (versión 13)
  se importan con `deletedAt = null`.

## Riesgos
- Que la pulsación larga no se note con guantes o con la pantalla mojada: el anillo y la vibración lo avisan.
- Sesiones en la papelera que siguen ocupando sitio y entrando en la copia automática durante 30 días (aceptable).
- «Seguir esta salida» con el GPS lejos del punto final: no se suma ese salto (P7).

## Preguntas resueltas (2026-12-07)
1. La grabación **sigue** mientras la hoja está abierta (P2).
2. Borrar desde el historial **también va a la papelera** (P5).
3. «Seguir esta salida» **solo en Ruta libre** (P7).
