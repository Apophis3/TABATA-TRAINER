# Spec 013 — Vueltas por zonas de pulso (a pie y en bici)

Estado: **aprobada en lo que hace falta para salir (2026-12-04, ~11:30)**: el usuario pidió tener las zonas «ya
puestas» para su salida en bici, antes de cerrar la 011 y la 012. Con eso quedan aprobados los límites de D1 y,
por decisión del agente (el usuario le deja decidir la interfaz), la pregunta 3: **sin «Parado» en Zonas** (D4).
Mientras no exista la pantalla Ajustes de la 012, **la FC de R3+ se escribe en la ventana «Vueltas por actividad»**
(D9). Escrita el 2026-12-04. Idea del usuario en el chat
(2026-12-04, durante la 011): «¿y lo de criterio en bici o andando o corriendo por HR?». Rama: `main`.
**Empieza cuando estén cerradas la Spec 011 (modo bici) y la 012 (Ajustes)**: usa el motor de vueltas por actividad
de la 010 / 011 y el apartado de la pantalla Ajustes de la 012, donde entra el perfil (012, D5).

**Cambio del 2026-12-06:** la 011 está cerrada. La **R1 de esta spec (FC de R3+, sugerencias y tabla de zonas) pasa
a la 012** (R1 y R2 de la 012; `HrZones` y `HrMaxSuggestions` se hacen en su T-01). Aquí quedan R2 a R5 (clasificar,
criterio Zonas, directo y detalle). La 013 empieza en cuanto se cierre la 012. La T-03 de esta spec ya no hace falta.

Antecedentes: la 011 la dejó fuera (D4: «necesitan FC máx o zonas, que la app no tiene»). La 012 deja fuera el perfil
personal (D5: «entrará con las vueltas por zonas de pulso»). En el código hay un `ActivityType.HR_ZONE` («Zonas HR»)
que no usa nadie: esta spec no lo usa (sigue siendo Ruta Libre, `FREE_RIDE`).

## Problema
1. Las vueltas por actividad solo cortan por **lo que haces** (andar / correr / parar; en bici, rodar / parar o
   intervalo / recuperación por cadencia), no por **el esfuerzo**. En una salida con cuestas, a la misma velocidad el
   pulso cambia mucho; en la spinning, el pulso dice más que la cadencia.
2. La app no sabe tu **FC máx** ni tu pulso en el VO2máx: sin eso no hay zonas.
3. El detalle de una sesión no dice **cuánto tiempo pasaste en cada zona**.

## Decisiones (propuestas del agente, 2026-12-04; el usuario le deja decidir la interfaz)
- **D1** (2026-12-04, cambiada a petición del usuario) Zonas con la **nomenclatura de Pallarés** («Zonas y
  Adaptaciones», Tabla 1; PDF del usuario `D:\IA\PulseMonitor\zonas de entrenamiento palleres.pdf`).
  **Referencia: la «FC de R3+»**, el pulso en el VO2máx (el 100 % de Pallarés). Para el usuario, **176** (su prueba
  de laboratorio). Las zonas son % de esa referencia.
  En Pallarés, R4, R5 y R6 no tienen pulso («-»: van por % de la VAM y lactato) y R3+ = 100 % de la FC máx. Pero el
  usuario pasa de 176 en bici (170 y pico, a veces 180; 190 casi nunca; 196 una vez en ruta): **por encima de su
  R3+ la app pone «R4»** (decisión del usuario, 2026-12-04). Es un convenio de la app, no la definición de
  Pallarés: un esfuerzo de R4 (repeticiones de 2–3 min, Tabla 2) dura lo bastante para que el pulso suba por encima
  del de R3+, pero no todo pulso por encima es R4 (calor, cansancio o deriva cardiaca lo suben 5–10 lpm a la misma
  intensidad). R5 y R6 (90 s o menos) no se distinguen por pulso: quedan fuera.
  La tabla deja huecos entre zonas (65–70 %, 90–95 %, 98–100 %); para clasificar cada segundo hacen falta límites
  seguidos. Propuesta del agente, con la Tabla 2 del mismo PDF (Continuo Extensivo «R0 R1» < 70 %; Continuo
  Variable 2 e Interválico Extensivo Largo «R2 R3» 90–95 %):
  | Zona | Pallarés | % FC de R3+ (app) | Con FC de R3+ = 176 |
  |---|---|---|---|
  | R0 Regenerativo | < 65 % | < 70 % | < 123 lpm |
  | R1 Umbral aeróbico | 70–80 % | 70–80 % | 123–140 |
  | R2 Umbral anaeróbico | 80–90 % | 80–90 % | 141–157 |
  | R3 VO2máx | 95–98 % | 90–98 % | 158–171 |
  | R3+ VO2máx | 100 % | 98–100 % | 172–176 |
  | R4 (por pulso, convenio de la app) | – (105–120 % VAM) | > 100 % | ≥ 177 |
  Fijas en esta spec: zonas a mano y por % de FC de reserva (la otra columna de Pallarés, necesita FC en reposo)
  quedan fuera.
