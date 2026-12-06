# Traspaso Spec 011 — T-11 programada (página 1 sin «Vel. media»); T-06 a falta del paseo (2026-12-04)

## Spec 011 CERRADA (2026-12-06)
- El usuario da por aceptadas sin más prueba T-06, T-07, T-09, T-09 bis, T-10 y T-11 (`tasks.md`). No queda código
  pendiente. Lo de abajo es historia. **Siguiente: Spec 012** (`specs/012-settings/`).

## Estado al cerrar el hilo (leer primero)
- **Resumen para el hilo siguiente (2026-12-04, ~11:30):**
  - Código: último commit con código `30b77f8` (T-11). **APK instalada BUILD 190 = T-11 incluida; 598/598.** No hay
    código nuevo después: no hace falta recompilar.
  - Pendiente del usuario (sale en bici el 04/12 a mediodía): prueba de la T-11 (4 puntos en `tasks.md`),
    vibraciones y avisos de la T-09, y el paseo con la parada de 1 min de la T-06. **No empezar la T-10 sin permiso.**
  - **Spec 013 «Vueltas por zonas de pulso»** (`specs/013-hr-zone-laps/`): **borrador, sin código**; no está en la
    app. Zonas de Pallarés (R0–R3+) por % de la **FC de R3+ = 176** (laboratorio del usuario) y **R4 por encima**
    (≥ 177, convenio de la app pedido por el usuario). Pendiente: que apruebe los límites (spec D1) y la pregunta 3
    (sin «Parado» en Zonas). Empieza tras cerrar la 011 y la 012.
  - El usuario quiere abrir hilo nuevo hacia los 200.000 tokens: este se cerró por encima.
- **T-11 programada (2026-12-04): tests 598/598 (XML de las 10:52 UTC), APK BUILD 190 instalada a las 10:51; falta
  la prueba en el móvil.** Commiteada sin probar (el usuario deja las pruebas para más tarde): commit «Spec 011
  T-11: página 1 sin Vel. media y PREPARADO con el deporte de la siguiente ruta (598/598, pendiente de prueba)». Pedida por el usuario tras la queja de abajo
  (spec D19, D20, RF-3.1, RF-3.5, RF-3.6 y RF-3.8 nuevos o cambiados, RF-1.5 aclarado; plan §5 quater; `tasks.md`
  T-11, que va antes de la T-10):
  - Página 1: nunca «Vel. media». En bici sin cadenciómetro conectado, el **Ritmo**; **a pie, siempre el Ritmo**
    (aunque un cadenciómetro emita: el usuario lo pidió así, «yendo a pie o corriendo quiero ver siempre el Ritmo y
    la franja de pasos») y la franja de pasos siempre, también con 0 pasos.
  - «PREPARADO» (al abrir o tras Detener): la página 1 sale con el deporte de la siguiente ruta según la pastilla
    «Deporte» (Auto / A pie → a pie; Bici → bici). Tras una ruta en bici, la franja sale «0 · -- · --» (sin los pasos
    del podómetro pedaleando). Las páginas 3 y 4 siguen con el deporte de la ruta terminada.
  - Hecho en la pantalla, **sin tocar el servicio** (análisis de impacto en el plan §5 quater: cambiar
    `_stats.sport` al Detener cambiaría las páginas 3 y 4 y arriesga guardar mal el deporte).
  - Archivos: `CadenceDisplayPolicy.kt` (fuera `AVG_SPEED` y `avgSpeedSlot`), `RideSport.kt`
    (`RideSportMode.startSport`), `RideSportDetector.kt` (lo usa), `MetricsPageLayout.kt` (nuevo),
    `FreeRideScreen.kt` (página 1 vertical y horizontal, `rememberMetricsPageSport`, `StepsStrip`, Log «Ruta: página
    1 con disposición …»); tests `CadenceDisplayPolicyTest` (3 cambiados, mismo número) y `MetricsPageLayoutTest`
    (nuevo, 6). **Total esperado: 598** (592 + 6).
  - Siguiente (usuario, cuando pueda): prueba de la T-11 (`tasks.md`, 4 puntos), confirmar vibraciones y avisos de
    la T-09 y el paseo con la parada de 1 min de la T-06. Los commits siguen sin `specs/012-settings/`,
    `capturas-011/`, `gradle/gradle-daemon-jvm.properties` ni `ver test.txt`. **No empezar la T-10 sin permiso.**
