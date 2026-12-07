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
  fija el port en Python antes de la T-08 (RF-7.3, RF-7.4).
- **D7** En Bici, la tabla de vueltas del detalle y la exportación también en km/h y rpm, dentro de la fase A (RF-4.4).
- **D8** ~~Bici forzada sin cadenciómetro: el hueco de cadencia enseña la velocidad media **de la ruta** (la actual ya
  está en su tarjeta) (RF-3.1).~~ **Sustituida por D19** (2026-12-04).
- **D9** La regla de sesiones antiguas solo vale para rutas `FREE_RIDE`; las de Tabata no tienen deporte (RF-2.2).
- **D10** (tras la prueba de la T-03) Con un solo cadenciómetro, la tarjeta de cadencia es **única**: hoy se parte
  siempre en C1 | C2 y deja «--» en el hueco vacío. Solo se parte cuando emiten los dos, con la misma regla que la
  tarjeta de pulso (spec 007, R7.1), sin preguntar: un segundo cadenciómetro solo emite si se ha emparejado en
  Dispositivos (RF-3.6).
- **D11** (tras la prueba de la T-03) Los tres ajustes de antes de Iniciar no deben verse escalonados uno debajo de
  otro: van en **una sola fila compacta** para dejar el espacio a los datos (RF-1.7). Entra en la T-04.
- **D12** (tras la salida del 2026-12-03 17:41, sesión `0555471f…`) El cadenciómetro de la bici de carretera entra en
  el hueco **C2** (el de la spinning, en C1), y las lecturas segundo a segundo solo guardan C1: esa salida tiene 0 de
  1000 lecturas con cadencia (la media de la sesión sí, 34 rpm). Se graba segundo a segundo **C1 si emite y, si no,
  C2**, en la misma columna (RF-2.4). Entra en la T-05.
- **D13** (antes de la T-06, 2026-12-03) El detalle de una ruta enseña su **deporte** en la cabecera, junto a «GPS»
  (RF-4.5): así se ve si Auto acertó. Las **paradas** de una salida en bici no tienen tarjeta en la fase A (RF-4.2;
  «Tramos en bici» es de la T-09): en la T-06 se comprueban con el port sobre la base copiada, y en pantalla con una
  parada a pie en la ruta corta andando (tarjeta «Tramos andando / corriendo»). Sin tarjeta de paradas nueva en bici.
  Entra en la T-06.
- **D14** (2026-12-03, antes de repetir la prueba de la T-06) **Cambia la regla «siguen 9 casillas» de la spec 007
  (R7.2).** La casilla **HR2** de la página 3 (vuelta en curso, vertical y horizontal) solo sale si hay un pulsómetro
  **asignado al hueco HR2**: aceptado en el aviso de aparato nuevo (spec 007, R11) o guardado en «Dispositivos» con
  ese hueco (o que cae en él porque HR1 ya está ocupado). Un pulsómetro es un aparato aunque llegue por ANT+ y por
  BLE (spec 007, R1). Si no, **8 casillas**. Si se acepta uno a mitad de ruta, aparece. Los demás sitios donde sale
  HR2 en vivo no cambian por ahora (lista en `plan.md` §5 ter; el usuario decide). Tarea propia, la T-07,
  programada antes de repetir la prueba de la T-06 para probar las dos en la misma salida (RF-3.7).
- **D16** (T-09, 2026-12-04; diseño del agente, el usuario le deja decidir la interfaz) En bici hay 7 combinaciones
  (Apagado, o Velocidad / Cadencia × Suave / Normal / Nerviosa): tocar la pastilla «Vueltas» para pasar al siguiente
  valor ya no sirve. La pastilla abre una ventana «Vueltas por actividad» con lo del deporte elegido (RF-7.5).
- **D17** (T-09, 2026-12-04) Casos de directo que la spec no cerraba: la primera vuelta de bici empieza donde acabó
  la última vuelta de actividad ya creada, o en 0 si no hay (RF-9.3); por Velocidad no hay vueltas hasta el primer
  punto GPS de la ruta (RF-9.4); A pie forzado con cadenciómetro emitiendo, las vueltas a pie siguen (RF-9.3).
