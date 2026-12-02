# Spec 010 — Vueltas por actividad (andar ↔ correr y paradas)

Estado: **borrador, pendiente de aprobación del usuario**. Idea del usuario en el chat (2026-12-02): «añadir autolaps
por cambios de velocidad cuando uno va caminando a corriendo, poder poner opciones de autolap». Elegido en el chat
(2026-12-02): disparadores **andar ↔ correr + paradas**; calcularlas **en diferido primero** (detalle de la sesión) y
**después en directo**. Rama: ninguna, se trabaja en `main` (igual que la Spec 009), salvo que el usuario diga otra cosa.

## Problema
1. Hoy solo hay vueltas cada 1000 m (AUTO) y con la banderita (MANUAL). En una salida que mezcla andar y correr,
   ninguna de las dos separa los tramos corriendo de los tramos andando: el ritmo de cada km mezcla los dos.
2. Las paradas (semáforos, descansos) se meten dentro de la vuelta y estropean su ritmo medio.
3. Room no guarda los pasos/min segundo a segundo: `saveSensorReading` solo graba pulso y cadencia de bici, y se salta
   el segundo si no hay ninguno. Sin ese dato no se puede distinguir bien andar de correr después de la salida.

## Requisitos

### R1 — Clasificación andar / correr / parado
- **RF-1.1** Cada segundo en marcha (sin pausa) se clasifica como **Corriendo**, **Andando** o **Parado**.
- **RF-1.2** Con pasos/min disponibles: Corriendo si ≥ **145** pasos/min; Andando si entre **60** y **135**. Entre 135 y
  145 se mantiene lo que había antes (histéresis), para que no salte de uno a otro.
- **RF-1.3** Si los pasos dicen «correr» pero la velocidad GPS es < **3 km/h**, cuenta como Andando (saltar en el
  sitio no es correr).
- **RF-1.4** Sin pasos/min (sesiones antiguas, o sin podómetro): solo por velocidad GPS. Corriendo si ≥ **8 km/h**;
  Andando si entre **2** y **7 km/h**. Entre 7 y 8 se mantiene lo que había antes.
- **RF-1.5** Parado: velocidad < **1,5 km/h** y menos de **60** pasos/min (o sin pasos). *(Cambiado de 20 a 60 el
  2026-12-02 tras la prueba T-05: los pasos/min son la media de 10 s y siguen entre 100 y 36 unos 10 s después de
  pararse, así que con < 20 una parada de 17 s se quedaba en 8 s y no salía en Normal. 60 es el mínimo de andar.
  Contrapartida: arrastrar los pies a menos de 60 pasos/min sin velocidad GPS cuenta como parado.)*
- **RF-1.6** Un segundo que no encaja en nada (por ejemplo, 1,5–2 km/h sin pasos) mantiene lo que había antes. Si
  no hay nada antes (primer segundo), cuenta como Andando.
- **RF-1.7** Los pasos se miran segundo a segundo: un segundo sin dato de pasos se clasifica solo por la velocidad,
  aunque el resto de la salida sí tenga pasos.

### R2 — Cortes de tramo
- **RF-2.1** Un tramo nuevo empieza cuando la actividad nueva domina (≥ **80 %** de los segundos) durante un tiempo
  de confirmación seguido (tabla de R3). Un cambio más corto no corta.
- **RF-2.2** **Corte retroactivo:** el tramo nuevo empieza en el **primer segundo** de la actividad nueva, no en el
  segundo en que se confirma. Tiempo y distancia del corte son los de ese primer segundo.
- **RF-2.3** Una parada solo crea tramo si dura al menos el mínimo de parada (tabla de R3). Si es más corta, se queda
  dentro del tramo en curso.
- **RF-2.4** Un tramo de andar o correr más corto que el tramo mínimo (tabla de R3), o una parada más corta que la
  parada mínima, se une al tramo anterior. Si es el primero, se une al siguiente. Después, dos tramos seguidos de la
  misma actividad se juntan en uno. Si todos son cortos, queda un solo tramo con la actividad que más tiempo suma.