- **D2** La FC de R3+ la **escribe el usuario** en Ajustes (lo mejor: la de una prueba de esfuerzo). Para orientar,
  la pantalla enseña, sin aplicarlas solas: la **FC máx estimada por edad** (208 − 0,7 × edad, fórmula de Tanaka) y
  la **más alta grabada** en tus sesiones (con su fecha, por si es un pico falso de la banda). Con R4 por encima
  (D1), la más alta grabada ya no es la FC de R3+: es solo información. (2026-12-04) La edad sale del **mes y año de
  nacimiento**, que se guardan en el mismo apartado (opcional) para que la estimación se ponga al día sola: el
  usuario creía que ya había un perfil con su edad, y no lo hay (el botón «Perfil» de Home lleva a un `TODO`).
- **D3** «Zonas» es **un criterio más** de «Vueltas por actividad», para el deporte que se elija: a pie, **Andar /
  correr** o **Zonas**; en bici, **Velocidad**, **Cadencia** o **Zonas**. La sensibilidad (Suave / Normal / Nerviosa)
  es la misma de siempre.
- **D4** El criterio Zonas **no tiene «Parado»**: el pulso mide el esfuerzo, no el movimiento. Al pararse, el pulso
  baja y sale la zona que toque.
- **D5** Pulso que manda: el de **HR1 si emite; si no, HR2** (como la cadencia en la 011, RF-2.4). Con dos personas
  y dos bandas, los cortes siguen a HR1.
- **D6** El **retraso del pulso** (tarda unos 30–60 s en subir o bajar tras un cambio de ritmo) **no se corrige** en
  esta spec: los cortes llegan cuando el pulso cambia de zona. El port en Python (T-01) mide ese retraso en sesiones
  reales; si sale constante, el usuario decide si se adelanta el corte (sería otra decisión).
- **D7** **Histéresis** para no cortar cada vez que el pulso baila en un límite: para **subir** de zona hay que llegar
  al límite; para **bajar**, quedar **3 lpm por debajo**. El valor exacto lo fija el port (T-01), como los umbrales
  de bici en la 011.
- **D9** (2026-12-04, agente) Hasta la pantalla Ajustes de la 012, la FC de R3+ va al final de la ventana «Vueltas
  por actividad» (apartado «Pulso (para Zonas)»), con las seis zonas en lpm debajo (RF-1.1, RF-1.3). Cuando exista
  Ajustes, se mueve allí con las sugerencias de RF-1.2. El aviso en vivo es «❤️ R2» (sin los lpm: el pulso ya se
  ve en la pantalla; RF-4.2 simplificado) y en la lista de vueltas la etiqueta es la zona («R2·3»).
- **D8** Sin migración de Room: las vueltas guardan su zona en `lap_records.label` (texto), como las de actividad.
  El detalle calcula las zonas con la **FC de R3+ actual** (si se cambia, el detalle de una sesión antigua cambia; las
  vueltas ya guardadas no).

## Requisitos

### R1 — FC de R3+ (en Ajustes, apartado nuevo de la 012)
- **RF-1.1** Apartado **«Pulso»** en Ajustes con **«FC de R3+ (VO2máx)»** (lpm, entre 120 y 230), con la ayuda «El
  pulso en tu VO2máx; por ejemplo, el de tu prueba de esfuerzo». Sin valor por defecto: hasta
  que se escribe, el criterio Zonas no se puede elegir (RF-3.3).
