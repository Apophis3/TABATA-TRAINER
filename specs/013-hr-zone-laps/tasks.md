# Tasks 013 — Vueltas por zonas de pulso

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4). **No se empieza hasta que estén cerradas la 011 y la 012** y el usuario apruebe `spec.md` y `plan.md`
(con las respuestas a sus tres preguntas).

**Aviso 2026-12-06 (012 D7):** el usuario pide las zonas desde su **FC máx** (guardada 185), no desde la FC de R3+ (176). Repasar D1, D7 y R4 de esta spec antes de la T-01.

**Unión del 2026-12-06 (rama `union-dia4-ajustes`):** el adelanto de abajo estaba en el PC de casa sin commit ni push
(rescatado en la rama `rescate-dia4`); el otro PC rehízo la 012 sin él. Se juntan así (pendiente de compilar y probar):
- Las zonas salen **del Perfil de la 012** (FC máx o, sin ella, la edad): `util/laps/PulseZones` toma sus límites de
  `util/profile/HrZones.of` (una sola fuente). `HeartRateSettings` (FC de R3+ en la ventana) **se quita**.
- El criterio «Zonas» pasa a ser **«Pulso»**, cuarta opción del criterio único de la 012 (`LapCriterion.PULSE`, a pie
  y en bici) = la T-02c de la 012. Sin FC máx ni nacimiento en el Perfil, Pulso sale en gris. Elegido, la ventana y
  Ajustes enseñan las seis zonas en lpm.
- Migración: `bike_mode = ZONES` o `foot_criterion = ZONES` (guardados el 2026-12-04) → Pulso.
- Se quedan igual: `HrZoneClassifier` (histéresis 3 lpm), espera al primer pulso, ancla con pulso, avisos «❤️ R…» y
  vibración de 1 a 6 pulsos. Tests: `PulseZonesTest` (antes `HrZonesTest`, +1), `ActivityLapSetupTest` (Pulso, 2),
  `LapCriterionTest` (+1).

- [ ] **Adelanto para la salida del 2026-12-04 (pedido por el usuario, sin port):** T-02 entera y la parte en
  directo de la T-04, con la FC de R3+ en la ventana «Vueltas por actividad» (D9) en lugar de Ajustes (T-03 queda
  para cuando exista la 012). Histéresis de 3 lpm sin medir (D7; la mide la T-01 después).
  - Código: `HrZones.kt` (nuevo: `HrZones`, `HrZoneClassifier`), `HeartRateSettings.kt` (nuevo), `GaitKind` con
    R0–R4, `ActivitySecond.toGaitSample` (HR1 o HR2), `FootLapCriterion` y `BikeLapMode.ZONES`, `ActivityLapSetup`
    (`needsHr`) y `ActivityLapChip`, `ActivityLapSettings` (clave `foot_criterion`), `ActivityLapToggleViewModel`,
    `ActivityLapDialog`, `RideSettingsRow`, `GaitCardFormatter`, `LapRowFormatter` y `FreeRideService` (`startRide`
    lee criterio y FC de R3+; `updateActivityLaps` espera al primer pulso; `announceActivity` con 1–6 pulsos).
    Sin Room, sin `NavGraph.kt`, sin cambios en el ciclo de vida del servicio.
  - Tests: `HrZonesTest` (nuevo, 6), `ActivityLapTrackerTest` (+3), `ActivityLapSetupTest` (+2),
    `BikeClassifierTest` (ciclo con Zonas). **Total esperado: 609** (598 + 11). Leído el 2026-12-04 junto con la
    014: **613/613** (XML de las 12:34 UTC; `HrZonesTest` 6), sin fallos.
  - Usuario: «Vueltas» → criterio en bici **Zonas**, sensibilidad Normal, FC de R3+ **176**; salir y anotar los
    avisos «❤️ R2» y las vibraciones (R0 = 1 pulso … R4 = 6). El agente mira luego el Logcat y la base.
  - Falta: detalle (T-05: «Tiempo en zonas», «Tramos por zonas»), sugerencias de RF-1.2 y el port (T-01).
  - **Salida del 2026-12-04 (`d5de7f7c`, 11:29–12:08, BUILD 192 instalada a las 11:24, «Deporte» en Auto):** el
    Bluetooth estaba apagado al iniciar (de ahí la spec 014). Auto se quedó A pie hasta las 11:57 (vueltas
    WALK / RUN) y al encender el Bluetooth pasó a Bici con Zonas: 9 vueltas R2 / R1 / R0 desde las 11:57:48, con
    avisos «Cambio confirmado a R1 / R0» en el Logcat. Funciona en directo; falta la confirmación del usuario de
    avisos y vibraciones. Tests de esta entrega sin leer (el XML ya no estaba).
  - El Garmin del usuario grabó la misma banda toda la ruta (`documentos/rutas/MontanaArinaga.fit`, 2336 s, FC media
    144, máx 183): donde coinciden, ±1 lpm de media. Tiempo en zonas con 176 (lector FIT mínimo en el scratchpad):
    R0 6:03 (16 %), R1 11:42 (30 %), R2 11:01 (28 %), R3 5:26 (14 %), R3+ 1:44 (4 %), R4 3:00 (8 %).

