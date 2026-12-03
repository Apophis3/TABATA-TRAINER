# Spec 011 — Modo bici (la ruta sabe si vas a pie o en bici)

Estado: **borrador, pendiente de aprobación del usuario**. Idea del usuario en el chat (2026-12-03), tras una salida
en bici: «cuando detecta cadencia debería detectar que es la actividad de bicicleta, y todos los datos deberían ser
para bicicleta; las autovueltas por velocidad o pulsaciones, acordes a si es bici, caminando o corriendo». Rama:
ninguna, se trabaja en `main` (como las specs 009 y 010), salvo que el usuario diga otra cosa.

Revisado con el usuario el 2026-12-03 (D5–D9). La **T-08 de la Spec 010** (prueba de la fase B andar ↔ correr) queda
**aparcada**: el usuario va a hacer salidas en bici y se retoma más adelante.

## Problema (evidencia: salida del 2026-12-03 13:12, sesión `ac20a013…`, 23:07, 2,37 km, copiada del S22)
1. **La app no sabe qué deporte es.** Toda ruta es `FREE_RIDE`. La tarjeta «Tramos andando / corriendo» del detalle
   saca esta salida en bici como «Corriendo 5:32 · Parado 0:17 · Corriendo 3:27 · Parado 1:13» (Normal): sin pasos
   clasifica solo por velocidad, y ≥ 8 km/h es correr (RF-1.4 de la 010).
2. **La pantalla en vivo alterna bici ↔ a pie.** `cadenceActive` es «el sensor mandó un dato en los últimos 5 s». Al
   dejar de pedalear (bajadas, semáforos) el hueco «Cadencia / Ritmo» vuelve a «Ritmo /km». La vuelta en curso, la
   última vuelta y la lista de vueltas enseñan siempre ritmo y pasos. En esta salida solo hay cadencia en 319 de
   1295 s (de 2:10 a 3:30, rodando a 11–17 km/h, no hay ni un dato).
3. **El detalle pierde las paradas.** Con la bici quieta el GPS casi no da puntos (591 puntos en 1355 s) y
   `GaitSeriesBuilder` descarta los huecos de más de 10 s: la tarjeta cubre 10:29 de 23:07 y desaparecen las dos
   paradas de ~6 min (5:50–12:00 y 17:50–21:50), aunque el pulso se grabó cada segundo.
4. **El podómetro cuenta el pedaleo** como pasos (72–78 pasos/min los primeros 20 s; 33 pasos en total).
5. **En bici no hay vueltas automáticas** salvo las de 1 km: «Vueltas por actividad» estaba en Apagado y, encendida,
   RF-6.8 de la 010 la apaga en cuanto emite el cadenciómetro.
6. No hay forma de elegir vueltas por pulso, por velocidad o por cadencia: solo andar ↔ correr.

## Decisiones del usuario (2026-12-03)
- **D1** Selector **A pie / Bici / Auto**; Auto decide por el cadenciómetro.
- **D2** Vueltas automáticas de bici **por velocidad o por cadencia** (el usuario elige el criterio).
- **D3** Vuelta AUTO por distancia **cada 1 km también en bici** (sin cambios).
- **D4** Las vueltas por **zonas de pulso** quedan fuera: necesitan FC máx o zonas, que la app no tiene (spec propia).
- **D5** Un hueco de GPS solo cuenta como parado si además los dos puntos que lo rodean están a **≤ 25 m** (RF-5.1).
  Comprobado por el usuario en la salida del 03/12: los 17 huecos de las paradas miden 0–1,6 m con lecturas en el
  96–100 % de sus segundos; el único de 48 m (minuto 21) tiene lecturas en el 51 % y ya quedaba fuera.
- **D6** Umbrales de cadencia de partida **75 rpm** (Intervalo) y **70 rpm** (Recuperación); siguen provisionales y los
  fija el port en Python antes de la T-07 (RF-7.3, RF-7.4).
- **D7** En Bici, la tabla de vueltas del detalle y la exportación también en km/h y rpm, dentro de la fase A (RF-4.4).
- **D8** Bici forzada sin cadenciómetro: el hueco de cadencia enseña la velocidad media **de la ruta** (la actual ya
  está en su tarjeta) (RF-3.1).
