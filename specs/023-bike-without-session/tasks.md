# Tasks 023 — Bici sin sesión

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez, con permiso del
usuario para empezar cada una. Spec aprobada por el usuario el 2026-12-09 (14.º hilo).

- [x] T-00 **Comprobación previa** (sin código): en el S22, por `adb` y solo lectura, qué cadenciómetros hay
  memorizados y cuáles tienen señal Bluetooth (el de la estática tiene que estar).
  **Hecha 2026-12-09** (`hr_device_registry`, app 1.6.244): dos cadenciómetros, los dos con Bluetooth →
  **XOSS_C6277_Spinning_Sergio** (`BLE:C8:83:4A:35:B2:44`, solo BLE: el de la estática) y **CAD-BLE0381956_eMTB**
  (`ANT:54276` ↔ `BLE:D2:4B:3A:38:1D:07`). La escucha esperará a los dos. De paso: la APK del móvil está firmada con
  `5d2f6c10…`, la misma clave que este PC (ApoHP).
- [x] T-01 **Cálculos** (plan §1): `CrankRevolutionCounter` y vueltas sin sesión en el resumen del día. Usuario: solo
  los tests.
  **Código hecho 2026-12-09, 14.º hilo** (sin compilar): `util/steps/CrankRevolutionCounter.kt` (`BikeMinute`,
  contador con base, reconexión P3, `invalidate`, `crankRevolutions` de la medida CSC);
  `DailyActivitySummary.compute(…, freeBikeMinutes)` (último parámetro, vacío por defecto: el repositorio no cambia
  hasta T-02) y `freeBikeKcal` (6 MET por minuto con vueltas). Tests: `CrankRevolutionCounterTest` (14) y 5 nuevos en
  `DailyActivitySummaryTest` → **+19**. **Tests del usuario 800/800 en verde** (XML 2026-12-09 08:34 UTC, APOHP). **Completada.**
- [x] T-02 **Tabla de vueltas por minuto** (plan §2): migración 15 → 16 probada en Python sobre una copia; copia de la
  base del S22 antes de instalar.
  **Código hecho 2026-12-09, 14.º hilo** (sin compilar): `BikeMinuteEntity` (Entities.kt), `BikeMinuteDao`
  (`addRevolutions` con dos sentencias, `getBetween`), `MIGRATION_15_16`, base en la versión 16,
  `provideBikeMinuteDao`, `DailyStepsRepository` lee `bike_minutes` de hoy y la pasa al resumen (Logcat `sinSesión=`).
  Copia de la base del S22 (08:36, versión 15: 42 sesiones, 30.335 lecturas, 23.949 puntos GPS, 307 vueltas, 90
  minutos de pasos) en `backup_db_20261209_bici/` (sin subir a git). SQL probado con `herramientas/migration_sql_test.py`
  (también con las sentencias de `DatabaseMigrations.kt`): ningún dato cambia, columnas como la entidad, suma por
  minuto bien, `integrity_check` ok. Test nuevo `BikeMinuteMigrationTest` (4). **Tests del usuario 804/804 en verde**
  (XML 2026-12-09 08:39). Copia justo antes de instalar: `backup_db_20261209_antes245/` (08:39, v15, íntegra).
  **Instalada la 1.6.246** (08:59, con T-03): `DB version upgrading from 15 to 16`, base v16, `integrity_check` ok,
  mismos recuentos que la copia (42 / 30.335 / 23.949 / 307 / 90), `bike_minutes` vacía, sin errores. **Completada.**
  `version.properties` subido a BUILD=244 (el S22 tiene la 1.6.244): la próxima APK será la **1.6.245**.