- [ ] T-01 **Port en Python** (plan §1; D6, D7). El agente copia la base del S22 (solo lectura) y, con la FC de R3+ del
  usuario (**176**, confirmada el 2026-12-04; por encima, R4), mide la histéresis (0 / 3 / 5 lpm), el número de vueltas por sensibilidad y el retraso del pulso en
  la spinning `c7344122` y en salidas con paradas anotadas. Sin código Kotlin. Evidencia: tabla de resultados aquí.
- [ ] T-02 **Zonas y clasificador (sin Android)** (plan §2, §4; RF-2.1 a RF-2.3, D1, D4, D5, D7). `HrZones`,
  `HrZoneClassifier`, `GaitKind` R0, R1, R2, R3, R3+ y R4 (Pallarés), pulso de HR1 o HR2 en la muestra. Tests: `HrZonesTest`,
  `HrZoneClassifierTest`, directo = diferido en `ActivityLapTrackerTest`; los de la 010 / 011 sin cambios.
- [x] T-03 **Pasa a la 012 (T-01 y T-02), 2026-12-06.** Texto original: **FC de R3+ en Ajustes** (plan §3; R1, D2). `HeartRateSettings`, `HrMaxSuggestions`, consulta de solo lectura
  en `SessionDao`, apartado «Pulso» en la pantalla Ajustes de la 012. Test: `HrMaxSuggestionsTest`. Usuario: poner su
  FC de R3+ (176) y capturar el apartado con las seis zonas.
- [ ] T-04 **Criterio Zonas y directo** (plan §5; R3, R4). Ajuste a pie y en bici, `ActivityLapSetup` / `Chip`,
  ventana, servicio (repasar antes la tabla de impacto contra el código, Clave 3), avisos y vibración. Tests:
  `ActivityLapSetupTest`, `LapRowFormatterTest`. Usuario: spinning con «Vueltas» en Zonas · Normal; avisos «❤️ R2 · 150 lpm»
  con 1 a 6 pulsos según la zona; vueltas en la página 4; Logcat de los cortes.
- [ ] T-05 **Detalle** (plan §6; R5). «Tiempo en zonas», «Tramos por zonas», etiquetas en tabla y exportación. Tests:
  `HrZoneTimeTest`, `HrZoneCardFormatterTest`, `LapExportTest`. Usuario: capturas del detalle de la sesión de la T-04
  y de una salida a pie.
- [ ] T-06 **Prueba del usuario.** Una salida a pie y otra en bici con Zonas · Normal, anotando cuándo cambia el
  esfuerzo. Con eso se revisan histéresis y retraso (D6, D7).