- **D18** (2026-12-04, tras la prueba de la sesión `4e52f7fe`; el usuario pide arreglarlo) Con dos cadenciómetros,
  uno en C1 que solo mandó «0 rpm» al conectarse y C2 pedaleando, la cadencia media de la sesión se guardó en 0 y las
  vueltas manuales sin cadencia: se elegía C1 por tener alguna lectura. El hueco que representa la sesión o la vuelta
  pasa a ser el primero con alguna lectura **> 0** (RF-2.5). Que la media cuente los ceros sigue sin decidir.
- **D19** (2026-12-04, petición del usuario tras ver «Vel. media» en la página 1; sustituye a D8) En la página 1 nunca
  sale «Vel. media»: el hueco «Cadencia / Ritmo» enseña **o la cadencia o el Ritmo**. En bici sin cadenciómetro
  conectado, el **Ritmo**, como a pie (RF-3.1). **Yendo a pie, siempre el Ritmo y la franja Pasos · Pasos/min ·
  Zancada**: el hueco ya no pasa a rpm aunque un cadenciómetro emita (cambia la regla de la spec 007, T-05, en la
  página 1), y la franja sale aunque aún no haya pasos (RF-3.4, RF-3.5).
- **D20** (2026-12-04, misma petición; Logcat del S22: tras Detener la spinning `c7344122`, «PREPARADO» seguía en
  Bici) Sin ruta en marcha («PREPARADO», al abrir la pantalla o tras Detener), la página 1 sale **como empezará la
  siguiente ruta**, según la pastilla «Deporte»: Auto o A pie → a pie; Bici → bici. Las páginas 3 y 4 siguen con el
  deporte de la ruta terminada (RF-3.8). Diseño del agente (el usuario le deja decidir la interfaz).
- **D21** (2026-12-07, aprobada por el usuario tras la salida en bici del 07/12 contrastada con el FIT del Garmin:
  la app guardó 11,7 rpm de cadencia media, el detalle enseñaba 48 y Garmin 52) **Cierra lo «sin decidir» de D18.**
  La cadencia media de bici (rpm) **no cuenta los ceros**: mide cómo pedaleas, no el rato parado. En **Ruta libre y en
  Tabata**, en la **sesión y en las vueltas** (RF-2.6). Los **segundos sin dato** (el cadenciómetro no emite: corte
  del ANT+ o del BLE, como el 07/12 de 13:06 a 13:21) **nunca cuentan**, ni como cero ni como nada; un **0 rpm real**
  (el sensor emite y dice 0) sí es dato. La media **con ceros** no se tira: va en el Excel como columna aparte
  **«Cadencia media con paradas»** (RF-2.7). Hoy el Excel y las vueltas **leen la cifra guardada** al Detener (no
  recalculan); solo el detalle de la sesión recalcula desde las lecturas por segundo. **Recalcular al abrir y al
  exportar**, con la parte del tiempo que cubre la media, aprobado por el usuario el mismo día (RF-2.8).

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
- **RF-1.5** En **A pie** o **Bici** forzados, el cadenciómetro no cambia el deporte (se sigue grabando su cadencia;
  a pie no sale en el hueco de la página 1, RF-3.5, D19).
- **RF-1.6** El paso a Bici en Auto no vibra ni avisa; la pantalla cambia sola (R3).
- **RF-1.7** (D11) En la pantalla de Ruta Libre sin iniciar, «Registro bruto», «Vueltas por actividad» y «Deporte» van
  en **una fila** de tres pastillas del mismo ancho, cada una con su icono, un nombre corto encima («Registro»,
  «Vueltas», «Deporte») y su valor debajo («Sí» / «No», «Apagado» / «Suave» / «Normal» / «Nerviosa», «Auto» /
  «A pie» / «Bici»), en vertical y en horizontal. Se tocan igual que hoy (el registro se enciende y apaga; los otros
  dos pasan al siguiente valor), salvo «Vueltas», que desde la T-09 abre su ventana (RF-7.5, D16). Con la ruta en marcha no se ven, como hoy.

#### R2 — Guardar el deporte
- **RF-2.1** Al Detener, la sesión guarda su deporte.
- **RF-2.2** Rutas antiguas (`FREE_RIDE` sin deporte guardado): son **Bici** si tienen cadencia media de bici (> 0), y
  **A pie** si no. No se reescriben. Las sesiones de Tabata no tienen deporte: esta regla no se les aplica.
