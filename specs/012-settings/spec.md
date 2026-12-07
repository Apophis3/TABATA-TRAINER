# Spec 012 — Ajustes, Perfil y cambios con la ruta en marcha

Estado: **aprobada por el usuario el 2026-12-06** (plan aprobado en el chat; el diseño de la interfaz lo decide el
agente a petición del usuario). Rama: `main`. Sustituye al borrador antiguo de la 012, que se perdió sin commitear.
Va antes de la 013 (vueltas por zonas de pulso), que le pasa su R1 (FC de R3+ y zonas).

## Problema (palabras del usuario, 2026-12-06, resumidas)
1. Con la ruta en marcha **no se puede cambiar nada**: las pastillas Registro / Vueltas / Deporte se esconden al
   Iniciar y el servicio solo lee esos ajustes al pulsar Iniciar.
2. El botón **«Perfil»** de Home no hace nada (`NavGraph.kt`, `TODO`). No hay peso, altura, edad, FC máx, FC de
   R3+ ni zonas de pulso con su explicación.
3. **«Auto» se queda en Bici** hasta Detener (011, RF-1.4): si la salida acaba andando, las vueltas y la pantalla
   siguen en bici. El usuario quiere Auto «abierto» y por defecto: andar, correr o bici según lo que haga.
4. Pide «buscar otras opciones» para ligar las vueltas a cada actividad.

## Decisiones
- **D1 Interfaz** (decide el agente; patrón habitual de Garmin / Wahoo / Strava: engranaje en la actividad que abre
  una hoja sin parar la grabación):
  - Home: el botón «Perfil» pasa a **«Ajustes»** con icono de engranaje y abre la pantalla **Ajustes**.
  - Ruta Libre: **engranaje junto a los puntos de página (abajo), siempre visible** en las cuatro ventanas (en
    «PREPARADO», en marcha y en pausa; abajo queda a mano del pulgar y no tapa la barra de sensores) que abre la hoja
    **«Ajustes de la ruta»**. Las pastillas de «PREPARADO» se quedan como están (atajo).
- **D2 Cambios en marcha: aplican desde ese momento.** No se rehacen las vueltas ya guardadas. (Lo que el usuario
  recuerda de «cambiar Suave / Normal / Nerviosa y verlo al momento» es el selector de las tarjetas «Tramos …» del
  detalle de la sesión, que recalcula todo; eso sigue igual.)
- **D3** Los ajustes cambiados en marcha **quedan guardados** para la siguiente ruta (es el mismo ajuste).
- **D4** **Registro bruto** solo se cambia antes de Iniciar: sus archivos se abren al empezar (spec 008). En marcha
  sale en gris con la nota «Se aplica en la próxima ruta».
- **D5** El deporte guardado de la sesión (`workout_sessions.sport`) es el de **más tiempo** en la ruta; cada vuelta de
  actividad lleva su propia etiqueta. Sin migración de Room.
- **D6** El perfil se guarda en el móvil (SharedPreferences `profile`), como los demás ajustes. Sin Room.
- **D7** Zonas de pulso: Pallarés por % (< 70, 70–80, 80–90, 90–98, 98–100; R4 por encima, convenio de la app).
  **Cambio del usuario (2026-12-06):** la referencia es la **FC máx** del perfil o, sin ella, la de la **edad**
  (Tanaka); el campo FC de R3+ sale de la pantalla. Con 172: R0 < 120 · R1 120–137 · R2 138–154 · R3 155–168 ·
  R3+ 169–172 · R4 ≥ 173 («por encima de tu FC máx»: si llegas, súbela).
- **D7 bis — Zona «Reposo»** (petición del usuario, 2026-12-06 por la noche: «si las pulsaciones de reposo son 60,
  que vaya entre 60 y 110»). Zona nueva **por debajo de R0**: **Reposo < 60 %** de la FC de referencia; R0 pasa a
  **60–70 %**. Con 185: Reposo < 111 (hasta 110) · R0 111–129 · el resto igual. Etiqueta corta **«Rep»**, nombre
  «Reposo». Con **FC en reposo** en el Perfil, la tabla la muestra como suelo («60–110 lpm»); sin ella, «< 111 lpm».
  Por debajo de la FC en reposo también es Reposo (no hay zona más baja).
  - Vueltas por Pulso (013): Reposo es una zona más (parar en un semáforo corta una vuelta «Rep» distinta de R0).
  - Aviso: **una vibración larga** (600 ms) al entrar en Reposo; R0 a R4 siguen con 1 a 6 pulsos cortos.
  - Sin Room: la vuelta guarda `REST` como texto en `lap_records.label`. Las rutas guardadas no cambian.
- **D8 Fuera:** potenciómetros (la app no lee potencia; un tipo de sensor nuevo cambia el contrato de
  `SensorManager`: spec propia). Criterio de vueltas por pulso y tiempo en zonas: 013, justo después.

## Requisitos

