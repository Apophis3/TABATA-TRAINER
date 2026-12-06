# Tasks 013 — Vueltas por zonas de pulso

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4). **No se empieza hasta que estén cerradas la 011 y la 012** y el usuario apruebe `spec.md` y `plan.md`
(con las respuestas a sus tres preguntas).

**Aviso 2026-12-06 (012 D7):** el usuario pide las zonas desde su **FC máx** (guardada 185), no desde la FC de R3+ (176). Repasar D1, D7 y R4 de esta spec antes de la T-01.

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