- **RF-2.3** El Timer Tabata no cambia.
- **RF-2.4** (D12) Cada lectura segundo a segundo de la ruta guarda la cadencia del cadenciómetro de **C1 si emite y,
  si no, la de C2** (la regla de RF-2.4, por segundo: la cadencia media de la sesión, en cambio, elige un hueco para
  toda la ruta). Si emiten los dos, C1. Sin ninguno emitiendo, sin cadencia, como hoy. A pie y en bici. Las rutas ya
  grabadas no cambian. «Emite» = dato del cadenciómetro en los últimos 5 s (el vigilante de la pantalla en vivo).
  Revisado con el usuario el 2026-12-03; los dos casos límite aceptados están en `plan.md` §9.
- **RF-2.5** (D18) Cuando la sesión o una vuelta (manual, AUTO o por actividad) guarda **una sola** cadencia media y
  máxima, sale de **C1 si C1 dio alguna lectura > 0**; si no, de **C2 si dio alguna > 0**; si ninguno dio más de 0,
  como antes (C1 si tiene lecturas, si no C2). Igual con el pulso (HR1 / HR2) y el pulso mínimo de la sesión. La media
  del hueco elegido ya **no cuenta sus ceros** (D21, RF-2.6). Las sesiones ya grabadas no cambian.
- **RF-2.6** (D21) La cadencia media en rpm de la sesión (Ruta libre y Tabata) y de cada vuelta (manual, AUTO, por
  actividad) es la media **por segundo** de los segundos en que el cadenciómetro del hueco elegido (RF-2.5) emite y
  da **más de 0**. Ni los ceros ni los segundos sin dato cuentan (sin dato = nada del cadenciómetro en los últimos
  5 s, la regla de «emite» de RF-2.4). Sin ningún segundo pedaleando, «--». Vale para la pantalla, el detalle, las
  vueltas y el Excel. La cadencia máxima y la de carrera (pasos/min) no cambian.
- **RF-2.7** (D21) Columna **«Cadencia media con paradas»** en el Excel, en el resumen y en la tabla de vueltas: media
  por segundo de los segundos en que el cadenciómetro emite, **ceros incluidos**; los segundos sin dato no cuentan.
  Se calcula al Detener y se guarda (nuevo campo en Room para la sesión y la vuelta, migración 14 → 15). Rutas y
  sesiones grabadas antes: «--» (las lecturas por segundo no guardan los ceros y no se distingue un 0 de un hueco).
- **RF-2.8** (D21, aprobada 2026-12-07) La media sin ceros se **recalcula al abrir** el detalle y **al exportar** el
  Excel, desde las lecturas por segundo ya guardadas y las horas de inicio y fin de cada vuelta. **No se reescribe lo
  grabado.** Junto a la media se enseña **qué parte del tiempo cubre**: «cadencia en el 72 % del tiempo» = segundos
  con cadencia > 0 / tiempo en marcha (sin pausas) de la sesión o de la vuelta. Si algún día se guarda el resultado
  para no recalcular, se guarda **con la versión del cálculo**. Antes de cualquier escritura en la base (la migración
  de RF-2.7), **copia de la base**. Comprobación: la ruta del 07/12 debe dar unas **48–52 rpm** (Garmin 52,4).

#### R3 — Pantalla en vivo en Bici
- **RF-3.1** (D19) El hueco «Cadencia / Ritmo» enseña la cadencia en rpm mientras haya algún cadenciómetro conectado,
  con la tarjeta única o partida de RF-3.6 (0 si el sensor emite sin pedalear, «--» si no llega dato). Sin
  cadenciómetro conectado (Bici forzada, o los sensores ya dormidos), enseña el **Ritmo** (min/km), como a pie. Nunca
  «Vel. media» (la velocidad actual ya está en su propia tarjeta).
- **RF-3.2** Vuelta en curso: «Ritmo vuelta» pasa a **«Vel. media vuelta»** (km/h) y «Pasos» a **«Vel. máx vuelta»**
  (km/h). La cadencia de la vuelta siempre en rpm.
- **RF-3.3** «Última vuelta»: velocidad media (km/h) en vez de ritmo y cadencia (rpm) en vez de pasos. Tabla de
  vueltas en vivo (página 4): velocidad media de la vuelta («Vel.») en vez de ritmo y velocidad máxima («V. máx») en
  vez de pasos, en km/h; su columna «Cadencia» enseña solo la del cadenciómetro (rpm), nunca pasos/min.