### R1 — Perfil
- **RF-1.1** Campos, todos opcionales: **peso** (kg, 30–200, un decimal), **altura** (cm, 120–220), **mes y año de
  nacimiento** (año 1930–actual), **FC máx** (lpm, 120–230), **FC en reposo**
  (lpm, 30–100). Fuera de rango → no se guarda y sale el aviso del rango.
- **RF-1.2** Ayudas en pantalla: FC máx «la más alta que has visto de verdad; de ella salen tus zonas»; FC en reposo
  «al despertar, tumbado». (La FC de R3+ ya no se pide: D7.)
- **RF-1.3** Con fecha de nacimiento sale la edad.
- **RF-1.4** Se guarda al momento (sin botón Guardar).

### R2 — Zonas de pulso
- **RF-2.1** Con FC máx (o fecha de nacimiento, D7): tabla de las seis zonas (D7) con nombre, lpm calculados, **qué se siente** y
  **para qué se entrena** (texto propio de la app, en español sencillo).
- **RF-2.2** Sin FC máx ni fecha: la tabla no sale; en su lugar «Pon tu FC máx o tu fecha de nacimiento en Perfil
  para ver tus zonas». Encima de la tabla se dice de dónde sale la referencia (tu FC máx / por edad).
- **RF-2.3** Sugerencias para orientar, sin aplicarse solas: «Por edad (Tanaka): ≈ N lpm» (208 − 0,7 × edad, con
  fecha de nacimiento) con botón «Usar como FC máx», y «La más alta grabada: N lpm» (de las sesiones guardadas, solo
  informativa). Sin fecha o sin sesiones con pulso, su línea no sale.

### R3 — Pantalla Ajustes (desde Home)
- **RF-3.1** Cuatro apartados en este orden: **Perfil** (R1), **Zonas de pulso** (R2), **Ruta Libre** (R5) y
  **Dispositivos** (abre la hoja «Dispositivos» de la spec 007, la misma que se abre tocando la barra de sensores).
  Cada apartado es **plegable** (petición del usuario, 2026-12-06): empieza plegado y se abre o cierra tocando su
  cabecera (flecha a la derecha).
- **RF-3.2** Flecha atrás arriba a la izquierda y botón atrás del sistema vuelven a donde se estaba (Home o Ruta Libre).
- **RF-3.3** Vertical y horizontal, móvil y tablet: una columna con scroll (en horizontal, máximo ~600 dp de ancho,
  centrada).

### R4 — Engranaje en Ruta Libre
- **RF-4.1** Icono de engranaje a la derecha de los puntos de página, en las cuatro ventanas, en vertical y en
  horizontal, siempre visible.
- **RF-4.2** Abre la hoja «Ajustes de la ruta» con: Deporte, Vueltas a pie, Vueltas en bici, Vuelta automática,
  Registro bruto (D4), botón **Dispositivos** y botón **Perfil y zonas** (abre la pantalla Ajustes; al volver, la
  ruta sigue igual: cronómetro, mapa y vueltas).
- **RF-4.3** La grabación no se para ni se pausa por abrir la hoja o la pantalla Ajustes.

### R5 — Ajustes de Ruta Libre (los mismos en la pantalla y en la hoja)
- **RF-5.1** **Deporte**: Auto (por defecto) / A pie / Bici.
- **RF-5.2** **Vueltas** (petición del usuario, 2026-12-06: **una sola opción para a pie y bici**; sustituye a
  «Vueltas a pie» y «Vueltas en bici»): criterio **Apagado / Velocidad / Cadencia / Pulso** y sensibilidad
  **Suave / Normal / Nerviosa** (por defecto Normal; el criterio por defecto pasa a **Auto**, RF-5.2 bis). Vale
  para el deporte en curso:
  | Criterio | A pie | En bici |
  |---|---|---|
  | Velocidad | correr / andar / parado solo por la velocidad GPS (umbrales de la 010: correr ≥ 8 km/h, andar 2–7, parado < 1,5) | rodando / parado (011 RF-7.2) |
  | Cadencia | correr / andar / parado por los pasos/min (el criterio de hoy, 010 R1; sin pasos mira la velocidad) | intervalo / recuperación / parado por las pedaladas (011 RF-7.3) |
  | Pulso | cambio de zona R0–R4 con la FC máx (D7) — **T-02c** | igual |
  Velocidad necesita GPS: sin GPS (spinning, cinta) no corta hasta el primer punto (011 RF-9.4).
- **RF-5.2 bis — Criterio «Auto»** (petición del usuario, 2026-12-06: «si detecta que es a pie, que coja la
  velocidad, y si es en bicicleta, el pulso»). Opción nueva, la primera de la lista y **la de por defecto**:
  **a pie → Velocidad; en bici → Pulso**. Con Deporte Auto, al pasar de a pie a bici (o al revés, T-05) cambia de
  criterio con el deporte (el tracker ya se cambia, 011 RF-9.3). Con A pie o Bici forzados, el de ese deporte.
  - En bici sin zonas (Perfil sin FC máx ni fecha de nacimiento) → Velocidad.
  - En bici con zonas pero sin pulsómetro: como Pulso, no corta hasta el primer pulso (013 RF-2.2).
  - La sensibilidad es la misma para los dos. Los demás criterios siguen valiendo igual a pie y en bici.
  - Logcat: «Vueltas por actividad: Bici · Auto: Pulso · Normal (FC ref. 185)».
  - Quien ya tenga un criterio guardado lo conserva: elige «Auto» una vez en la hoja o en Ajustes.
