# Plan 023 — Bici sin sesión

Estado: **APROBADO (2026-12-09)**, va con `spec.md`. Rutas relativas a `app/src/main/java/com/tuapp/tabatatrainer/`.

## §0 Base de hoy
- `sensor/CadenceHub.kt`: arranca las radios (ANT+ y BLE) cuando alguien se suscribe a un hueco (`slotFlow`) y las
  para `RADIO_STOP_DELAY_MS` después de la última baja. BLE: escaneo del servicio CSC (0x1816) y un GATT por
  dirección; notificaciones de 0x2A5B → `CscParser` (rpm). No guarda el contador de vueltas.
- `sensor/SensorDeviceRegistry.kt`: aparatos memorizados (`PhysicalDevice`, `kind`, `bleId` = `"BLE:<dirección>"`).
- `service/PedometerService.kt` (spec 021): foreground service tipo `health`, lotes de pasos por minuto en
  `step_minutes`, aviso «Contando pasos», widget cada 5 min como mucho.
- `util/steps/DailyActivitySummary.compute`: bici = vueltas por minuto de `sensor_readings` (sesiones).
- Base en la versión **15**. La «Cadencia media sin ceros» (011, T-12) también pedirá subir la versión: la que vaya
  segunda usa la siguiente.

## §1 Núcleo puro (T-01) — `util/steps/`
- `CrankRevolutionCounter`: recibe paquetes CSC ya leídos (vueltas acumuladas de 16 bits, hora del reloj) y devuelve
  las vueltas nuevas. Desbordamiento a 65536. Base guardable (`Base(revs, atMs)`) para P3:
  - primer paquete de una conexión con base previa: cuenta `diff` si el contador no ha bajado (`diff` < 32768),
    `atMs` es de hace 30 min o menos y `diff ≤ 200 rpm × minutos transcurridos` (mínimo 1 min); si no, solo fija base;
  - sin base previa: solo fija base;
  - entre paquetes de la misma conexión: `diff`, descartado si supone más de 300 rpm (`CscParser.MAX_RPM`).
  - `invalidate()` (tras una sesión, P4) borra la base.
- `DailyActivitySummary.compute(...)` recibe además `freeBikeMinutes: List<BikeMinute>` (inicio del minuto, vueltas)
  que se suman a `DailySteps.revolutionsByMinute(cadence)` antes de todo lo demás (bici, P5 de la 021, tiempo de
  actividad, barras): **en los minutos que ya tienen vueltas de sesión cuenta el mayor de los dos** (P4, nunca la
  suma). Calorías por MET 6 × kg × h (P9) solo de los minutos sin sesión; sin distancia.
- Tests: `CrankRevolutionCounterTest`, casos nuevos en `DailyActivitySummaryTest`.

## §2 Base (T-02) — migración 15 → 16
- Tabla `bike_minutes` (`minuteStartMs` INTEGER PK, `revolutions` INTEGER NOT NULL). `BikeMinuteDao`: `addRevolutions`
  (como `StepMinuteDao.addSteps`: `INSERT OR IGNORE` a 0 y `UPDATE … + …` en una transacción, sin UPSERT) y
  `getBetween(from, to)`. La copia de seguridad la incluye (copia la base entera); importar no la trae.
- SQL probado antes en Python sobre una copia de la base del S22. **Copia de la base antes** de instalar.
- `DailyStepsRepository.today` lee `bike_minutes` de hoy y la pasa al resumen.

## §3 Escucha (T-03) — `sensor/IdleCadenceListener.kt`, usada por `PedometerService`
- Para cada cadenciómetro memorizado con `bleId`: `connectGatt(autoConnect = true)` (P1). Al conectar: servicios →
  notificaciones de 0x2A5B → `CrankRevolutionCounter` → vueltas al minuto de llegada → lotes a `BikeMinuteDao` (cada
  10 s como mucho). Al desconectar (el sensor se duerme) el GATT se queda en espera: Android reconecta solo. La base
  se guarda en `PedometerSettings` por aparato (para P3 aunque el proceso muera).
- **Sensores de la app en marcha (P4, cambiada):** `CadenceHub` publica `radiosRunning: StateFlow<Boolean>` (true de
  `start()` a `stopRadios()`), expuesto en `SensorManager.cadenceInUse()`, y `crankPackets: SharedFlow<CrankPacket>`
  (id `"BLE:<dirección>"` y vueltas acumuladas de cada notificación CSC que ya recibe), expuesto en
  `SensorManager.crankPackets()`. Con true, la escucha cierra sus GATT y cuenta con los paquetes del hub (mismo
  `CrankRevolutionCounter` por aparato, sin invalidar la base); con false, espera 3 s y vuelve a dejarlos en espera.
  Solo lectura para el hub: no cambia cuándo arranca ni para. `WorkoutService` / `FreeRideService` **sin cambios**.