- **D9** La regla de sesiones antiguas solo vale para rutas `FREE_RIDE`; las de Tabata no tienen deporte (RF-2.2).

## Requisitos

### Fase A — la ruta sabe si es a pie o en bici

#### R1 — Deporte de la ruta
- **RF-1.1** Cada ruta tiene un deporte: **A pie** o **Bici**.
- **RF-1.2** Ajuste **«Deporte»** en la pantalla de Ruta Libre, solo antes de Iniciar: **Auto** / A pie / Bici.
  **Auto por defecto.** Se guarda en el móvil para las siguientes salidas. Cambiarlo con una ruta en marcha no afecta a
  esa ruta.
- **RF-1.3** En **Auto** la ruta empieza como A pie y pasa a **Bici** cuando el cadenciómetro (C1 o C2) da cadencia
  > 0 en al menos **3 de los últimos 10 s** con la ruta en marcha (sin pausa). Un dato suelto no basta.
- **RF-1.4** Una vez en Bici, **se queda en Bici hasta Detener**, aunque se pare, deje de pedalear o se pierda el
  cadenciómetro. Nunca vuelve a A pie dentro de la misma ruta.
- **RF-1.5** En **A pie** o **Bici** forzados, el cadenciómetro no cambia el deporte (se sigue viendo y grabando su
  cadencia).
- **RF-1.6** El paso a Bici en Auto no vibra ni avisa; la pantalla cambia sola (R3).

#### R2 — Guardar el deporte
- **RF-2.1** Al Detener, la sesión guarda su deporte.
- **RF-2.2** Rutas antiguas (`FREE_RIDE` sin deporte guardado): son **Bici** si tienen cadencia media de bici (> 0), y
  **A pie** si no. No se reescriben. Las sesiones de Tabata no tienen deporte: esta regla no se les aplica.
- **RF-2.3** El Timer Tabata no cambia.

#### R3 — Pantalla en vivo en Bici
- **RF-3.1** El hueco «Cadencia / Ritmo» enseña siempre la cadencia C1 | C2 en rpm (0 o «--» si no se pedalea o no
  llega dato); nunca «Ritmo /km». Sin cadenciómetro conectado (Bici forzada), enseña la **velocidad media de la ruta**
  en km/h (la velocidad actual ya está en su propia tarjeta).
- **RF-3.2** Vuelta en curso: «Ritmo vuelta» pasa a **«Vel. media vuelta»** (km/h) y «Pasos» a **«Vel. máx vuelta»**
  (km/h). La cadencia de la vuelta siempre en rpm.
- **RF-3.3** «Última vuelta» y la lista de vueltas en vivo: velocidad media (km/h) en vez de ritmo y cadencia (rpm) en
  vez de pasos.
- **RF-3.4** Se oculta la franja «Pasos · Pasos/min · Zancada».
- **RF-3.5** A pie, todo igual que hoy.

#### R4 — Detalle de una sesión en Bici
- **RF-4.1** Sin tarjeta de zancada ni pasos; el ritmo se sustituye por la velocidad media.
- **RF-4.2** No sale la tarjeta «Tramos andando / corriendo». Sale **«Tramos en bici»** (R10, fase B).
- **RF-4.3** A pie, todo igual que hoy.
- **RF-4.4** La tabla de vueltas del detalle y la exportación de vueltas de una sesión en Bici: velocidad media (km/h)
  en vez de ritmo y cadencia (rpm) en vez de pasos, como RF-3.3. A pie, igual que hoy.

#### R5 — Las paradas cuentan en el detalle (corrige la fase A de la 010, a pie y en bici)
- **RF-5.1** Un hueco de más de 10 s entre puntos GPS es una **parada con el GPS callado** si se cumplen las dos
  condiciones: (a) los dos puntos que lo rodean están a **≤ 25 m** uno de otro, y (b) hay lecturas grabadas (pulso,
  cadencia o pasos) en **≥ 80 %** de sus segundos. Entonces genera una muestra por segundo con velocidad 0 y la
  distancia del último punto, y la parada sale como «Parado».
- **RF-5.2** Un hueco que no cumple las dos condiciones sigue sin muestras, como hoy: pausa, ruta sin sensores, o GPS
  perdido en marcha (túnel, puente, sin cobertura), donde los puntos quedan a más de 25 m.
