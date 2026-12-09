# ⚠️ LEER PRIMERO — 2026-12-09 (15.º hilo): T-03 CON P4 CAMBIADA, FALTA COMPILAR Y PROBAR

- Spec 023 «Bici sin sesión». Leer `spec.md` (P4 cambiada hoy), `plan.md` (§3, §3.1) y `tasks.md`.
- T-00, T-01 y **T-02 completadas** (1.6.246 instalada a las 08:59: base v16, mismos recuentos, sin errores).
- **T-03:** primera prueba fallida (la portada retiene los sensores y la escucha cedía sin contar). **P4 cambiada**
  («Sí, cámbialo»): con los sensores de la app en marcha la escucha cuenta con su contador de vueltas
  (`CadenceHub.crankPackets`); en minutos con cadencia de sesión manda la sesión (`DailyActivitySummary`). Código
  hecho y subido. Tests 809/809 (09:13). Después: en cada minuto cuenta **el mayor** de sesión y contador (tras el Tabata de prueba) → se esperan **810**.
- Instalar desde **ApoHP** (clave `5d2f6c10…`), sin desinstalar. La próxima APK será la 1.6.247.
- **Prueba del usuario:** pedalear 5 min en la estática (con la app cerrada y también con la portada abierta) →
  Logcat `Pedometer`: `🚴 Sin sesión: …` (`conectado` o `la app usa los sensores`), `primer paquete`, `+N vueltas`;
  el widget sube cada minuto. Luego un Tabata con cadencia: la bici del día no debe contar doble.
- T-04 (un día y batería) solo con permiso del usuario.
- Pendiente aparte: el otro PC tiene `version.properties` sin subir (builds 235–244).