- **RF-2.5** Los tramos son contiguos: cubren la salida entera, de Iniciar a Detener, sin huecos ni solapes. La pausa
  no es un tramo: el tiempo en pausa no cuenta.
- **RF-2.6** El último tramo termina al Detener (en el momento de la pausa si se para estando en pausa).

### R3 — Sensibilidad
- **RF-3.1** Tres niveles; el usuario elige el nombre, nunca números:

  | Nivel | Confirmación | Parada mínima | Tramo mínimo |
  |---|---|---|---|
  | Suave | 25 s | 20 s | 45 s |
  | **Normal** (por defecto) | 15 s | 10 s | 30 s |
  | Nerviosa | 8 s | 6 s | 15 s |

### R4 — Fase A: tramos en el detalle de la sesión (en diferido)
- **RF-4.1** En el detalle de una sesión de Ruta Libre aparece la tarjeta **«Tramos andando / corriendo»** si la
  sesión tiene al menos 2 puntos GPS.
- **RF-4.2** La tarjeta tiene un selector **Suave / Normal / Nerviosa** (empieza en Normal). Al cambiarlo, los tramos
  se recalculan al momento. La elección no se guarda.
- **RF-4.3** Resumen arriba, una línea por actividad que aparezca: «🏃 Corriendo · 5 tramos · 22:10 · 4,12 km»,
  «🚶 Andando · 4 tramos · 9:30 · 0,98 km», «⏸ Parado · 3 · 1:40».
- **RF-4.4** Debajo, una fila por tramo en orden: icono, duración, distancia, ritmo (min/km; «--» si está parado o
  mide < 50 m), pulso medio (HR1; «--» si no hay) y pasos/min medios (si hay).
- **RF-4.5** En las sesiones sin pasos/min guardados aparece el aviso «Sin pasos guardados: tramos calculados solo por
  la velocidad».
- **RF-4.6** Los tramos **no se guardan**: se calculan cada vez que se abre la sesión. Las vueltas AUTO y MANUAL de la
  sesión no cambian.

### R5 — Guardar los pasos/min de cada segundo
- **RF-5.1** En Ruta Libre, cada segundo en marcha se guarda también el dato de pasos/min en vivo (el mismo que se ve
  en pantalla, media de los últimos 10 s), junto al pulso y la cadencia de bici.
- **RF-5.2** Si en ese segundo no hay pulso ni cadencia de bici pero sí pasos/min > 0, la fila se guarda igual.
- **RF-5.3** Las sesiones antiguas no se tocan (el dato queda vacío). El Timer Tabata no cambia.

### R6 — Fase B: vueltas por actividad en directo (después de probar la fase A)
- **RF-6.1** Ajuste **«Vueltas por actividad»** en la pantalla de Ruta Libre, solo antes de Iniciar: Apagado / Suave /
  Normal / Nerviosa. **Apagado por defecto.** Se guarda en el móvil para las siguientes salidas. Cambiarlo con una
  ruta en marcha no afecta a esa ruta.
- **RF-6.2** Con el ajuste encendido, cada corte de R2 crea una vuelta de una **serie nueva** («Actividad»), con su
  propia numeración. No altera las vueltas AUTO ni MANUAL, ni al revés.
- **RF-6.3** Cada vuelta de actividad guarda su actividad (Corriendo / Andando / Parado) y las mismas métricas que una
  vuelta AUTO (tiempo, distancia, velocidad media y máxima, pulso, cadencia, pasos, desnivel).