- **RF-5.3** Paso de lo guardado antes: si no hay criterio nuevo guardado, sale del de antes (bici encendida → su
  criterio y su sensibilidad; si no, a pie encendido → Cadencia con su sensibilidad; si no, **Auto**, RF-5.2 bis). La pastilla
  «Vueltas» de PREPARADO y su ventana usan lo mismo. Las tarjetas del detalle de la sesión no cambian.
- **RF-5.4** **Vuelta automática por distancia**, una para a pie y otra para bici: Apagada / 1 / 2 / 5 km. Por
  defecto 1 km en los dos (lo de hoy). Al cambiarla en marcha, la siguiente vuelta automática se cuenta desde el
  final de la última (o desde el inicio si no hay ninguna).
  - Vale el ajuste del deporte en curso; con Auto, al pasar a Bici manda el de bici (RF-6.2).
  - Si al cambiarla la siguiente marca ya quedó atrás (p. ej. última vuelta en el km 3, vas por el 6,5 y pasas de
    5 km a 1 km, o la vuelves a encender), no se crean vueltas de golpe: la siguiente es la primera marca por
    delante (km 7), y esa vuelta mide desde el final de la última (decisión del agente, 2026-12-06; revisable).
  - **Apagada:** ni vueltas automáticas ni aviso del km (banner, pitido y vibración van con cada vuelta automática:
    con 2 km, «KM 2», «KM 4»…). Al Detener con ella apagada no se guarda el tramo final automático (spec 009 RF-6.1).
- **RF-5.5** **Registro bruto**: Sí / No (D4).

### R6 — Cambios con la ruta en marcha (servicio)
- **RF-6.1** Cambiar el criterio o la sensibilidad de las vueltas del deporte en curso: el tramo de actividad en
  curso se cierra como vuelta (si dura ≥ 5 s, como al Detener, 010 RF-6.6), sin aviso ni vibración, y empieza el
  tracker nuevo en ese punto. A «Apagado»: se cierra el tramo y no hay más vueltas de actividad.
- **RF-6.2** Cambiar el ajuste del otro deporte no hace nada hasta que la ruta pase a ese deporte.
- **RF-6.3** Cambiar el **Deporte** en marcha: A pie o Bici → la ruta pasa a ese deporte en ese segundo (fijo desde
  ahí); Auto → sigue con el deporte actual y vuelve a detectar (R7). Al cambiar de deporte, el tracker cambia como
  en la 011 RF-9.3, pero cerrando el tramo en curso (RF-6.1).
- **RF-6.4** Cada cambio deja una línea en el Logcat: «Vueltas por actividad cambiadas en Ns: …» / «Deporte: pasa a
  … en Ns (ajuste)».
- **RF-6.5** Al Detener, el deporte guardado es el de más tiempo (D5).
- **RF-6.6** Pantalla en vivo: al cambiar de deporte se ve la disposición del nuevo (la de la 011, por `stats.sport`).

### R7 — Auto «abierto»
- **RF-7.1** Auto empieza A pie y pasa a Bici como hoy (011 RF-1.3).
- **RF-7.2** **Nuevo:** de Bici vuelve a A pie si en los últimos **W s** no hay cadencia de bici > 0 y hay pasos/min
  > 0 en al menos **P s** de ellos. Parado sin pasos (semáforo) sigue en Bici. W y P los fija el port (T-05) con las
  rutas reales: **W = 30, P = 20** (port del 2026-12-07, `plan.md` §5). Al volver, el tramo de bici en curso se cierra
  como vuelta (≥ 5 s, como RF-6.1) y entran las vueltas a pie con los ajustes en vigor. Logcat: «🚶 Deporte: pasa a
  A pie en Ns (pasos sin pedalear, RF-7.2)» y «Tramo de actividad cerrado en Ns por paso a A pie».
- **RF-7.3** Tras volver a A pie puede volver a Bici con la regla de RF-7.1. Cada cambio cambia el tracker (RF-6.3).
- **RF-7.4** A pie / Bici forzados no cambian solos (como hoy).

## Fuera de alcance
- Potenciómetros y zonas por potencia (D8).
- Vueltas por zonas de pulso y tiempo en zonas (013).
- Rehacer en vivo las vueltas ya guardadas con la sensibilidad nueva (D2).
- Calorías (necesitarían peso y pulso: se podrá hacer con este perfil en otra spec).
- Ajustes de Tabata (siguen en su pantalla de configuración).