- **RF-5.3** Esta salida del 03/12 debe cubrir los ~23 min y enseñar las dos paradas de ~6 min.

#### R6 — Podómetro en Bici
- **RF-6.1** En Bici los pasos no se enseñan ni cuentan para nada (vueltas, tramos). Se siguen grabando.

### Fase B — vueltas por actividad en bici

#### R7 — Criterio y clasificación en Bici
- **RF-7.1** En Bici, el ajuste «Vueltas por actividad» tiene su propio criterio: **Apagado / Velocidad / Cadencia**,
  más la sensibilidad Suave / Normal / Nerviosa (mismas ventanas que RF-3.1 de la 010). Por defecto, Apagado. Se
  guarda aparte del de a pie.
- **RF-7.2** **Por velocidad:** **Rodando** si ≥ **5 km/h**; **Parado** si < **3 km/h** y sin cadencia > 0. Entre 3 y 5
  se mantiene lo que había antes.
- **RF-7.3** **Por cadencia:** **Intervalo** si ≥ **75 rpm**; **Recuperación** si entre 1 y **70 rpm**, o 0 rpm (o sin
  dato) rodando a ≥ 3 km/h; **Parado** si sin cadencia y < 3 km/h, o sin cadencia ni GPS. Entre 70 y 75 se mantiene.
- **RF-7.4** Los umbrales de RF-7.2 y RF-7.3 son provisionales (valores de partida): se fijan con el port en Python
  sobre salidas reales antes de la T-07 (en la salida del 03/12 la cadencia va de 20 a 88 rpm), como se hizo con
  RF-1.5 de la 010.

#### R8 — Mismas reglas de corte
- **RF-8.1** Confirmación al 80 %, corte retroactivo, parada mínima, tramo mínimo y unión de tramos cortos: las de R2 de
  la 010, sin cambios.
- **RF-8.2** A pie, los tramos y vueltas de la 010 dan exactamente lo mismo que hoy.

#### R9 — En directo
- **RF-9.1** Cada corte crea una vuelta de la serie **«Actividad»** con su actividad (Rodando / Parado, o Intervalo /
  Recuperación / Parado), como RF-6.2 y RF-6.3 de la 010.
- **RF-9.2** Aviso al confirmarse el cambio, con vibración propia de cada actividad y el texto arriba ~1,5 s:
  «🚴 Rodando», «⏸ Parado», «🔥 Intervalo», «😮‍💨 Recuperación».
- **RF-9.3** **Sustituye a RF-6.8 de la 010.** En Auto, al pasar a Bici se descartan los tramos a pie en curso (sin
  vuelta, sin aviso) y empiezan los de bici con el criterio de bici; su primera vuelta empieza en 0. Las vueltas a pie
  ya creadas se quedan.
- **RF-9.4** En spinning (cadenciómetro y sin GPS), el criterio Cadencia funciona; el de Velocidad no crea vueltas.

#### R10 — Detalle «Tramos en bici»
- **RF-10.1** En una sesión en Bici, la tarjeta **«Tramos en bici»** con selector **Velocidad / Cadencia** y Suave /
  Normal / Nerviosa (empieza en Velocidad · Normal; no se guarda).
- **RF-10.2** Resumen por actividad y una fila por tramo: duración, distancia, velocidad media (km/h), pulso medio y
  cadencia media (rpm).
- **RF-10.3** También sin GPS (spinning): la serie sale solo de las lecturas grabadas. En Velocidad sin GPS, la
  tarjeta dice «Sin GPS: usa Cadencia».

## Fuera de alcance (anotado, no aprobado todavía)
- Vueltas por **zonas de pulso** (configurar FC máx o zonas; valdría para bici y a pie).
- Vueltas por bandas de velocidad (< 15 / 15–25 / > 25 km/h): en bici dependen del terreno y el viento.
- Vuelta AUTO configurable (1 / 5 / 10 km o una milla): va en el apartado «Vueltas» de la visión de la 010.
- Autopausa al parar y velocidad media en movimiento.
- Detectar bici → a pie dentro de la misma ruta (triatlón, bajarse a empujar la bici).
- Grabar la cadencia de C2 segundo a segundo (hoy `sensor_readings.cadence` es solo C1).
