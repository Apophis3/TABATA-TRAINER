# Tasks 012 — Ajustes, Perfil y cambios con la ruta en marcha

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4): cada una termina con los tests del usuario en verde (el agente lee el total del XML) antes de la
siguiente. Aprobadas spec y plan por el usuario el 2026-12-06. Último total antes de empezar: **598**.

- [x] T-01 **Perfil y zonas (sin pantalla)** — hecha 2026-12-06, 616/616. (plan §1; R1, R2, D6, D7). `UserProfile`, `ProfileRules`,
  `ProfileSettings`, `HrZones`, `HrMaxSuggestions`, consulta en `SessionDao`. Tests: `UserProfileTest`,
  `ProfileRulesTest`, `HrZonesTest`, `HrMaxSuggestionsTest`. Usuario: solo los tests.
- [x] T-02 **Pantalla Ajustes** — validada en pantalla 2026-12-06 (FC máx 185); tests pendientes (622 esperados). (plan §2; R3, R5, RF-1.2 a RF-1.4, R2 en pantalla). `SettingsScreen`,
  `SettingsViewModel`, `RideSettingsPanel`, ruta `settings` en `NavGraph`, Home «Ajustes». Usuario: tests, instalar,
  poner peso, altura, nacimiento y FC de R3+ = 176; capturas de Perfil y Zonas (R0 < 123 … R4 ≥ 177).
  La «Vuelta automática» (RF-5.4) llega con la T-04 (plan §2). Test nuevo: `ProfileInputTest`.
  **Cambio tras la 1.ª prueba (2026-12-06):** zonas desde la FC máx (o la edad), sin campo FC de R3+; apartados
  plegables (spec D7, RF-1.2, RF-2.1, RF-2.2, RF-3.1). Tests nuevos en `HrZonesTest` (+3).
- [ ] T-02b **Vueltas: un solo criterio** (plan §2 bis; RF-5.2, RF-5.3; pedido y aprobado por el usuario el 2026-12-06).
  Apagado / Velocidad / Cadencia + sensibilidad, para a pie y bici, en Ajustes y en la pastilla de PREPARADO.
  Tests: `LapCriterionTest`, `ActivityLapSetupTest`. Usuario: tests, instalar (sin desinstalar), elegir criterio y
  hacer una ruta corta andando; el agente lee en el Logcat «Vueltas por actividad: A pie · …».
  **Código hecho 2026-12-06** (sin compilar): `LapCriterion`, `GaitClassifier.bySpeedOnly`, `ActivityLapSetup.of` nuevo,
  claves `criterion` / `sensitivity` con migración. Tests: `LapCriterionTest` +5, `GaitSegmenterTest` +1,
  `ActivityLapSetupTest` reescrito (6 → 6). Total esperado **628** (622 de la T-02, aún sin confirmar, + 6).
- [ ] T-02c **Vueltas por Pulso** (plan §2 ter; núcleo de la 013 con la FC máx). Lo que más interesa al usuario.
  **Código hecho 2026-12-06 en la unión** con el trabajo del 2026-12-04 (ver `specs/013-hr-zone-laps/tasks.md`,
  «Unión»): `LapCriterion.PULSE`, `PulseZones` con las zonas del Perfil, migración de «Zonas». Sin compilar.
  Total esperado de la unión: **648** (628 de esta rama + 18 del 2026-12-04 + 2 nuevos).
  **Tests 648/648 en verde** (XML 2026-12-06 18:07; cubre también los de la T-02 y la T-02b). BUILD 203 en el S22.
  Falta solo la prueba en el móvil (sirve también de prueba de campo de la T-02b: el criterio único).
  Usuario: tests, instalar sin desinstalar, «Vueltas» → Pulso (ver las seis zonas con FC máx 185) y ruta corta.
- [ ] T-02d **Criterio «Auto»: a pie Velocidad, en bici Pulso** (plan §2 quater; RF-5.2 bis; pedido por el usuario
  el 2026-12-06 por la noche). **Código hecho 2026-12-06** (sin compilar, va en la BUILD 210 con la 007 R6.1):
  `LapCriterion.AUTO` (por defecto) y `resolve`, `ActivityLapSetup.of`, textos de la ventana y de Ajustes. Servicio
  sin cambios. Tests: `LapCriterionTest` +1, `ActivityLapSetupTest` +2 → total esperado **651**.
  Usuario: tests, instalar sin desinstalar, en «Vueltas» elegir **Auto** (lo guardado antes se conserva) y Deporte
  Auto; ruta que empiece andando y siga en bici. El agente lee en el Logcat «A pie · Auto: Velocidad» al inicio y
  «Bici · Auto: Pulso» al pasar a bici. Sirve también de prueba en ruta de la T-02c.
