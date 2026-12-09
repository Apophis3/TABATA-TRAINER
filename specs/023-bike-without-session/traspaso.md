# ⚠️ LEER PRIMERO — 2026-12-09 (14.º hilo → 15.º): T-02 CON TESTS EN VERDE, FALTA INSTALAR LA 1.6.245

- Spec 023 «Bici sin sesión» **aprobada** (2026-12-09). Leer `spec.md`, `plan.md` y `tasks.md` enteros.
- **T-00 hecha:** cadenciómetros memorizados con BLE: `XOSS_C6277_Spinning_Sergio` (`BLE:C8:83:4A:35:B2:44`, la
  estática) y `CAD-BLE0381956_eMTB` (`BLE:D2:4B:3A:38:1D:07`).
- **T-01 completada:** `CrankRevolutionCounter` + vueltas sin sesión en `DailyActivitySummary`. Tests 800/800.
- **T-02 código hecho, tests 804/804** (XML 2026-12-09 08:39, APOHP): `bike_minutes`, `BikeMinuteDao`,
  `MIGRATION_15_16`, base v16, repositorio la lee (Logcat `👣 Hoy: … sinSesión=N`).
  - Copia de la base del S22 **justo antes de instalar**: `backup_db_20261209_antes245/` (08:39, versión 15,
    `integrity_check` ok: 42 sesiones, 30.335 lecturas, 23.949 puntos GPS, 307 vueltas, 90 minutos de pasos). Está
    **solo en el PC ApoHP** (git la ignora). Deshacer = volver a poner esa copia.
  - `version.properties` en BUILD=244 → la próxima APK es la **1.6.245** (el S22 tiene la 1.6.244).
  - La APK del S22 está firmada con `5d2f6c10…` = la clave del PC **ApoHP**: instalar desde ApoHP. Si se compila en
    el otro PC, comprobar antes su clave.
- **Siguiente (usuario):** compilar e instalar la 1.6.245 **sin desinstalar** (si Android ofrece desinstalar: NO).
- **Siguiente (agente), tras instalar:** por `adb` solo lectura, comprobar en el S22 versión 1.6.245, base en la
  versión 16, `bike_minutes` vacía, `integrity_check` ok y los mismos recuentos que la copia; Logcat sin errores con
  `sinSesión=0`. Con eso T-02 se marca completada.
- **T-03 («Escucha en el podómetro») solo con permiso del usuario.** Antes de escribirla: análisis de impacto en
  `CadenceHub` / `SensorManager` (Clave 3), servicio con tipo `health|connectedDevice`.
- Pendiente aparte: el otro PC tiene `version.properties` sin subir (builds 235–244); al llegar allí, hacer pull y
  resolver (gana el BUILD más alto).
