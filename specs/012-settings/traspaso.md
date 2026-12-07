# ⚠️ LEER PRIMERO — 2026-12-07 (6.º hilo): T-05 HECHA EN CÓDIGO, FALTAN TESTS E INSTALAR

- Port hecho: **W = 30, P = 20** (plan §5). Código en `RideSportDetector` y `FreeRideService.updateSport()`.
  Tests `RideSportDetectorTest` +7 → **680/680 en verde** (XML 2026-12-07 10:47).
- Base del S22 copiada en `backup_db_20261207/` (en este PC las `backup_db_*` anteriores **no** están vacías).
- Siguiente: el usuario pasa `./gradlew test` (el agente lee el total del XML) e instala **desde este PC** (clave
  `5d2f6c10`, comprobada el 2026-12-07) sin desinstalar. Prueba: salida con Deporte Auto, bajarse y andar ≥ 30 s →
  Logcat «🚶 Deporte: pasa a A pie en Ns (pasos sin pedalear, RF-7.2)» y «Tramo de actividad cerrado en Ns por paso
  a A pie»; en semáforos no debe salir. Se puede juntar con la salida en bici pendiente (guion de abajo; al acabar,
  andar 1 min antes de Detener). La T-06 no existe: tras la T-05, nada nuevo sin permiso.
- **Las pruebas en exterior, más adelante** (lo dice el usuario). Mientras, se trabaja en la **spec 017** (aprobada el
  2026-12-07): ver `specs/017-auto-backup/` (`plan.md`, `tasks.md`). **T-01 hecha: 705/705 en verde** (XML
  11:37). **T-02 hecha en código** (copia automática; tests 705/705, XML 11:41): falta instalar y un Tabata
  corto en casa (Logcat «💾 Copia hecha: …»). → Probada en la BUILD 218: funciona. **T-03 hecha en código**
  (Ajustes → «Copias de seguridad» y aviso en Home; 709 tests esperados). → Probada (BUILD 220). **T-04 hecha en
  código** (importar copia; 711 tests esperados).

---

# (Anterior) 2026-12-07 (5.º hilo): EMPEZAR LA T-05; LA SALIDA EN BICI QUEDA PARA DESPUÉS

**El usuario autoriza en el chat empezar ya la T-05 (Auto abierto: de Bici vuelve a A pie)** y deja la salida en bici
para más tarde (su guion sigue abajo, sin cambios). Las specs 017 / 018 siguen sin permiso.

Leer antes: este traspaso, las primeras entradas de `00_estado_proyecto_y_memoria.md` (lo más nuevo arriba), y en
`specs/012-settings/`: `spec.md` R7, `plan.md` §5 y la T-05 de `tasks.md`.

## T-05: por dónde empezar (plan §5)
1. **Port primero** (fija W y P; sin él no se toca Kotlin). En este PC **no hay copia de la base**: las carpetas
   `backup_db_*` están vacías. Sacarla del S22 en solo lectura, con el móvil en la wifi (adb de abajo):
   `adb exec-out run-as com.tuapp.tabatatrainer cat databases/tabata_trainer_db > <copia>` (y lo mismo con
   `-wal` y `-shm` si existen), en una carpeta nueva `backup_db_20261207/` (ignorada por git). Si el móvil no está,
   pedirlo al usuario.
2. Port en `specs/012-settings/herramientas/auto_back_port.py` (`python -I`): rutas del 2026-12-06 (la de andar y
   luego bici, `25f09889…`) y las de bici del 03–04/12; por segundo, `sensor_readings.cadence` y `stepCadence`.
   Probar W = 20 / 30 / 45 y P = 10 / 20: ningún paso a A pie en paradas de bici, paso correcto en los ratos andando.
   Ojo: `stepCadenceSpm` es la media de los últimos 10 s (`FreeRideService.updateSteps`): un paso suelto da 10 s con
   pasos/min > 0. Resultado en `tasks.md`.
3. Luego el código (borrador de diseño del 4.º hilo, deshecho sin commit porque aún no había permiso):
   `RideSportDetector.onSecond(bikeCadenceRpm, stepsPerMin: Int? = null)`; en Auto y en Bici, ventana de W s de
   (cadencia > 0, pasos/min > 0); ventana llena, sin cadencia y con pasos en ≥ P s → A pie, `switchedThisSecond`
   (ahora en los dos sentidos) y ventanas a cero. Constantes `BACK_WINDOW_SEC` / `BACK_MIN_STEP_SEC`.
   `FreeRideService.updateSport()` pasa `s.stepCadenceSpm`; al volver a A pie, `reconfigureActivityLaps` con
   `ActivityLapSetup.of(FOOT, …)` de `appliedSettings` (RF-7.3, cierra el tramo); el paso a Bici sigue con RF-9.3.
   Log «🚶 Deporte: pasa a A pie en Ns (pasos sin pedalear, RF-7.2)».
