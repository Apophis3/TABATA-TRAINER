# Tasks 012 — Ajustes

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Se trabaja en `main`. Una tarea cada vez
(Clave 4). **No se empieza hasta que la Spec 011 esté parada en un punto commiteado** (tras su T-07) y el usuario
apruebe `spec.md` y `plan.md` (ver `plan.md` §4).

- [ ] T-01 **Pantalla Ajustes** (`plan.md` §2 y §3; RF-1.1 a RF-1.3, R2, R3, RF-5.1). `SettingsSensorRows`,
  `SettingsViewModel`, `SettingsScreen`, ruta en `NavGraph.kt` (análisis de impacto §3) y botón «Ajustes» en Home.
  Tests: `SettingsSensorRowsTest` (cuatro huecos con y sin aparato, alias antes que nombre).
- [ ] T-02 **Sonido y vibración** (§1; R4). `AlertSettings`, `AlertPolicy`, corte en `SoundPlayer.playSound` y en los dos
  `vibrate()`, y el apartado en Ajustes. Tests: `AlertPolicyTest` y `AlertSettings` por defecto encendidos.
- [ ] T-03 **Prueba del usuario.** Compilar, `./gradlew test`, instalar. En el S22 y la Tab S9 (vertical y horizontal):
  Ajustes se abre desde la principal y Atrás vuelve; doble toque no abre dos; las filas de sensores coinciden con
  «Dispositivos» y se actualizan al cerrar la hoja; cambiar el Deporte en Ajustes se ve en la pastilla de la Ruta; con
  «Sonidos» apagado el Tabata no pita; con «Vibración» apagada la vuelta manual no vibra. Evidencia: total de tests
  (leído del XML) y capturas (`adb exec-out screencap`).