- [x] T-02e **Zona «Reposo»** — validada 2026-12-06 (BUILD 211, tests **662/662**; el usuario confirma que la zona
  Reposo funciona) (spec D7 bis; 013 RF-4.2; pedida por el usuario el 2026-12-06 por la noche).
  **Código hecho** (sin compilar): `HrZone.REST` y fracción 0,60 en `HrZones` (con FC en reposo de suelo),
  `GaitKind.REST`, `PulseZones` (7 zonas, `rank` R0 = 1 … R4 = 6, Reposo = 0), vibración larga en el servicio,
  color en Ajustes, «Rep» en la tarjeta y las vueltas. Tests: `HrZonesTest` y `PulseZonesTest` cambiados y +2 →
  total esperado **662** (660 + 2). Usuario: tests, instalar, mirar Ajustes → Zonas (Reposo «60–110» si hay FC en
  reposo; si no, «< 111») y, en una ruta por Pulso, que parado salga «Rep» con una vibración larga.
- [x] T-03 **Engranaje y hoja en Ruta Libre** — validada 2026-12-06 (BUILD 209, 648/648) (plan §3; R4). Usuario: con una ruta en marcha, abrir el engranaje,
  Dispositivos, «Perfil y zonas» y volver: el cronómetro sigue y la ruta no se corta (Logcat sin «Ruta iniciada»
  nuevo).
  **Código hecho 2026-12-06** (sin compilar; la T-02c sigue pendiente de su prueba en el móvil, el usuario no puede
  salir hoy y pidió seguir): `RideSettingsSheet` (nuevo), engranaje en `PageIndicatorBar`, `onOpenSettings` en
  `FreeRideScreen` y `NavGraph` (`launchSingleTop`), `FreeRideService.onStartCommand` repone la última notificación
  (análisis de impacto en plan §3). Sin tests nuevos: total esperado **648**. Lo cambiado en la hoja con la ruta en
  marcha se aplica en la siguiente ruta hasta la T-04.
  **1.ª prueba (BUILD 207, 18:30–18:32, Logcat):** un solo «Ruta iniciada» (`2ab3b167`, 55 s), hoja abierta dos
  veces, Dispositivos desde la hoja + Reconectar, vuelta manual, Detener: 3 vueltas guardadas, sin cierres. **Falta:**
  «Perfil y zonas» y volver (no hubo otro arranque del servicio: no se hizo), lo mismo en pausa, horizontal y
  `./gradlew test` (no había XML). Arreglado tras la prueba: «Reconectar» en marcha ya no pone «Pulsa iniciar» en la
  notificación (plan §3). **Tests 648/648** (XML 2026-12-06 18:36, con ese arreglo).
  **2.ª prueba (BUILD 209, 18:38–18:43):** el usuario lo da todo por bueno (engranaje en vertical y horizontal, hoja,
  Dispositivos, «Perfil y zonas» y volver, en marcha y en pausa; captura con «PAUSADO» y el engranaje). Logcat: un solo
  «Ruta iniciada» (`af915764`), pausa a las 18:39:52 que se mantiene hasta Detener (18:43:36, 2 vueltas guardadas),
  Reconectar en pausa (18:42:04) sin tocar la notificación, sin cierres. (Auto pasó a Bici a los 13 s por 35–39 rpm
  en C1: correcto, 011 RF-1.3.)
- [ ] T-04 **Cambios en marcha** (plan §4; R6). **Partida en dos (2026-12-06, noche)** para no juntar en una BUILD sin
  compilar el servicio y la vuelta automática: T-04 = Deporte y Vueltas en marcha; **T-04b** = vuelta automática por
  distancia (RF-5.4).
  **Código hecho 2026-12-06 por la noche** (sin compilar; el usuario pidió seguir trabajando mientras iba al otro PC):
  `ActivityLapReconfig` + `RideLiveSettings` (nuevos), `SportTime` (nuevo), `RideSportDetector.setMode`,
  `FreeRideService` (`watchLiveSettings` / `stopWatchingLiveSettings` / `applyPendingSettings` /
  `reconfigureActivityLaps`; deporte guardado = el de más tiempo). Tests nuevos: `ActivityLapReconfigTest` (4),
  `SportTimeTest` (3), `RideSportDetectorTest` +2 → total esperado **660** (651 de la T-02d + 9).
  Usuario: tests, instalar sin desinstalar; ruta corta con la hoja del engranaje: cambiar sensibilidad, criterio
  (p. ej. Velocidad → Cadencia) y Deporte (Auto → Bici → Auto). El agente lee en el Logcat «Vueltas por actividad
  cambiadas en Ns», «Tramo de actividad cerrado en Ns por cambio de ajustes», «Deporte: pasa a … en Ns (ajuste)» y
  «Deporte guardado: … (a pie N s, bici N s)», y en la base el `sport` de la sesión.