- **Queja del usuario tras el commit `02cacfc` (2026-12-04), revisada; sin cambiar código:** «en la primera pantalla
  me sale la velocidad media en vez del ritmo, y ya no salen los pasos ni la zancada».
  - **A pie no se ha quitado nada:** la página 1 (Métricas) sigue con Velocidad, Distancia, pulso, el hueco
    «Cadencia / Ritmo» con el **Ritmo** (min/km) y la franja **Pasos · Pasos/min · Zancada** (si hay pasos). `git diff
    3b35eb7 HEAD` de `FreeRideScreen.kt`: a pie, lo mismo que antes de la 011. Prueba: el paseo `e64f8236` (03/12
    18:43, A pie, 424 pasos, zancada 0,92 m); el usuario tiene captura con 10:32 /km, 367 pasos, 132 ppm y 0,96 m.
  - **En bici (Auto → Bici o Bici fija) se cambió a propósito**, en la T-04 (`d99ca6a`, 03/12 18:14):
    - página 1: el hueco enseña la cadencia en rpm; **sin cadenciómetro conectado, «Vel. media»** de la ruta (D8,
      RF-3.1). Se oculta la franja de pasos (RF-3.4).
    - página 3 (Vueltas): «Ritmo vuelta» → «Vel. media vuelta» y «Pasos» → «Vel. máx vuelta» (RF-3.2); la franja
      «Última vuelta» pasa a Vel. media y Cadencia (RF-3.3). Tabla (página 4) igual (RF-3.3).
  - Desde el 03/12 casi todas las sesiones son de bici (spinning y la de carretera); la última a pie es `e64f8236`.
    Por eso el usuario solo ha visto la versión de bici.
  - Otra trampa (spec 007, T-05, ya antigua): a pie, si un cadenciómetro emite (p. ej. los de la spinning por ANT+ con
    el pincho puesto), el hueco enseña rpm en lugar del Ritmo.
  - **Causa real (Logcat del S22, 2026-12-04):** tras Detener la spinning (10:15) la pantalla se queda en
    «PREPARADO» con los datos y el deporte de esa ruta (`stopRide` no toca `sport`; `resetToIdle` solo lo llama
    Tabata), o sea **Bici**. Con los cadenciómetros ya dormidos (sin conectar), la página 1 enseña «Vel. media» y sin
    franja de pasos (captura de las 10:28 en horizontal: «PREPARADO 08:24»). No hubo ninguna ruta a pie mal detectada.
    Al matar la app y abrirla, ruta `a5464afd` (10:41:21–10:41:43): «Deporte: Auto (empieza A pie)», «Cambio
    confirmado a WALK en 9 s», pasos bien (el usuario lo ve). `startRide` ya pone el deporte de salida (Auto → A pie).
  - **Lo que pide el usuario para el siguiente hilo:** en la página 1 nunca «Vel. media»: **o cadencia o Ritmo**; a
    pie, Ritmo y la franja Pasos · Pasos/min · Zancada. Propuesta del agente (decide la interfaz): quitar D8, de modo
    que en bici sin cadenciómetro el hueco enseñe el Ritmo, como a pie; y que la pantalla «PREPARADO» tras Detener
    no se quede con la disposición de bici: la página 1 debe salir como empezará la siguiente ruta (Auto o A pie → A
    pie; Bici fija → bici). Hay que decidir si se hace en la pantalla o en el servicio (análisis de impacto, Clave 3) y
    sin cambiar las páginas 3 y 4 de la ruta ya terminada. Antes, spec (D8, RF-3.1, regla nueva) y plan; tarea nueva
    en `tasks.md`. Las páginas 3 y 4 en bici no se tocan salvo que el usuario lo pida.
