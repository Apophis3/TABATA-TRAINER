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
- **D7** Zonas de pulso: las de la 013 D1 (Pallarés, por % de la FC de R3+; R4 por encima, convenio de la app). Con
  176: R0 < 123 · R1 123–140 · R2 141–157 · R3 158–171 · R3+ 172–176 · R4 ≥ 177.
- **D8 Fuera:** potenciómetros (la app no lee potencia; un tipo de sensor nuevo cambia el contrato de
  `SensorManager`: spec propia). Criterio de vueltas por pulso y tiempo en zonas: 013, justo después.

## Requisitos

### R1 — Perfil
- **RF-1.1** Campos, todos opcionales: **peso** (kg, 30–200, un decimal), **altura** (cm, 120–220), **mes y año de
  nacimiento** (año 1930–actual), **FC máx** (lpm, 120–230), **FC de R3+ (VO2máx)** (lpm, 120–230), **FC en reposo**
  (lpm, 30–100). Fuera de rango → no se guarda y sale el aviso del rango.
- **RF-1.2** Ayudas en pantalla: FC máx «la más alta que has visto de verdad»; FC de R3+ «tu pulso en el VO2máx, por
  ejemplo el de tu prueba de esfuerzo; de ella salen las zonas» (es la que el usuario llama submáxima); FC en reposo
  «al despertar, tumbado».
- **RF-1.3** Con fecha de nacimiento sale la edad. Si FC de R3+ > FC máx, aviso «La FC de R3+ no puede pasar de tu
  FC máx» (se guarda igual).
- **RF-1.4** Se guarda al momento (sin botón Guardar).

### R2 — Zonas de pulso
- **RF-2.1** Con FC de R3+ guardada: tabla de las seis zonas (D7) con nombre, lpm calculados, **qué se siente** y
  **para qué se entrena** (texto propio de la app, en español sencillo).
- **RF-2.2** Sin FC de R3+: la tabla no sale; en su lugar «Pon tu FC de R3+ en Perfil para ver tus zonas».
- **RF-2.3** Sugerencias para orientar, sin aplicarse solas: «Por edad (Tanaka): ≈ N lpm» (208 − 0,7 × edad, con
  fecha de nacimiento) con botón «Usar como FC máx», y «La más alta grabada: N lpm» (de las sesiones guardadas, solo
  informativa). Sin fecha o sin sesiones con pulso, su línea no sale.

### R3 — Pantalla Ajustes (desde Home)
- **RF-3.1** Cuatro apartados en este orden: **Perfil** (R1), **Zonas de pulso** (R2), **Ruta Libre** (R5) y
  **Dispositivos** (abre la hoja «Dispositivos» de la spec 007, la misma que se abre tocando la barra de sensores).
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
- **RF-5.2** **Vueltas a pie**: Apagado / Suave / Normal / Nerviosa (criterio Andar-correr; la 013 añade Zonas).
- **RF-5.3** **Vueltas en bici**: criterio Apagado / Velocidad / Cadencia y sensibilidad Suave / Normal / Nerviosa.
- **RF-5.4** **Vuelta automática por distancia**, una para a pie y otra para bici: Apagada / 1 / 2 / 5 km. Por
  defecto 1 km en los dos (lo de hoy). Al cambiarla en marcha, la siguiente vuelta automática se cuenta desde el
  final de la última (o desde el inicio si no hay ninguna).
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
  rutas reales; partida W = 30, P = 20.
- **RF-7.3** Tras volver a A pie puede volver a Bici con la regla de RF-7.1. Cada cambio cambia el tracker (RF-6.3).
- **RF-7.4** A pie / Bici forzados no cambian solos (como hoy).

## Fuera de alcance
- Potenciómetros y zonas por potencia (D8).
- Vueltas por zonas de pulso y tiempo en zonas (013).
- Rehacer en vivo las vueltas ya guardadas con la sensibilidad nueva (D2).
- Calorías (necesitarían peso y pulso: se podrá hacer con este perfil en otra spec).
- Ajustes de Tabata (siguen en su pantalla de configuración).
