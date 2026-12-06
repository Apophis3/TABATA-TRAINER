# Tasks 012 — Ajustes, Perfil y cambios con la ruta en marcha

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4): cada una termina con los tests del usuario en verde (el agente lee el total del XML) antes de la
siguiente. Aprobadas spec y plan por el usuario el 2026-12-06. Último total antes de empezar: **598**.

- [x] T-01 **Perfil y zonas (sin pantalla)** — hecha 2026-12-06, 616/616. (plan §1; R1, R2, D6, D7). `UserProfile`, `ProfileRules`,
  `ProfileSettings`, `HrZones`, `HrMaxSuggestions`, consulta en `SessionDao`. Tests: `UserProfileTest`,
  `ProfileRulesTest`, `HrZonesTest`, `HrMaxSuggestionsTest`. Usuario: solo los tests.
- [ ] T-02 **Pantalla Ajustes** (plan §2; R3, R5, RF-1.2 a RF-1.4, R2 en pantalla). `SettingsScreen`,
  `SettingsViewModel`, `RideSettingsPanel`, ruta `settings` en `NavGraph`, Home «Ajustes». Usuario: tests, instalar,
  poner peso, altura, nacimiento y FC de R3+ = 176; capturas de Perfil y Zonas (R0 < 123 … R4 ≥ 177).
- [ ] T-03 **Engranaje y hoja en Ruta Libre** (plan §3; R4). Usuario: con una ruta en marcha, abrir el engranaje,
  Dispositivos, «Perfil y zonas» y volver: el cronómetro sigue y la ruta no se corta (Logcat sin «Ruta iniciada»
  nuevo).
- [ ] T-04 **Cambios en marcha** (plan §4; R6, RF-5.4). `ActivityLapReconfig`, `SportTime`, `AutoLapTracker` con
  intervalo, servicio. Tests nuevos. Usuario: ruta corta cambiando sensibilidad, criterio, deporte y vuelta
  automática; el agente lee el Logcat y la base.
- [ ] T-05 **Auto abierto** (plan §5; R7). Port con la ruta del 2026-12-06 → W y P; `RideSportDetector`. Tests.
  Usuario: salida con Auto que mezcle bici y andar.
