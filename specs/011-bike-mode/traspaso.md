# Traspaso Spec 011 — tras la T-05, antes de la T-06 (2026-12-03)

## Dónde estamos
- **Spec 010** (vueltas andar ↔ correr): T-01 a T-07 validadas (último total `./gradlew test` = **486/486**). La
  **T-08 (prueba del usuario de la fase B) queda aparcada** (decisión del usuario del 2026-12-03, cabecera de
  `spec.md`): va a hacer salidas en bici y la retoma más adelante. RF-6.8 de la 010 (apagar las vueltas por actividad
  con cadenciómetro) lo sustituye RF-9.3 de la 011.
- **Spec 011** (modo bici): spec aprobada el 2026-12-03 (D5–D9) y ampliada tras las pruebas (D10–D12). **T-01 a T-05
  validadas**; último total `./gradlew test` = **549/549** (T-05). La franja «Última vuelta» y una fila de la página 4
  con una vuelta real se comprueban en la T-06 (ver `tasks.md`). **Siguiente: la T-06** (prueba del usuario, fase A),
  solo cuando el usuario lo diga.
- T-05: RF-2.4 con la regla por segundo (C1 si emite, si no C2; «emite» = dato en los últimos 5 s) y los dos casos
  límite aceptados en `plan.md` §9; paradas con el GPS callado en `GaitSeriesBuilder` (port
  `herramientas/stop_gap_port.py`, resultados en `tasks.md`); detalle, vueltas manuales y hoja «Laps» del Excel en
  bici. La comprobación real de RF-2.4 (salida con el cadenciómetro de carretera en C2) es de la T-06.
- Resuelto antes de la T-06 (D13, decisión del usuario del 2026-12-03): RF-4.5 nuevo, el deporte («Bici» / «A pie»)
  en la cabecera del detalle junto a «GPS» (`plan.md` §5; lo programa el agente al empezar la T-06, sin tests nuevos).
  Las paradas de la salida en bici no tienen tarjeta en la fase A: el agente las comprueba con `stop_gap_port.py`, y
  en pantalla se ven con una parada de 1 min o más quieto en el paseo con Auto (el GPS pide 1 m de desplazamiento
  mínimo, así que se calla y la tarjeta «Tramos andando / corriendo» la saca como «Parado»). Texto de la T-06
  corregido en `tasks.md`. **La T-06 empieza cuando el usuario diga «empieza la T-06».**
- Hallazgos de las pruebas en el S22: el cadenciómetro de la spinning entra en **C1** y el de la bici de carretera en
  **C2**; el botón NUEVA VUELTA solo sale con la ruta en marcha y sin pausa (las capturas tras Detener no lo tienen).
  La regla RF-6.8 de la 010 sigue apagando las vueltas por actividad al detectar cadenciómetro hasta la T-08.
- Salida del 2026-12-03 17:41 (`0555471f…`, 16:40, Bici): la ubicación del móvil estaba apagada (sin GPS) y el
  cadenciómetro iba en C2, así que ninguna lectura por segundo tiene cadencia. De ahí D12 / RF-2.4 (T-05).

## La salida que lo motivó (evidencia)
- Sesión `ac20a013-365f-4790-8ca7-cfcab156c820`, 2026-12-03 13:12, 23:07, 2,37 km, app 1.6.173. «Vueltas por
  actividad» estaba en Apagado (no existe `shared_prefs/activity_laps.xml`). Sin registro en bruto.
- Datos: 1295 lecturas (pulso en todas, cadencia C1 > 0 solo en 319, pasos/min en 24), 591 puntos GPS. Rodando
  0:00–5:40 y 12:00–15:30, paradas ~5:50–12:00 y ~17:50–21:50, un rato andando hacia 17:30 (96–120 pasos/min).
- `specs/010-smart-laps/herramientas/gait_port.py` sobre esta salida da en Normal «R 5:32 · S 0:17 · R 3:27 ·
  S 1:13» (correr en bici) y solo 630 muestras (10:29) por los huecos de GPS: es la base de RF-5 de la 011.
- La base copiada estaba en una carpeta temporal del hilo anterior. En la **T-05** el agente la vuelve a copiar del
  S22 en modo lectura (`run-as … cat databases/tabata_trainer_db`, `-wal` y `-shm`, ver abajo) y repite con el port
  la comprobación de D5: los 17 huecos de parada (0–1,6 m, lecturas 96–100 %) cuentan como parado y el de 48 m del
  minuto 21 (51 %) no.

## Decisiones del usuario (2026-12-03)
- Selector **Auto / A pie / Bici** (Auto = cadenciómetro, se queda en Bici hasta el final).
- Vueltas de bici por **Velocidad** o por **Cadencia**; por **pulso**, spec aparte (necesita FC máx/zonas).
- Vuelta AUTO **cada 1 km también en bici**.
- Revisión de la spec (D5–D9): parada en el detalle solo si el hueco de GPS mide ≤ 25 m **y** tiene lecturas en
  ≥ 80 % de sus segundos; cadencia de partida 75 / 70 rpm (la fija el port antes de la T-07); tabla de vueltas del
  detalle y exportación en km/h y rpm en la fase A; Bici forzada sin cadenciómetro = velocidad media de la ruta;
  sesiones antiguas solo `FREE_RIDE`.

## Reglas que el usuario ya ha dejado claras
- **El hilo nuevo lo abre el usuario**, no el agente: no abrir sesiones ni subagentes para la tarea; trabajar en el
  hilo en el que se está.
- El agente **nunca** ejecuta Gradle ni `adb install` (tampoco `kotlinc`): los bloquea un hook. Para comprobar lógica,
  portarla a Python (`python -I`), en `specs/011-bike-mode/herramientas/`.
- **Número de tests:** leerlo de `app/build/test-results/testDebugUnitTest/TEST-*.xml` (sumar `tests`, `failures`,
  `errors`). Compilar o instalar desde Android Studio borra esa carpeta: pedir «ejecuta solo `./gradlew test` y
  escríbeme; no compiles ni instales hasta que te diga el total».
- El S22 Ultra suele estar por USB. `adb` solo en modo lectura: `adb exec-out screencap -p`, `uiautomator dump`,
  `adb exec-out run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db` (y `-wal`, `-shm`) para copiar la
  base. Ruta: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe`; en Git Bash, `export MSYS_NO_PATHCONV=1`.
- Una tarea cada vez; al acabar una no se empieza la siguiente sin permiso.
- No meter en ningún commit `gradle/gradle-daemon-jvm.properties` ni `ver test.txt`. `version.properties` se puede
  commitear con la versión probada.
- Commit solo cuando el usuario lo pida, en `main` y con mensaje en español como los anteriores.
- Responder en español, con resúmenes claros de conclusiones (el usuario no quiere leer solo el borrador).