4. Tests en `RideSportDetectorTest` (plan §5). El usuario compila e instala **desde este PC** (clave 5d2f6c10, la del
   S22). Total esperado = 673 + los nuevos.

---

# (Anterior) 2026-12-07: salida en bici — guion vigente, pospuesta por el usuario

Lo de abajo sigue valiendo para cuando el usuario salga.

## Al abrir el hilo (en este orden)
1. `git status`. Si hay cambios sin commit de un hilo anterior que se interrumpió: **no commitear ni descartar**;
   enseñárselos al usuario y esperar a que diga qué hacer. (`version.properties` cambiado solo por compilar se
   arregla con `git checkout -- version.properties`, también preguntando antes.)
2. `git pull` en `main`.
3. **No compilar ni instalar nada** (Clave 5; además ya está la BUILD 213 en el S22). **Desde el otro PC nunca
   instalar** mientras no se haya copiado el `debug.keystore` de este PC: con otra clave Android obliga a
   desinstalar y **se borran todas las rutas** (pasó el 2026-12-06 a las 11:44).

## Estado
- S22: **BUILD 213**, tests **673/673**. Validadas T-02e y T-04b (prueba corta). Faltan T-02c, T-02d y T-04.
- **Logcat del S22: máximo 5 MiB por registro.** El usuario puso 8 MB en Opciones de desarrollador y reinició
  (2026-12-06, 20:17), pero `adb logcat -g` sigue diciendo 5 MiB (`adb logcat -G 16M` respondió «MAX log buffer size
  is 5 MiB»). En ruta caben unos **20 min**: por eso la prueba en bici se corta en el km 4.
- adb: `C:\Users\APO\AppData\Local\Android\Sdk\platform-tools\adb.exe -s R3CTA0JHTEZ` (solo lectura: `devices`,
  `logcat -d`, `logcat -g`). **Nunca `adb logcat -c`** (vacía el registro).

## Guion de la salida en bici (el que tiene el usuario)
1. Encender el pulsómetro HR1 y el cadenciómetro C1.
2. Ruta Libre → engranaje → Vueltas: **Auto** · Deporte: **Auto** · Vuelta automática, Bici: **2 km**. Cerrar la hoja.
3. Iniciar.
4. Andar 2 min.
5. Subirse a la bici y pedalear 5 min.
6. Engranaje → cambiar la sensibilidad → cerrar.
7. Engranaje → Deporte: **Bici** → cerrar. Pedalear 2 min.
8. Engranaje → Deporte: **Auto** → cerrar.
9. Pedalear al menos 3 min con el pulso por encima de 130.
10. Seguir hasta pasar el km 4 de bici.
11. Detener nada más pasar el km 4 (≈ 20 min desde Iniciar).
12. Si quiere seguir pedaleando, otra ruta aparte.
13. En casa, con el móvil en la wifi, avisar al agente.

## Qué lee el agente después (`adb logcat -d -v time`, nada más volver)
- T-02d: «Vueltas por actividad: A pie · Auto: Velocidad»; al pasar a bici «Bici · Auto: Pulso · … (FC ref. 185)».
- T-02c: «Cambio confirmado a R…» (pulso > 130).
- T-04: «Vueltas por actividad cambiadas en Ns», «Tramo de actividad cerrado en Ns por cambio de ajustes»,
  «Deporte: pasa a … (ajuste)», «Deporte guardado: … (a pie N s, bici N s)».
- T-04b: «📏 Vuelta automática: … Bici cada 2 km», «⚡ AUTO-LAP» solo en los km 2 y 4, aviso «KM 2» / «KM 4» (no «KM 1»).
- Sin cierres (`FATAL EXCEPTION`, `AndroidRuntime`).
Con eso: anotar el resultado en `tasks.md` y en la bitácora, commit y push, y preguntar al usuario si marca las tareas.

---

# Traspaso — 2026-12-06 (noche, 4.º hilo): BUILD 213 instalada; T-02e y T-04b validadas

Para el hilo nuevo. Leer antes `AGENTS.md` (5 Claves), `docs/constitution.md`, `00_estado_proyecto_y_memoria.md`
(entradas «2026-12-06 (noche, 3.er hilo, cierre)» y «… 3.er hilo») y `specs/012-settings/` (`spec.md`, `plan.md`, `tasks.md`). Todo en español
con el usuario. El usuario abre los hilos nuevos; avisar y dejar esto al día hacia los ~200 000 tokens.

## Estado de git
- Se trabaja en **`main`** (GitHub al día). Regla: `git status` + `git pull` al empezar en cualquier PC; commit y push
  al acabar cada tarea.
- **Otro PC:** `git fetch`, `git switch main`, `git pull`; y **no instalar desde allí** hasta copiar la clave (abajo).

## App en el S22
- **BUILD 213** instalada desde este PC (sin desinstalar), tests **673/673**. Lleva todo lo de abajo.
- **T-02e validada** (zona Reposo, BUILD 211). **T-04b validada** con la prueba corta (BUILD 213): vuelta automática
  puesta en Apagada con la ruta en marcha → «📏 Vuelta automática en 81s: apagada (A pie)»; al Detener, sin tramo AUTO.
  Falta ver en la salida en bici las vueltas de 2 / 5 km y el aviso del km con el intervalo.