- **RF-3.4** Se oculta la franja «Pasos · Pasos/min · Zancada».
- **RF-3.5** A pie, todo igual que hoy, salvo RF-3.6, RF-3.7 y (D19): en la página 1 el hueco enseña **siempre el
  Ritmo** (aunque emita un cadenciómetro) y la franja «Pasos · Pasos/min · Zancada» sale **siempre**, también con 0
  pasos («0 · -- · --»).
- **RF-3.6** (D10) Tarjeta de cadencia **única o partida**, con la regla de la de pulso (spec 007, R7.1). Desde D19
  solo sale en bici (a pie el hueco es el Ritmo):
  - Solo un cadenciómetro emite (dato en los últimos 5 s) → tarjeta **única** de ese hueco (C1 o C2).
  - Emiten los dos → tarjeta **partida C1 | C2**. Pasar de única a partida exige que el segundo siga emitiendo
    **8 s**; los demás cambios, 2 s. Así un dato suelto no la parte ni la hace parpadear.
  - No emite ninguno → se queda como estaba, con «--» (sin ninguno conectado, el Ritmo, RF-3.1). Al abrir la
    pantalla sin dato de ninguno, empieza **única con C1**.
- **RF-3.7** (D14) A pie y en bici: la rejilla de la vuelta en curso (página 3, vertical y horizontal) enseña la
  casilla «HR2» solo si el hueco HR2 tiene un pulsómetro asignado (guardado en «Dispositivos» o aceptado en el aviso
  de aparato nuevo). Si no, **8 casillas**, en el mismo orden y sin HR2. Aparece en cuanto se asigna (también a
  mitad de ruta) y, una vez asignado, se queda aunque la banda deje de emitir («--»), igual que el hueco. Un
  pulsómetro guardado pero apagado no ocupa el hueco: su casilla no sale hasta que emita. Sustituye «siguen 9
  casillas» de la spec 007, R7.2. No cambia lo que se graba.
- **RF-3.8** (D20) Página 1 sin ruta en marcha («PREPARADO»: al abrir la pantalla o tras Detener), en vertical y en
  horizontal: su disposición (hueco «Cadencia / Ritmo» y franja de pasos) es la del deporte con el que **empezará la
  siguiente ruta** según la pastilla «Deporte»: **Auto o A pie → a pie** (Ritmo y franja de pasos); **Bici → bici**
  (RF-3.1, RF-3.4). Si se cambia la pastilla en «PREPARADO», la página 1 cambia al momento. Lo demás de la página 1
  (tiempo, velocidad, distancia, pulso) sigue enseñando la ruta terminada, como hoy. Tras una ruta en bici, la franja
  sale «0 · -- · --»: los pasos que contó el podómetro pedaleando no se enseñan (RF-6.1). Las páginas 3 y 4 siguen
  con el deporte de la ruta terminada. Con la ruta en marcha o en pausa, el deporte de la ruta (R1).

#### R4 — Detalle de una sesión en Bici
- **RF-4.1** Sin tarjeta de zancada ni pasos; el ritmo se sustituye por la velocidad media.
- **RF-4.2** No sale la tarjeta «Tramos andando / corriendo». Sale **«Tramos en bici»** (R10, fase B).
- **RF-4.3** A pie, todo igual que hoy, salvo RF-4.5.
- **RF-4.4** La tabla de vueltas del detalle y la exportación de vueltas de una sesión en Bici: velocidad media (km/h)
  en vez de ritmo y cadencia (rpm) en vez de pasos, como RF-3.3. A pie, igual que hoy.
- **RF-4.5** (D13) La cabecera del detalle de una ruta enseña su deporte junto al indicador «GPS»: icono de bici y
  «Bici», o icono de andar y «A pie». Es el deporte guardado o, en rutas antiguas, el de RF-2.2 (así que una ruta
  antigua con cadencia sale como «Bici»). Las sesiones de Tabata no enseñan deporte (D9). En el historial no cambia
  nada.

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
  se mantiene lo que había antes; por debajo de 3 pedaleando, también (al arrancar desde parado sigue Parado hasta
  los 5 km/h). Sin nada antes, Rodando.