- **RF-6.4** *(Aclarado 2026-12-02, D1 de `plan.md` §5.8: el aviso sale al confirmarse el cambio; la vuelta aparece en
  la lista cuando queda fija, al durar el tramo nuevo su mínimo. Si ese tramo acaba siendo corto, no hay vuelta
  aunque haya avisado.)* Al confirmarse un cambio, el móvil vibra con un patrón propio de cada actividad (distinto del de km y
  del de vuelta manual) y aparece arriba un aviso «🏃 Corriendo» / «🚶 Andando» / «⏸ Parado» (~1,5 s).
- **RF-6.5** Con la misma sensibilidad, los tramos en directo coinciden con los que da la fase A sobre esa misma
  salida (salvo el redondeo a segundos).
- **RF-6.6** Al Detener se guarda el tramo en curso como última vuelta de actividad, si dura ≥ 5 s. No vibra ni avisa.
- **RF-6.7** En la lista de vueltas en vivo, en el detalle y en las exportaciones, las vueltas de actividad se
  muestran como su propia serie, con su icono.
- **RF-6.8** *(Añadido 2026-12-02 tras una sesión de spinning: sin GPS ni pasos, toda la sesión salía como una sola
  vuelta «Parado».)* Si el cadenciómetro de bici (C1 o C2) emite durante la ruta, desde ese momento no se crean
  vueltas por actividad: se apagan para esa ruta sin cerrar el tramo en curso, sin vibrar ni avisar. Las ya creadas
  se quedan. En spinning, con el cadenciómetro desde el principio, no sale ninguna. Las vueltas por cadencia de bici
  son otra spec (ver «Fuera de alcance»).

## Visión completa del usuario (2026-12-02, para specs futuras; esta spec solo cubre «por ritmo» y las paradas)
Un apartado **«Vueltas»** en los ajustes de cada actividad (correr, bici, montaña) para activar, apagar y añadir
vueltas:
- Vuelta por distancia: sí/no y cada cuánto (1 km, X km o una milla).
- Vueltas manuales: sí/no y cómo se marcan (botón o gesto).
- Vueltas automáticas: **por ritmo** (andar ↔ correr: esta spec); por pulso (entrar o salir de una zona, pasar de un
  valor); por terreno (empezar una subida, la cima, cada 100 m de desnivel); por lugar (volver a la salida o a un
  punto marcado); por tiempo, o al reanudar tras una parada.
- Aviso de cada tipo de vuelta por separado: voz, vibración, solo pitido o silenciosa (solo sale en el resumen).

Al diseñar la fase B (`plan.md` §5) se revisa si el ajuste de RF-6.1 debe ir ya en ese apartado «Vueltas».

## Fuera de alcance (anotado, no aprobado todavía)
- Vueltas por zonas de pulso y tiempo de recuperación.
- Tramos de subida y bajada con el barómetro (desnivel, pendiente, VAM).
- Vuelta al pasar por un punto (circuitos) y autolap configurable (400 m, 1 milla, cada N minutos).
- Intervalos guiados por pulso dentro de Ruta Libre.
- Detectar el cambio bici ↔ a pie.
- **Vueltas de bici por cadencia y pulso, también en interior (spinning)** — idea del usuario, 2026-12-02, para una
  spec propia. Evidencia (sesión de spinning del 2026-12-02 12:16, 4:44, sin GPS): con un corte en ~85 rpm salen
  limpios los dos intervalos (1:05–1:34 y 2:32–3:02, 96–106 rpm) y las recuperaciones (48–73 rpm); sin cadencia desde
  4:06 = parado. El pulso va con retraso (máximo 4–7 s después de acabar cada intervalo y baja despacio: 149 → 139
  en 50 s), así que sirve para las métricas de cada vuelta y la recuperación, no para decidir el corte. Interior =
  cadenciómetro emitiendo y sin puntos GPS. La tarjeta del detalle también tendría que salir sin GPS (hoy RF-4.1 la
  exige).
- Umbral de pasos/min automático, buscando el valle entre los dos picos de cadencia de la salida.
- Colorear la ruta del mapa por actividad.
- Avisos por voz.