- **Prueba de la T-09 + T-09 bis (2026-12-04 10:06–10:15, spinning `c7344122`, BUILD 187, 592/592):** detalle en
  `tasks.md` (T-09 bis). Dos bicis por ANT+ una vez cerrada Tabata v7. Las 6 vueltas por actividad en vivo y las 6
  filas de «Tramos en bici» (Cadencia · Normal) son **iguales al port**; en Velocidad sin GPS, «Sin GPS: usa
  Cadencia». M1 = 52,4 rpm (T-09 bis bien). Falta solo que el usuario confirme vibraciones y avisos.
  - T-07 comprobada: página 3 con 8 casillas en vertical y en horizontal. T-06: franja «Última vuelta» comprobada;
    **solo falta el paseo con la parada de 1 min** (GPS, en la calle).
  - **T-09 ter descartada** (pedida y luego descartada por el usuario): elegir el hueco con más segundos pedaleando.
    Con el Logcat («Valor recibido» por hueco) las dos bicis pedalearon a la vez; M4 = 2,3 rpm es la media real de C1
    y la regla nueva solo pasaba M2 a C2, mezclando ciclistas. Script de la simulación: `slots.py` en el scratchpad
    (no se guarda). La pregunta de fondo sigue sin decidir: la media cuenta los ceros.
  - Anotado: las vueltas Parado guardan `cadenceSource` PEDOMETER y cadencia vacía (no molesta en pantalla).
  - **Idea del usuario (2026-12-04), fuera de la 011:** vueltas por actividad por **zonas de pulso**, en bici y a pie.
    Ya estaba fuera por D4 y en el borrador de la 012 (D5: el perfil con FC máx entra con las vueltas por zonas).
    Encaja en el motor común (`GaitSegmenter` con un clasificador por pulso); necesita FC máx o zonas y tener en
    cuenta el retraso del pulso. Spec propia, después de la 012. **Borrador escrito el 2026-12-04 en
    `specs/013-hr-zone-laps/`** (spec, plan, tasks; pendiente de aprobación y de tres preguntas al usuario). Sin
    commit: se commitea aparte de la 011, cuando el usuario lo diga.
  - Siguiente: commit (sin `specs/012-settings/`, `capturas-011/`, `gradle/gradle-daemon-jvm.properties` ni
    `ver test.txt`). Quedan la T-06 (paseo) y la T-10. **No empezar la T-10 sin permiso.**

## Estado anterior (2026-12-04, 09:40)
- **T-09 programada; `./gradlew test` = 589/589 (XML de las 09:01, 21 nuevos). Falta la prueba en la spinning.** Sin commit. Archivos:
  spec (D16, D17, RF-7.5, RF-9.3 / RF-9.4 aclarados, RF-1.7), plan §8 bis, tasks, este traspaso;
  `ActivityLapSettings`, `ActivityLapSetup.kt` (nuevo, con `ActivityLapChip`), `BikeCardFormatter.kt` (nuevo),
  `GaitSeriesBuilder`, `GaitSummary`, `ActivityLapToggle.kt` (ViewModel), `ActivityLapDialog.kt` (nuevo),
  `RideSettingsRow`, `SessionDetailScreen` (ViewModel y `BikeSegmentsCard`), `FreeRideService`; tests nuevos
  `ActivityLapSetupTest`, `BikeCardFormatterTest` y añadidos en `LapRowFormatterTest`, `LapExportTest`,
  `GaitSeriesBuilderTest`. Diseño de la ventana decidido por el agente (D16).
- **RF-2.4 comprobado** con la spinning `d43a0072` en C2 (ver `tasks.md`, T-06). El usuario no sabía fijar el hueco:
  es «Dispositivos» (tocar la barra de sensores) → tarjeta del aparato → «Hueco fijo» Auto / C1 / C2. Ahora
  «XOSS_C6277_SPINNING SERGIO» está fijo en **C2**; los otros dos cadenciómetros, en Auto.
- Siguiente (usuario): `./gradlew test` solo, el agente lee el total del XML; luego instalar y probar la T-09 en la
  spinning (`tasks.md`). La T-06 / T-07 siguen pendientes de lo que dice `tasks.md`. **No empezar la T-10 sin permiso.**