- **RF-1.2** Debajo, las dos sugerencias de D2: «Por edad» (mes y año de nacimiento, opcionales y guardados → «52
  años · FC máx ≈ 172 lpm», botón «Usar») y «La más alta grabada: 163 lpm (03/12)», solo informativa (D2). Sin fecha de
  nacimiento o sin sesiones con pulso, su línea no sale.
- **RF-1.3** Debajo, las seis zonas (R0–R4) con su nombre y sus lpm calculados («R1 · Umbral aeróbico · 123–140 lpm»),
  para comprobarlas.
- **RF-1.4** Se guarda en el móvil. Cambiarla con una ruta en marcha no afecta a esa ruta (se lee al Iniciar).

### R2 — Clasificar por zonas
- **RF-2.1** Cada segundo con pulso (D5) se clasifica en R0, R1, R2, R3, R3+ o R4 con los límites de D1 y la histéresis de D7.
- **RF-2.2** Segundos sin pulso: se mantiene la zona anterior. Sin ningún pulso desde que empezó el tracker, no hay
  vueltas hasta el primero (como Velocidad espera al GPS en la 011, RF-9.4).
- **RF-2.3** Reglas de corte de la 010 (R2), sin cambios: confirmación al 80 % de la ventana, corte retroactivo,
  tramo mínimo y unión de tramos cortos. A pie y en bici, los otros criterios dan exactamente lo mismo que hoy.

### R3 — Criterio en «Vueltas por actividad»
- **RF-3.1** La ventana «Vueltas por actividad» (011, RF-7.5) gana el criterio **Zonas**: a pie, «Criterio» Apagado /
  Andar-correr / Zonas + sensibilidad; en bici, Apagado / Velocidad / Cadencia / Zonas + sensibilidad. Cada deporte
  guarda el suyo.
- **RF-3.2** Valor de la pastilla «Vueltas»: el criterio («Zonas», «Andar-correr», «Velocidad»…), con las reglas de
  Auto de la 011 (RF-7.5).
- **RF-3.3** Sin FC de R3+ guardada, «Zonas» sale apagado con la nota «Pon tu FC de R3+ en Ajustes» (y un botón que lleva
  allí).
- **RF-3.4** En Auto con Zonas en los dos deportes, al pasar a Bici se cambia de tracker como en la 011 (RF-9.3),
  aunque el criterio sea el mismo: la primera vuelta de bici empieza donde acabó la última.

### R4 — En directo
- **RF-4.1** Cada corte crea una vuelta de la serie «Actividad» con su zona: **«R0», «R1», «R2», «R3», «R3+» o «R4»**, como
  RF-9.1 de la 011.
- **RF-4.2** Aviso al confirmarse el cambio, arriba ~1,5 s: «❤️ R2 · 150 lpm». Vibración: **tantos pulsos cortos
  como el puesto de la zona** (R0 = 1, R1 = 2, R2 = 3, R3 = 4, R3+ = 5, R4 = 6), para saberlo sin mirar.
  **(2026-12-06, spec 012 D7 bis)** Zona nueva **Reposo** («Rep», < 60 % de la FC de referencia) por debajo de R0, que
  pasa a 60–70 %: al entrar en Reposo, **una vibración larga**.
- **RF-4.3** La tabla de vueltas de la página 4 y la franja «Última vuelta» no cambian (enseñan la vuelta como
  cualquier otra; la etiqueta dice la zona).

### R5 — Detalle de la sesión
- **RF-5.1** Tarjeta **«Tiempo en zonas»** en toda ruta con pulso y FC de R3+ guardada: una barra por zona con el
  tiempo y el %, calculada con las lecturas segundo a segundo (D5) y la FC de R3+ actual (D8). Sin ella, la tarjeta
  dice «Pon tu FC de R3+ en Ajustes».
- **RF-5.2** Tarjeta **«Tramos por zonas»** con su selector Suave / Normal / Nerviosa (empieza en Normal; no se
  guarda): resumen por zona y una fila por tramo (duración, distancia, pulso medio y máx; a pie, ritmo; en bici, km/h
  y rpm). También sin GPS (spinning), desde las lecturas.