- Lo que llevaba la BUILD 211 (para recordar qué falta probar):
  1. 007 R6.1: texto del hueco del sensor del color de su recuadro (azul BLE, verde ANT+).
  2. **012 T-02d:** criterio de vueltas **«Auto»** (a pie Velocidad, en bici Pulso; sin FC máx ni fecha de nacimiento
     en el Perfil, en bici Velocidad). Por defecto para quien no tenga nada guardado; **el usuario debe elegirlo una
     vez** en la hoja o en Ajustes (su criterio guardado se conserva). +3 tests.
  3. **012 T-04:** Deporte y Vueltas cambiados con la ruta en marcha se aplican en el tic siguiente (el tramo en
     curso se cierra como vuelta si dura ≥ 5 s); deporte guardado = el de más tiempo. +9 tests.
     **Validada en parte en la BUILD 211** (compilada en el otro PC, 19:11, sin desinstalar): ruta `25f09889`,
     cambio de sensibilidad en marcha a los 36 s, paso a Bici por cadencia a los 258 s con «Bici · Auto: Pulso», deporte
     guardado A pie (257 s vs 15 s), sin cierres. Falta un cambio de zona real (pulso > 130) y el total de tests.
  4. **012 T-02e:** zona **Reposo** («Rep», < 60 % de la FC máx; con 185 y FC en reposo 60 → 60–110) por debajo de R0,
     que pasa a 60–70 % (111–129). Vibración larga al entrar. +2 tests → **total esperado 662**.
- Observación de la prueba (para la T-05): al pasar Auto a Bici se descarta el tramo a pie sin vuelta (011 RF-9.3) y la
  vuelta de bici empieza en 0 s; proponer cerrarlo como vuelta, igual que los cambios de ajuste.
- Compila e instala el usuario (Clave 5): sincronizar Gradle, Ctrl+F9, Mayús+F10, sin desinstalar nunca.
- Si falla la compilación: el agente lee el error y lo arregla (no se pudo compilar al escribirlo).

## Prueba pendiente: salida en bici (cierra T-02c, T-02d y T-04; repasa T-04b)
- Vueltas → **Auto**; Deporte → **Auto**. Empezar andando, luego bici (cadenciómetro C1 y pulsómetro HR1).
- En marcha, desde el engranaje: cambiar la sensibilidad; Deporte Bici → Auto.
- Logcat que debe leer el agente: «Vueltas por actividad: A pie · Auto: Velocidad», al pasar a bici «Bici · Auto:
  Pulso · … (FC ref. 185)», «Cambio confirmado a R…» (T-02c), «Vueltas por actividad cambiadas en Ns», «Tramo de
  actividad cerrado en Ns por cambio de ajustes», «Deporte: pasa a … (ajuste)», «Deporte guardado: … (a pie N s,
  bici N s)».

## Pendiente de la 012 (por orden; Clave 4: una cada vez y con permiso del usuario)
1. Salida en bici con pulso > 130 («Cambio confirmado a R…»): cierra T-02c, T-02d y T-04.
2. En esa misma salida: poner Bici en 2 km (o 5 km) y ver «⚡ AUTO-LAP» solo en esos km y el aviso «KM 2».
3. **T-05** Auto abierto (vuelta de Bici a A pie): port con las rutas reales para W y P.

## Propuestas (borradores escritos, sin aprobar; Clave 2)
- **Spec 017 · copia automática** (`specs/017-auto-backup/spec.md`): tras cada sesión, copia de la base en
  Documentos/TabataTrainer/Copias (sobrevive a desinstalar); en Ajustes, «Importar copia…» que junta sin duplicar.
  Dos preguntas al usuario al final del archivo.
- **Spec 018 · detección de vehículo** (`specs/018-vehicle-detection/spec.md`): con Auto, coche → pausa automática
  con «No, sigo» y reanudación sola. Va después de la T-05. Dos preguntas al usuario.
- Clave de firma compartida en el repo (`signingConfigs`): necesita spec; de momento basta copiar el keystore.

## Claves de firma (causa de la pérdida de datos)
- Este PC firma con `5d2f6c10…` (la del S22); el otro PC con `583a55c0…`. Instalar con la otra obliga a desinstalar y
  borra todo (pasó el 2026-12-06 a las 11:44).
- **Falta (usuario):** copiar `C:\Users\Apo\.android\debug.keystore` de este PC al otro (renombrando antes la de allí).

## Datos
- Copias de la base (ignoradas por git) en `backup_db_*`; la buena es `backup_db_20261206_unida_27rutas/`.
- La ruta de la mañana del 2026-12-06 (~8:30) se perdió; solo podría estar en el otro PC (`backup_db_20261206*`
  anterior a las 11:44).
