# ⚠️ LEER PRIMERO — 2026-12-09 (15.º hilo): T-03 ESCRITA, FALTA COMPILAR E INSTALAR LA 1.6.245

- Spec 023 «Bici sin sesión» aprobada. Leer `spec.md`, `plan.md` (incluido §3.1, análisis de impacto) y `tasks.md`.
- T-00 y T-01 completadas. **T-02** (base v16) con tests 804/804 pero **sin instalar**: el S22 seguía en la 1.6.244.
- **T-03 escrita** (sin compilar): `sensor/IdleCadenceListener.kt`, `CadenceHub.radiosRunning`,
  `SensorManager.cadenceInUse()`, `PedometerService` (`health|connectedDevice`, widget cada minuto pedaleando),
  `PedometerSettings` (interruptor y bases), Ajustes → «Contar la bici sin abrir sesión». Tests **807/807** (08:54).
- Copia de la base del S22 antes de instalar: `backup_db_20261209_antes245/` (v15, solo en ApoHP). Instalar desde
  **ApoHP** (clave `5d2f6c10…`), **sin desinstalar**. La APK será la **1.6.245** (T-02 + T-03).
- **Tras instalar (agente, adb solo lectura):** versión 1.6.245; base v16, `bike_minutes`, `integrity_check`, mismos
  recuentos que la copia (42 sesiones, 30.335 lecturas, 23.949 puntos, 307 vueltas, 90 minutos de pasos); Logcat
  `Pedometer`: `🚴 Sin sesión: en espera (2 aparatos)`.
- **Prueba del usuario (T-03):** 5 min en la estática sin abrir la app → Logcat `conectado`, `primer paquete`,
  `+N vueltas`; widget sube cada minuto. Luego un Tabata con cadencia → `cedo a la sesión`, la sesión conecta el
  sensor; al terminar, otra vez `en espera`.
- T-04 (prueba de un día y batería) solo con permiso del usuario.
- Pendiente aparte: el otro PC tiene `version.properties` sin subir (builds 235–244).