- **Primera prueba con BUILD 185 (2026-12-04 09:11–09:25, sesión `4e52f7fe`, 14:08, Bici, sin GPS), dos spinning a la
  vez y Tabata v7 (`com.apo.tabata7`, otra app del usuario) abierta con el pincho ANT+ USB:**
  - La T-09 no se probó: el criterio de bici estaba en Apagado (no hay clave `bike_mode`; a pie, Nerviosa). Ninguna
    vuelta por actividad, como debe ser.
  - **Solo un cadenciómetro en la app.** El pincho ANT+ lo tenía Tabata v7: Android la abrió al enchufarlo (09:10:33,
    `USB_DEVICE_ATTACHED`) y nuestra app recibió `ADAPTER_NOT_DETECTED`. Solo una app puede usar el pincho. Por BLE,
    «CAD-BLE0640493_SPINNING 2» (F8:EA:57:14:84:DE) se conectaba, mandaba un «0 rpm» y luego nada (reconexión cada
    30 s); Tabata v7 también estaba conectada a él por BLE y no recibió ninguna notificación. Por ANT+ (número 50669 =
    640493 & 0xFFFF) sí mandaba: Tabata v7 vio 656 vueltas de biela. C2 (XOSS C6277, fijo) bien: 746 de 841 lecturas
    por segundo con cadencia (28–89 rpm, media 64).
  - **Fallo nuestro que destapa:** la media de cadencia de la sesión se guardó en **0,0** y las vueltas manuales M1 /
    M2 sin cadencia. `DualSlotSamples.primarySlot()` elige C1 si tiene alguna lectura, y C1 solo tuvo los «0 rpm» de
    cada reconexión, así que se perdió la de C2. Relacionado con lo anotado de «la media cuenta los ceros».
    **Arreglado (T-09 bis, D18, RF-2.5, plan §8 ter):** `primarySlot()` elige el primer hueco con alguna lectura
    > 0; 3 tests nuevos en `DualSlotSamplesTest`: `./gradlew test` = **592/592** (XML de las 09:36). Falta la prueba. Con el Logcat de esa sesión
    (desde 09:14:52): C1 20 lecturas, todas 0; C2 598 (505 > 0), media 56,1 y máx 89: antes se guardaba 0,0, ahora
    se guardaría 56,1. La media sigue contando los ceros (sin decidir).

## Estado anterior (2026-12-04, mañana)
- **Todo commiteado en `main`** (commit «Spec 011 T-08: clasificadores de bici y motor común (568/568)», sobre
  `cd7dac8`): `BikeClassifier.kt`, `BikeLapMode.kt`, `GaitSegmenter.kt` (`GaitKind` con `RIDE` / `INTERVAL` /
  `RECOVERY`, `GaitSample.bikeCadence`, clasificador como parámetro), `ActivityLapTracker.kt`, `GaitCardFormatter.kt`,
  `GaitSummary.kt`, una línea de `FreeRideService.announceActivity` (sin vibración en bici hasta la T-09),
  `BikeClassifierTest.kt`, `ActivityLapTrackerTest.kt`, `herramientas/bike_port.py`, la spec 011 (RF-7.2 / RF-7.3
  aclarados, RF-7.4 con el port, plan §7 / §8, tasks, este traspaso) y `version.properties` (BUILD 183).
  **Fuera del commit, a propósito:** `capturas-011/`, `gradle/gradle-daemon-jvm.properties`, `ver test.txt` y
  `specs/012-settings/` (borrador de la Spec 012 «Ajustes», creado fuera de este hilo; empieza cuando la 011 esté
  cerrada; no tocarlo sin que el usuario lo diga).
- **Tests:** `./gradlew test` = **568/568** (XML de las 08:30). Con T-06 + T-07 dio 552/552 (08:08).
- **T-08 validada** (2026-12-04, por los tests; el usuario la mandó empezar antes de la prueba de la T-06 / T-07).
  Umbrales del port: se quedan 5 / 3 km/h y 75 / 70 rpm (RF-7.4).
- **APK instalada: BUILD 183 = T-06 + T-07, sin la T-08.** Para la prueba de la T-06 / T-07 vale tal cual: la T-08 no
  cambia nada en pantalla (aún no hay tracker de bici). Si se recompila, también vale.
- **Salida en bici del usuario 2026-12-04 07:30** (`ac910cf9`, 29:38, 1,10 km, Auto → `BIKE`, con una APK anterior a
  la 183; el Logcat del S22 empieza a las 08:02 y no la tiene): 606 puntos GPS, 1694 lecturas, cadencia por segundo
  en 268. **Paradas (RF-5.1):** 26 huecos de 12–140 s, todos a 0–3,1 m con lecturas en el 85–100 % → parado; la serie
  pasa de 13:28 a 29:51. **bike_port, Velocidad · Normal:** Rodando / Parado con la parada larga 4:15–19:51, otra
  20:36–25:21 y dos cortas (3:11–3:27 y 26:21–26:34). Cadencia: nunca pasó de 68 rpm → Recuperación / Parado.
  **Cadenciómetro en C1** (respuesta del usuario, 2026-12-04: solo se detectó y usó uno, y sin hueco fijo entra en
  el primero libre): **no prueba RF-2.4**. Para probarlo hay que **fijar** el cadenciómetro en C2 desde
  «Dispositivos»; si no, con uno solo vuelve a entrar en C1.