- **RF-5.3** La tabla de vueltas del detalle y la exportación enseñan la zona de cada vuelta de la serie «Actividad»
  («Actividad · R2»).
- **RF-5.4** Las sesiones de Tabata no cambian.

## Preguntas para el usuario (antes de aprobar)
1. ¿Sabes tu FC máx (de una prueba de esfuerzo o de otro reloj)? Si no, ¿te vale empezar con la estimada por edad?
   **Respuesta (2026-12-04):** nacido en septiembre de 1974 (52 años). Con pulsómetro, máx en ruta 196 y en
   laboratorio no pasa de 176. Comprobado por el agente:
   - La app no tiene perfil: ni edad ni FC máx guardadas (botón «Perfil» → `TODO` en `NavGraph.kt`).
   - En la base del S22 (copia de solo lectura, 19 sesiones con pulso desde el 02/12) el máximo es **163** (ruta en
     bici `0555471f`, 03/12 17:41): el 196 no es de esta app.
   - Por edad: 208 − 0,7 × 52 ≈ **172** (Tanaka); 220 − 52 = 168.
   - **Propuesta del agente: FC máx = 176** (laboratorio). Cuadra con la estimación por edad; 196 está 20 lpm por
     encima del laboratorio y es típico de un pico falso de banda (p. ej. al principio, con la banda seca, o
     enganchada a la cadencia). Si el 196 se mantuvo minutos subiendo una cuesta, sería real y habría que subirla.
     Zonas con 176: en D1 (Pallarés).
   **Confirmado por el usuario (2026-12-04): FC máx = 176.** Es el valor del port (T-01) y el que pondrá en Ajustes
   (T-03). Después, con el PDF de Pallarés, el usuario dijo que siempre ha visto **176 como su R3+** y propuso
   R4–R6 por encima, con R6 = 196 (o 194). Aclarado por el agente: en Pallarés R3+ = 100 % de la FC máx, así que
   «176 = R3+» es lo mismo que FC máx = 176; R4–R6 no van por pulso (D1), y un 196 real querría decir que la FC
   máx es 196 (el pulso no pasa de la máxima) y entonces R3+ sería 196, no 176. Las dos cosas no pueden ser a la
   vez. **Se queda 176** salvo que el usuario diga otra cosa.
   **Después (2026-12-04):** el usuario dice que en bici se pone en 170 y pico o 180, y que 190 casi nunca; quiere
   R3+ desde ~172 y **un R4 por encima**. Queda así (D1): 176 es su **FC de R3+** (no su FC máx: si pasa de 176,
   su máxima es más alta) y por encima de 176 la app pone R4.
2. ¿Te valen las zonas por % de FC máx (D1), o prefieres FC de reserva (necesita tu FC en reposo)?
   **Respuesta (2026-12-04):** nomenclatura de Pallarés (D1), por % de la FC de R3+, con R4 por
   encima. Falta que apruebe los límites
   seguidos de la tabla de D1.
3. ¿Quieres «Parado» también en el criterio Zonas (D4)? La propuesta es que no.

## Fuera de alcance (anotado)
- Zonas a mano, FC de reserva (Karvonen) y zonas por potencia.
- **R5 y R6 de Pallarés** (potencia anaeróbica y aláctica): duran 90 s o menos y no se ven en el pulso. Haría
  falta la VAM (velocidad aeróbica máxima, para correr) o la potencia (vatios, en bici), que la app no tiene. Una
  vuelta en R3+ o R4 puede ser en realidad un esfuerzo de R5–R6.
- Adelantar el corte para compensar el retraso del pulso (D6), salvo que el port lo justifique y el usuario lo pida.
- Avisos de «fuera de zona objetivo» (entrenar en una zona elegida) y entrenamientos por zonas: sería el modo
  `HR_ZONE` («Zonas HR»), otra spec.
- Zonas en el Timer Tabata.
- Vueltas por zonas de HR2 aparte (dos ciclistas): D5 usa HR1 o, si no emite, HR2.