- **RF-7.3** **Por cadencia:** **Intervalo** si ≥ **75 rpm**; **Recuperación** si entre 1 y **70 rpm**, o 0 rpm (o sin
  dato) rodando a ≥ 3 km/h; **Parado** si sin cadencia y < 3 km/h, o sin cadencia ni GPS. Entre 70 y 75 se mantiene el
  Intervalo; si no venía de un Intervalo (Recuperación, Parado o nada), Recuperación: pedaleando no sigue Parado.
- **RF-7.4** Los umbrales de RF-7.2 y RF-7.3 son provisionales (valores de partida): se fijan con el port en Python
  sobre salidas reales antes de la T-08 (en la salida del 03/12 la cadencia va de 20 a 88 rpm), como se hizo con
  RF-1.5 de la 010. **Port del 2026-12-04 (`herramientas/bike_port.py`): se quedan 5 / 3 km/h y 75 / 70 rpm.** En
  `ac20a013`, Velocidad · Normal da justo las dos paradas de ~6 min (5:32–11:54 y 15:23–21:10); en la spinning
  `6221dbe7` la cadencia va en dos grupos (40–70 rpm y ≥ 90 rpm) y Cadencia · Normal saca los dos arreones de ~32 s
  como Intervalo. No hay salidas anotadas: se revisan en la T-10.
- **RF-7.5** (D16) La pastilla «Vueltas» de RF-1.7 abre la ventana **«Vueltas por actividad»** (ya no pasa al
  siguiente valor). Enseña lo del deporte elegido en la pastilla «Deporte»:
  - **A pie:** fila «A pie» con Apagado / Suave / Normal / Nerviosa.
  - **Bici:** «En bici», con el criterio (Apagado / Velocidad / Cadencia) y la sensibilidad (Suave / Normal /
    Nerviosa; apagada con el criterio en Apagado). Sensibilidad por defecto, Normal.
  - **Auto:** las dos, con la nota «En Auto, las de bici empiezan al pasar a Bici».
  Cada toque se guarda al momento; botón «Listo». Valor de la pastilla: a pie, el de a pie («Normal», «Apagado»); en
  bici, el criterio («Velocidad», «Cadencia», «Apagado»); en Auto, «Pie y bici», «Solo a pie», «Solo bici» o
  «Apagado». En verde si hay alguna encendida para el deporte elegido.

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
  ya creadas se quedan. (D17) Si ya hay alguna, la primera de bici empieza donde acabó la última (sin huecos ni
  solapes); lo normal es que no haya ninguna, porque Auto pasa a Bici en los primeros segundos. En **A pie** forzado,
  con un cadenciómetro emitiendo, las vueltas a pie siguen: ya no se apagan.
- **RF-9.4** En spinning (cadenciómetro y sin GPS), el criterio Cadencia funciona; el de Velocidad no crea vueltas.
  (D17) Por Velocidad, las vueltas no empiezan hasta el **primer punto GPS** de la ruta; entonces la primera empieza
  como en RF-9.3 (en 0 si no hay vueltas de actividad antes). Sin GPS en toda la ruta, ninguna.

#### R10 — Detalle «Tramos en bici»
- **RF-10.1** En una sesión en Bici, la tarjeta **«Tramos en bici»** con selector **Velocidad / Cadencia** y Suave /
  Normal / Nerviosa (empieza en Velocidad · Normal; no se guarda).
- **RF-10.2** Resumen por actividad y una fila por tramo: duración, distancia, velocidad media (km/h), pulso medio y
  cadencia media (rpm).
- **RF-10.3** También sin GPS (spinning): la serie sale solo de las lecturas grabadas. En Velocidad sin GPS, la
  tarjeta dice «Sin GPS: usa Cadencia».

## Fuera de alcance (anotado, no aprobado todavía)
- Vueltas por **zonas de pulso** (configurar FC máx o zonas; valdría para bici y a pie). Borrador en
  `specs/013-hr-zone-laps/` (2026-12-04), después de la 012.
- Vueltas por bandas de velocidad (< 15 / 15–25 / > 25 km/h): en bici dependen del terreno y el viento.
- Vuelta AUTO configurable (1 / 5 / 10 km o una milla): va en el apartado «Vueltas» de la visión de la 010.
- Autopausa al parar y velocidad media en movimiento.
- Detectar bici → a pie dentro de la misma ruta (triatlón, bajarse a empujar la bici).
- Grabar **las dos** cadencias C1 y C2 segundo a segundo a la vez (dos ciclistas): RF-2.4 guarda solo una, C1 o, si no
  emite, C2.