- [x] T-04b **Vuelta automática por distancia** (plan §4; RF-5.4). `AutoLapTracker` con intervalo, ajustes
  `footAutoLapKm` / `bikeAutoLapKm`, fila en `RideSettingsPanel`, aviso del km (`KmAlertGate`) con el intervalo.
  **Código hecho 2026-12-06 por la noche** (sin compilar; aprobado por el usuario en el chat). Spec RF-5.4 ampliada
  (marca ya pasada → la primera por delante; Apagada = sin aviso del km ni tramo final AUTO) y plan §4 «T-04b».
  `AutoLapDistance` (nuevo), `AutoLapTracker(intervalKm)` con `setInterval`, claves `foot_auto_lap` / `bike_auto_lap`
  en `ActivityLapSettings`, `RideLiveSettings` +2 campos, `FreeRideService` (`updateAutoLapDistance` en el tic,
  `applyAutoLapDistance` en el GPS, `closePartialLaps`), «Vuelta automática» en `RideSettingsPanel`.
  Tests: `AutoLapTrackerTest` +8, `AutoLapDistanceTest` (3) → **673/673 en verde** (XML 2026-12-06 19:58).
  Usuario: tests, instalar sin desinstalar; en Ajustes → Ruta Libre ver «Vuelta automática» (A pie 1 km y Bici 1 km por
  defecto). Ruta: poner A pie en 2 km antes de Iniciar o en marcha desde el engranaje. El agente lee en el Logcat
  «📏 Vuelta automática: A pie cada 2 km · …», «📏 Vuelta automática cada 2 km desde el km N: siguiente en el km M» y
  «⚡ AUTO-LAP» solo en km pares, con el aviso «KM 2».
  Prueba corta (sin distancia): A pie → Apagada, andar 1–2 min y Detener → Logcat «📏 Vuelta automática: A pie
  apagada …» y sin «🏁 Tramo final AUTO». Los 2 / 5 km, en la salida en bici pendiente de la T-02c / T-02d / T-04.
  **Validada 2026-12-06 (BUILD 213, 20:00–20:02, prueba corta):** salida «A pie cada 1 km · Bici cada 1 km»; puesta en
  Apagada **con la ruta en marcha** → «📏 Vuelta automática en 81s: apagada (A pie)» y «… apagada (última en el km 0)»;
  al Detener solo «Tramo final ACTIVIDAD 1 WALK: 0–94s, 10 m», **sin tramo AUTO**; sin cierres. Quedan por ver en la
  salida en bici las vueltas de 2 / 5 km y el aviso del km con el intervalo.
- [ ] T-05 **Auto abierto** (plan §5; R7). Port con la ruta del 2026-12-06 → W y P; `RideSportDetector`. Tests.
  Usuario: salida con Auto que mezcle bici y andar.
  **Port hecho 2026-12-07** (`herramientas/auto_back_port.py`, 13 rutas): **W = 30, P = 20**, sin pasos falsos a A pie
  en paradas de bici y vuelta a A pie en el rato andando de `ac910cf9` (plan §5).
  **Código hecho 2026-12-07** (sin compilar): `RideSportDetector` (vuelta a A pie), `FreeRideService.updateSport()`
  (pasos/min y cierre del tramo de bici). Tests: `RideSportDetectorTest` +7 → **680/680 en verde** (XML 2026-12-07
  10:47).
  Usuario: tests, instalar desde este PC sin desinstalar; en una salida con Deporte Auto, bajarse y andar ≥ 30 s. El
  agente lee en el Logcat «🚶 Deporte: pasa a A pie en Ns (pasos sin pedalear, RF-7.2)» y «Tramo de actividad cerrado
  en Ns por paso a A pie»; y que en paradas de semáforo no salga.