- Anotado, no es de la 011: la cadencia media guardada de la sesión cuenta los ceros (4,0 rpm en `ac910cf9`; 25 en
  `59d01f48`, donde la media de las lecturas > 0 es 51); igual en las vueltas manuales. El usuario no ha decidido.
- Copias de la base en modo lectura: se rehacen en cada hilo, en el scratchpad (`adb exec-out run-as
  com.tuapp.tabatatrainer cat databases/tabata_trainer_db`, y `-wal` y `-shm`).
- **No empezar la T-09 sin permiso del usuario.**

### Siguiente paso: lo hace el usuario (el agente no compila ni instala, Clave 5)
1. (Hecho: 568/568.) Si se vuelve a compilar, `./gradlew test` **solo** antes, y el agente lee el total de
   `app/build/test-results/testDebugUnitTest/TEST-*.xml`: debe dar **568**, sin fallos.
2. Con la APK instalada (BUILD 183 o una nueva), salir con la **ubicación activada** y «Deporte» en **Auto**:
   - **Paseo** con **una parada de 1 min o más quieto** (sin pedalear ningún cadenciómetro).
   - **Vuelta corta en bici** con el cadenciómetro de la bici de carretera **fijado en C2** desde «Dispositivos»
     (RF-2.4). Con la ruta en marcha: pulsar **NUEVA VUELTA** y, **antes de Detener**, capturas de la franja
     «Última vuelta» de la página 3 y de la fila M1 de la página 4, y una de la página 3 **en horizontal**.
   - T-07: con un solo pulsómetro, la página 3 en vertical y en horizontal debe tener **8 casillas, sin HR2**, y el
     Logcat la línea «Ruta: casilla HR2 de la vuelta: no». Si hay una segunda banda a mano: encenderla a mitad de
     ruta, aceptarla en el aviso y ver que sale la casilla HR2.
3. Con el S22 por USB, el agente hace las capturas (`adb exec-out screencap -p`; el usuario navega y escribe «ya»),
   copia la base en modo lectura y comprueba:
   - Bici: las lecturas por segundo **tienen cadencia aunque vaya en C2** (RF-2.4) y las paradas, si hay huecos de
     GPS, con `herramientas/stop_gap_port.py`.
   - Paseo: la parada de 1 min sale como «Parado» en «Tramos andando / corriendo» (captura) y en el port.
   - Detalle de las dos («Bici» / «A pie» en la cabecera) y, al final, el Excel de la bici (hoja «Laps»).
   Con todo bien, el usuario decide si marca la T-06 y la T-07 como validadas. **No empezar la T-08 sin su permiso.**

### Hecho en este hilo (2026-12-03, 19:12–19:35), primera prueba con la APK BUILD 179
- Salidas: paseo `e64f8236-7270-4577-8eb4-d52769f1d1bc` (18:43:23, 3:29, Auto se quedó «A pie», 7 vueltas, ningún
  cadenciómetro emitió) y bici `59d01f48-40b4-4e4f-9f49-c39bd425c435` (18:48:40, 3:20, Auto pasó a Bici a los 8 s,
  «CAD-BLE0381956. eMTB» en **C1**).
- **Capturas del detalle, todo bien** (`capturas-011/`): `t06-actual.png` (página 3 de la bici tras Detener, el
  «antes» de la T-07, con la casilla HR2 vacía «--»), `t06-bici-1-cabecera.png` («Bici» junto a «GPS»; sin zancada ni
  «Tramos andando / corriendo»), `t06-bici-2-vueltas.png` (M1 01:51 · 13,3 km/h · 51 rpm; M2 00:15 · 9,0 · 15; M3
  01:14 · 1,5 · «--», el cadenciómetro calló a las 18:50:39) y `t06-paseo-1-cabecera.png` («A pie», con pasos,
  zancada, «Zancada según velocidad» y tramos). Cumplen RF-4.1, RF-4.2, RF-4.3, RF-4.4 y RF-4.5.