- Bluetooth apagado: se cierran los GATT; al encenderse se vuelven a dejar en espera (receptor de
  `ACTION_STATE_CHANGED` mientras vive el servicio). Registro de aparatos cambiado (memorizar / olvidar): se rehace la
  lista.
- **Tipo del servicio:** `health|connectedDevice` en el manifiesto; `startForeground` con `CONNECTED_DEVICE` solo si
  el interruptor está encendido y hay permiso `BLUETOOTH_CONNECT` (si no, Android 14+ cierra la app). Al cambiar el
  interruptor se vuelve a llamar `startForeground` con los tipos nuevos.
- **Widget y aviso (P6):** si en el último minuto hubo vueltas (de la escucha o de `sensor_readings` de una sesión),
  se refrescan el widget y el aviso cada minuto.
- Ajustes → «Pasos del día»: interruptor «Contar la bici sin abrir sesión» (P7) en `PedometerSettings`, encendido por
  defecto, desactivado si el podómetro está apagado, con el texto «Con el cadenciómetro Bluetooth memorizado».
- Logcat (etiqueta `Pedometer`): `🚴 Sin sesión: en espera (N aparatos)`, `conectado <nombre>`, `primer paquete`,
  `+N vueltas HH:mm`, `la app usa los sensores, cuento con su conexión`, `la app suelta los sensores, vuelvo a
  esperar`, `desconectado`.

### §3.1 Análisis de impacto (T-03, 2026-12-09, 15.º hilo)
- **`CadenceHub`:** solo se añaden `radiosRunning` (true en `start()` antes de arrancar ANT+/BLE, false en
  `stopRadios()`) y `crankPackets` (un `tryEmit` en la notificación CSC, sin tocar el cálculo de rpm). No cambia
  cuándo arranca ni para, ni huecos, emparejado, escaneo o GATT. `restart()` da false → true seguidos: la escucha
  espera 3 s con false antes de volver a conectar, así que no se mete en medio.
- **Quién arranca el hub** (suscriptores de `observeCadence*`): `WorkoutService`, `FreeRideService`,
  `SensorTrackingHelper`, `ConfigViewModel` (pantalla de configurar Tabata) y la hoja Dispositivos. Con cualquiera de
  ellos la escucha suelta su GATT y cuenta por el hub (P4). Primera prueba (1.6.246): la portada retiene el hub
  mientras la app sigue en memoria (su `ConfigViewModel` vive con la portada en la pila). Mientras la escucha tiene el sensor conectado, el sensor no se anuncia; al cerrar la
  escucha su GATT vuelve a anunciarse y el escaneo del hub lo encuentra: sin carrera por el sensor.
- **`SensorManager`:** dos métodos nuevos de solo lectura, `cadenceInUse()` y `crankPackets()`. Los demás contratos, sin cambios.
- **`WorkoutService` / `FreeRideService` / `NavGraph.kt`:** sin cambios.
- **`PedometerService`:** tipos `health|connectedDevice` (manifiesto); `connectedDevice` solo con el interruptor y el
  permiso `BLUETOOTH_CONNECT`. La escucha vive y muere con el servicio (`onDestroy` la para y guarda lo pendiente).
- **Widget cada minuto (P6):** el servicio mira cada minuto la bici del día (`repository.today`, que ya junta
  `sensor_readings` de las sesiones —se escriben en directo— y `bike_minutes`); si ha subido, refresca aviso y widget.
- **Sin dependencias nuevas ni cambios en la base** (la tabla es de T-02).

## §4 Riesgos
- Sensores que no se anuncian al despertar o que tardan: se mide en la prueba (Logcat del primer paquete).
- Samsung puede cortar conexiones en segundo plano: el servicio ya es de primer plano; si pasa, se verá en Logcat.
- Un sensor con una sola conexión que el Garmin use por Bluetooth: la escucha lo ocuparía. El Garmin recibe la banda por
  ANT+ (13.º hilo); con el cadenciómetro se comprueba en la prueba.
- Batería: la espera de Android usa escaneo de bajo consumo del propio chip; se compara el gasto un día con y sin.
