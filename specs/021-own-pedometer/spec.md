# Spec 021 — Podómetro propio todo el día (pasos, actividad, calorías y distancia)

Estado: **BORRADOR (2026-12-07, 11.º hilo)**, pendiente de que lo apruebe el usuario. Plan en `plan.md` y tareas en
`tasks.md`. Rama `main`.

## Problema
- La spec 020 lee los pasos del móvil en Health Connect («Salud conectada»), pero **Samsung Health no le manda
  nada**. Comprobado en el S22 el 07/12: Samsung Health tiene el permiso de escribir pasos y aun así «Salud
  conectada» dice «No hay datos». El usuario no encuentra en Samsung Health la opción para compartirlos. En la app
  sale «Caminando 0» y solo cuentan los 5.211 pasos de la bici.
- Lo que quiere el usuario (captura de Samsung Health del 07/12, 22:09) es esa misma pantalla, pero con la bici
  incluida: pasos (5.750), tiempo de actividad (45 min), calorías de la actividad (249 kcal), total de calorías
  quemadas (1.599 kcal), distancia durante la actividad (5,04 km) y los pasos de cada hora del día en barras.

## Decisión del usuario (2026-12-07, 11.º hilo)
- **D1 Opción A: contamos nosotros los pasos todo el día** con el sensor de pasos del móvil, sin depender de
  Samsung. Para eso hace falta un **aviso fijo** en la barra de notificaciones («Contando pasos»): Android no deja
  leer el sensor con la app cerrada de otra forma.
- **D2 Al tocar «Pasos hoy»** se abre una pantalla con: pasos por hora (barras de 0 a 24 h), tiempo de actividad,
  calorías de la actividad, total de calorías quemadas y distancia.
- **D3 (decidido antes, spec 020)** «Pasos hoy» en Inicio muestra en dos niveles, uno sobre otro, **caminando** y
  **bici**, y **sin la meta**.

## Propuestas del agente (por defecto si el usuario no dice otra cosa)
- **P1 Caminando = nuestro podómetro.** Sustituye a Health Connect en el total (Samsung no comparte). El código de
  Health Connect se queda sin uso; si algún día Samsung comparte, se decide en otra spec.
- **P2 Solo cuenta desde que se activa.** Los pasos de antes se quedan en Samsung Health. No coincidirá exacto con
  Samsung: cada podómetro cuenta a su manera.
- **P3 Interruptor en Ajustes → Pasos del día: «Contar pasos todo el día»**, encendido al instalar la versión nueva
  (la primera vez pide el permiso de actividad física si falta). Al reiniciar el móvil vuelve a arrancar solo.
- **P4 Un minuto de pasos por fila.** Se guardan los pasos de cada minuto (solo los minutos con pasos): con eso salen
  las barras por hora y el tiempo de actividad. Tabla nueva en la base → **migración** (con copia antes).
- **P5 Sin contar dos veces la bici.** En los minutos en que hay pedaleo grabado (cadencia > 0), los pasos del móvil
  de ese minuto no se suman a «Caminando» (el móvil en el bolsillo puede contar pedaladas como pasos).
- **P6 Tiempo de actividad** = minutos caminando con **60 pasos o más** + minutos con pedaleo.
- **P7 Distancia** = pasos caminando × zancada + km de las salidas en bici de hoy. Zancada: la media medida por la
  app en las rutas a pie; si no hay, la estimada por la altura del perfil (altura × 0,415).
- **P8 Calorías de la actividad** (aproximadas):
  - caminar: 0,5 kcal por kg de peso y km andado;
  - bici: por el pulso (fórmula de Keytel, que usa pulso, peso, edad y sexo); sin pulso, por tiempo (MET 6).
- **P9 Total de calorías quemadas** = lo que gasta el cuerpo en reposo (fórmula de Mifflin-St Jeor: peso, altura,
  edad y sexo) en la parte del día que ya ha pasado + calorías de la actividad.
- **P10 Sexo en el perfil** (Ajustes → Perfil: Hombre / Mujer). Las fórmulas de P8 y P9 lo necesitan. Sin él, sin
  peso o sin altura, la pantalla dice qué dato falta en vez de dar una cifra.
- **P11 El widget** pasa a mostrar caminando (podómetro) + bici y se actualiza solo mientras se cuentan pasos (como
  mucho cada 5 min).
- **P12 Gasto de batería:** el sensor de pasos es un chip aparte que gasta casi nada; los pasos se piden en lotes de
  1 minuto. El servicio no usa GPS ni Bluetooth.

## Requisitos
- **RF-1** Cálculos puros con tests: pasos por minuto desde el contador (también tras reiniciar el móvil), resumen
  del día (P5–P9) y barras por hora.
- **RF-2** Tabla de pasos por minuto y migración de la base (P4), con la copia previa.
- **RF-3** Servicio «Contando pasos» con aviso fijo, arranque al encender el móvil, interruptor en Ajustes (P3, P12).
- **RF-4** «Pasos hoy» y el widget usan el podómetro propio (P1, P11).
- **RF-5** Sexo en el perfil (P10).
- **RF-6** Pantalla «Pasos de hoy» al tocar la franja de Inicio (D2).

## Fuera de alcance
- Días anteriores (historial de pasos): solo hoy. Se guarda todo para poder hacerlo después.
- Leer los pasos de Samsung Health o de otras apps.
- Contar las vueltas con el contador del cadenciómetro (spec 020, T-02).