- **Excel** (el usuario pulsa «Excel»; el agente lo copia de `/sdcard/Android/data/com.tuapp.tabatatrainer/files/`):
  bici `FreeRide_20261203_184840.xlsx`, hoja «Laps» con «Vel. Media (km/h)», «Vel. Máx (km/h)» y «Cadencia Media
  (rpm)», sin «Pasos»; 4 filas = M1–M3 + AUTO 1 (200 s, 0,48 km: la «4.ª vuelta», que la tarjeta «Vueltas manuales»
  no enseña). Paseo `…_184323.xlsx`: sigue con «Pasos» y vueltas «Actividad · Andando / Corriendo». (Python no tiene
  `openpyxl`: se lee el .xlsx con `zipfile` + XML.)
- **Base copiada y port** (19:30):
  - Bici: 158 puntos GPS en 3:20, **ningún hueco de más de 10 s**: no hubo parada con el GPS callado que probar.
    Tramos 010 Normal R 0:00–2:10 · S 2:10–3:19 (la M3). Cadencia por segundo en 116 de 200 lecturas, todas > 0
    (15–66 rpm, media 51), de 0:06 a 2:01 (3 s de arrastre tras callar el sensor, caso aceptado de `plan.md` §9) y un
    solo segundo sin ella en medio (1:33). Iba en C1: **no prueba RF-2.4**.
  - Paseo: 2 huecos (en 2:11 de 14,5 s y en 3:15 de 10,5 s), a 0 m y con lecturas al 100 % → **PARADO**; la serie
    pasa de 3:02 a 3:26 (cronómetro 3:29). Ninguna parada de 1 min: la repetición la sigue pidiendo.

### Pendiente de decisión del usuario (no tocar sin su sí)
- Otros sitios donde sale HR2 en vivo (`plan.md` §5 ter: barra de sensores de Ruta, Tabata en vivo; la tarjeta de la
  página 1 ya va bien).
- **D15 propuesta, no aprobada:** a pie (forzado o Auto todavía a pie) no enseñar la cadencia del cadenciómetro en
  vivo: página 1 siempre «Ritmo /km», página 3 «Pasos/min»; se sigue grabando y Auto la sigue usando. Cambiaría la
  R7.2 de la spec 007. Solo importa si un cadenciómetro emite mientras se anda. El usuario no ha contestado.
- «0/0 rondas» sale en la cabecera del detalle de las rutas: viene de antes, no es de la 011; solo anotado.

### Datos fijos
- **Aparatos guardados en el S22** (`shared_prefs/hr_device_registry.xml`, solo BLE: el S22 no detecta adaptador
  ANT+), renombrados por el usuario el 2026-12-03; **ninguno tiene hueco fijo**:
  - Pulsómetro `XOSS_X2P_842983` (BLE:C2:C5:66:12:05:69).
  - Cadenciómetros: «XOSS_C6277_SPINNING SERGIO» (BLE:C8:83:4A:35:B2:44), «CAD-BLE0381956. eMTB»
    (BLE:D2:4B:3A:38:1D:07) y «CAD-BLE0640493_SPINNING 2» (BLE:F8:EA:57:14:84:DE).
  - Para saber cuál es cuál: «Dispositivos», girar la biela de una sola bici y ver qué tarjeta da rpm; o el agente
    lo mira en el Logcat.

## Dónde estamos (antes de la T-06)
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
  La regla RF-6.8 de la 010 sigue apagando las vueltas por actividad al detectar cadenciómetro hasta la T-09.
- Varias bicis (aclarado con el usuario, 2026-12-03): el usuario sale con el mismo pulsómetro en la de montaña, la
  de carretera o una de las spinning, cada una con su cadenciómetro, y cada aparato llega por ANT+ y por BLE. No hay
  ningún vínculo pulsómetro ↔ cadenciómetro: son registros separados (spec 007). Un cadenciómetro nuevo pide
  permiso una vez (aviso de aparato nuevo, R11) y, aceptado, queda guardado y entra solo en el primer hueco libre
  (C1, salvo hueco preferido). Auto (RF-1.3) y RF-2.4 valen con cualquiera, en C1 o en C2.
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
  ≥ 80 % de sus segundos; cadencia de partida 75 / 70 rpm (la fija el port antes de la T-08); tabla de vueltas del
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