- [x] T-03 **Escucha en el podómetro** (plan §3): conexión en espera, ceder a las sesiones, interruptor en Ajustes,
  widget cada minuto pedaleando. Antes: análisis de impacto en `CadenceHub` / `SensorManager`.
  Usuario: 5 min en la estática sin abrir la app (Logcat: conectado, vueltas); el widget sube cada minuto; luego un
  Tabata con cadencia (Logcat: «cedo a la sesión», la sesión conecta el sensor) y al terminar vuelve a «en espera».
  **Código hecho 2026-12-09, 15.º hilo** (permiso: «ok t_03»; sin compilar). Análisis de impacto en plan §3.1.
  `CadenceHub.radiosRunning` + `SensorManager.cadenceInUse()` (solo lectura); `sensor/IdleCadenceListener.kt`
  (GATT `autoConnect`, dirección aleatoria estática con `getRemoteLeDevice`, cede a las sesiones, Bluetooth
  apagado/encendido, registro cambiado, lotes a `bike_minutes` cada 10 s, bases en `PedometerSettings`);
  `PedometerService` (tipos `health|connectedDevice`, `connectedDevice` solo con interruptor + `BLUETOOTH_CONNECT`;
  aviso y widget cada minuto si sube la bici); Ajustes → «Contar la bici sin abrir sesión». Test nuevo
  `IdleCadenceAddressTest` (3). **Tests del usuario 807/807 en verde** (XML 2026-12-09 08:54, APOHP). La 1.6.245 aún no se había instalado: irá con T-02 y T-03.
  **Primera prueba (1.6.246, 09:00–09:04):** la escucha deja los 2 aparatos en espera y a los 2 s cede: la portada
  (`HomeScreen` → `ConfigViewModel.startScanning()`) arranca el hub al abrir la app y no lo suelta mientras la app
  sigue en memoria → sin sesión no se cuenta nada aunque el hub recibe el pedaleo (80 rpm). Falla P4 tal como está.
  **P4 cambiada** («Sí, cámbialo»): con el hub en marcha la escucha cuenta con sus paquetes; en los minutos con
  cadencia de sesión manda la sesión (regla en `DailyActivitySummary`, tests).
  **Código hecho** (sin compilar): `CadenceHub.crankPackets` + `SensorManager.crankPackets()`; la escucha suelta su
  GATT y cuenta con esos paquetes; `DailyActivitySummary` quita los minutos sin sesión que ya tienen vueltas de
  sesión. Tests: 1 cambiado y 2 nuevos en `DailyActivitySummaryTest`. **Tests del usuario 809/809** (XML 09:13, APOHP).
  **Prueba con la 1.6.248 (09:15–09:28):** conecta sola sin abrir la app (09:15:31), cuenta 79–89 vueltas/min, pasa
  a la conexión de la app al abrirla y vuelve sin perder vueltas; widget y aviso cada minuto. Tabata `26bb9b0a`
  (09:22:49–09:28:18, 8 rondas): **no cuenta doble** (en sus 7 minutos manda la sesión). Pero la sesión cuenta menos
  que el contador del sensor: 326 frente a 435 vueltas en esos minutos (minuto de inicio 13 frente a 84: se pierde lo
  pedaleado antes del play; descansos lentos 4 frente a 23).
  - Minuto 09:25 (4 frente a 23): el Tabata estuvo **en pausa 68 s** (09:25:10–09:26:18, descanso 4) con la hoja
    Dispositivos abierta; en pausa la sesión no graba. Se pedaleaba suave (sesión 22–25 rpm, contador ~24 rpm: dos
    medidas que coinciden). En los demás descansos, 67–91 rpm. En minutos enteros de sesión coinciden (74/74, 65/64,
    83/85): la sesión mide bien, solo no ve lo de antes del play, la pausa ni lo de después.
  - **Regla cambiada** («Sí, cámbialo, pero solo si es la opción correcta»): en cada minuto, el **mayor** de sesión y
    contador. Tests: 1 reescrito y 1 nuevo en `DailyActivitySummaryTest` → se esperan **810**.
    Tests del usuario **810/810** (17:13; antes no compilaba por `java.time` en el script de la app, arreglado).
  - **Fallo 17:05 (1.6.248):** «Pasos hoy» 133.506 (bici 132.979). Una fila de `bike_minutes` con **65.069 vueltas**:
    la conexión de la app volvió tras horas sin paquetes y el sensor llegó con el contador más bajo (reiniciado al
    dormirse); la diferencia de 16 bits se aceptó como «misma conexión» (300 rpm × 7 h). **Arreglo:** un hueco de más
    de 10 s entre paquetes cuenta como reconexión (regla P3) y un contador que baja nunca da vueltas; además el resumen
    del día ignora minutos de más de 300 vueltas (la fila falsa deja de contar sin tocar la base). +4 tests → 
    **814/814** (17:16, APOHP). Instalada la **1.6.292** (17:18): «Pasos hoy» 3.605 (caminando 537, bici 3.068),
    la fila falsa ya no cuenta, escucha en espera con 2 aparatos, sin errores.
    Prueba 17:19–17:25 (app abierta, conexión de la app): primer paquete con **contador=0** (el sensor reinicia su
    contador al dormirse: confirma la causa del fallo) → solo base, ninguna vuelta falsa; 63–85 vueltas/min, widget
    y aviso cada minuto (bici 3.068 → 3.962).
  **Completada** (2026-12-09, «Sí, márcala»).
- [ ] T-04 **Prueba del usuario:** un día con el interruptor encendido; gasto de batería frente a un día sin él.
  **Empezada 2026-12-09, 16.º hilo** (permiso: «Empieza T-04»). Sin código. Guion:
  - **Día A (10/12): interruptor ENCENDIDO** (Ajustes → Pasos del día → «Contar la bici sin abrir sesión»).
    **Día B (11/12): APAGADO.** Mismo uso normal los dos días (podómetro encendido en ambos).
  - Cada noche: cargar al 100 % y desenchufar por la mañana; **no cargar durante el día** (si hay que cargar, anotar
    la hora). Anotar % y hora al desenchufar y por la noche.
  - Día A: subirse a la estática **sin abrir la app** al menos una vez; mirar que el widget sube cada minuto.
  - Por la noche, **antes de cargar**, conectar el S22 al PC (USB). El agente lee por adb (solo lectura):
    `dumpsys batterystats --charged com.tuapp.tabatatrainer` (consumo estimado de la app, wakelocks, Bluetooth),
    `dumpsys battery`, `logcat -d -s Pedometer` y una copia de la base (`bike_minutes` del día).
  - Captura de Ajustes de Android → Batería → uso por app (Tabata Trainer, % desde la última carga).
  - **Criterio:** día A cuenta cada pedaleo sin abrir la app y sin filas de más de 300 vueltas/min; el gasto extra de
    la app (A − B) es **≤ 3 % de batería al día**. Si pasa de 3 %, se estudia antes de cerrar (no se cambia código sin
    actualizar la spec).
