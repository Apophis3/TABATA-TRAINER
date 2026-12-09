# Estado del proyecto y memoria de sesiones — Tabata Trainer

Bitácora de trabajo. Cada sesión se anota aquí: qué se tocó, por qué, en qué quedó
y qué falta. Complementa a `01_historico_errores.md` (errores resueltos) y a la
memoria privada de Claude. **Lo más reciente arriba.**

---

## 2026-12-09 (16.º hilo) — Importar bloqueado con sesión en marcha (025): spec en borrador
- 1.6.299 instalada (024 T-01): Logcat sin errores; la prueba del usuario queda pendiente.
- Permiso «Sí, escríbela». Sin código. `specs/025-import-blocked-live/`: `ActiveSessionState` (único) que avisan
  `WorkoutService` y `FreeRideService`; Ajustes y `BackupManager.importFrom` lo miran; texto «Detén la sesión para
  importar». Corregido: importar **no borra** (añade sesiones en una transacción); el fallo es que la regla de la 017
  no se cumple al entrar a Ajustes desde la portada con una sesión en segundo plano.

## 2026-12-09 (16.º hilo) — Ajustes desde Tabata (024): spec en borrador
- Permiso «Empieza la spec de Ajustes desde Tabata». Sin código. `specs/024-settings-from-tabata/` (spec, plan con
  análisis de impacto del grafo, tasks). Engranaje en Configurar Tabata (barra de arriba) y en el Tabata (fila de
  abajo, a la derecha del botón grande; solo antes de empezar y en pausa). Sin rutas nuevas; servicios sin cambios.
  Los valores de Configurar pasan a `rememberSaveable` (si no, se pierden al volver de Ajustes o del Historial).
- Detectado de paso: «Ajustes» de la portada abre con `live = false` aunque haya una sesión en segundo plano (se
  podría importar una copia grabando). Fuera de la 024.
- **Spec 024 aprobada** («Sí, aprobada»). **T-01 código hecho** (sin compilar): `ConfigScreen`, `WorkoutScreen`
  (`WorkoutControls` en tres huecos) y `NavGraph.kt` (dos `onOpenSettings`). Sin tests nuevos: **814/814** (17:50, APOHP).

## 2026-12-09 (16.º hilo) — Bici sin sesión (023): T-04 empezada
- Permiso «Empieza T-04». Sin código. Guion en `tasks.md`: día A (10/12) con el interruptor encendido, día B (11/12)
  apagado; cada noche, antes de cargar, S22 por USB y el agente lee `batterystats`, `Pedometer` y `bike_minutes`.
  Criterio: cuenta sin abrir la app y gasto extra ≤ 3 % de batería al día.

## 2026-12-09 (16.º hilo) — Versión de la APK sin choques entre PCs
- Este PC iba 16 commits por detrás y con `version.properties` cambiado (BUILD 244 local frente a 248 en origin):
  descartado el cambio local y hecho el pull.
- **Causa:** cada APK reescribía `version.properties` (BUILD + 1), un archivo en git; con dos PCs, cada pull chocaba.
- **Arreglo** (`app/build.gradle.kts`): el BUILD ya no se guarda; es **nº de commits + 100** (igual en los dos PCs tras
  un pull y siempre creciente). `version.properties` solo guarda MAJOR y MINOR. `versionName` = «1.6.288 · 09/12 13:31»
  (hora de compilación para distinguir APKs del mismo commit). Primera APK con esto: la **288** (> 248 del S22).
  Si git no está en el PATH, la APK falla con aviso claro en vez de salir con un número bajo.
- Portátil: una sola vez `git checkout -- version.properties` antes del pull. `__pycache__/` añadido a `.gitignore`.

## 2026-12-09 (15.º hilo) — Bici sin sesión (023): T-03 escrita
- Comprobado por adb: el S22 sigue con la 1.6.244 (la 1.6.245 no se había instalado). T-02 sin validar en el móvil.
- Permiso para T-03 («ok t_03»). Análisis de impacto en plan §3.1: el hub solo publica `radiosRunning`;
  `WorkoutService`, `FreeRideService` y `NavGraph` sin cambios.
- **T-03 «Escucha en el podómetro»** escrita: `IdleCadenceListener` (GATT en espera con `autoConnect`; los dos
  cadenciómetros tienen dirección aleatoria estática → `getRemoteLeDevice(RANDOM)`), cede a las sesiones,
  `PedometerService` `health|connectedDevice`, aviso y widget cada minuto pedaleando, interruptor en Ajustes.
  +3 tests: **807/807** (08:54). La próxima APK (1.6.245) lleva T-02 y T-03 juntas. Logcat: etiqueta `Pedometer`, `🚴 Sin sesión`.
- Instalada la **1.6.246** (08:59): base 15 → 16 sin perder nada (mismos recuentos, `integrity_check` ok) → **T-02
  completada**. Prueba de T-03: no cuenta nada. La escucha queda en espera y cede a los 2 s porque la portada
  (`ConfigViewModel.startScanning()`) arranca los sensores al abrir la app y no los suelta mientras sigue en memoria.
- **P4 cambiada** («Sí, cámbialo»): con los sensores de la app en marcha la escucha cuenta con el contador de vueltas
  de esa conexión (`CadenceHub.crankPackets`); en los minutos con cadencia de sesión manda la sesión (regla en
  `DailyActivitySummary`, +2 tests, 1 cambiado): **809/809** (09:13). Servicios de sesión y NavGraph sin cambios.
- Prueba con la **1.6.248**: cuenta sin abrir la app, widget cada minuto; Tabata de 8 rondas sin contar doble. La
  sesión cuenta 326 vueltas frente a 435 del contador del sensor en sus minutos (se pierde el minuto antes del play y
  los descansos lentos).
  - El 4 frente a 23 del minuto 09:25 es una **pausa de 68 s** (hoja Dispositivos abierta); en pausa la sesión no graba.
    En minutos enteros sesión y contador coinciden.
  - Regla cambiada: en cada minuto cuenta **el mayor** de sesión y contador (nunca la suma). +1 test → 810/810.
- El script de compilación de la app (commit de versión del 16.º hilo) no compilaba: `java.time` chocaba con la
  extensión `java` → imports arriba.
- **Fallo grave a las 17:05:** «Pasos hoy» 133.506. Una fila de `bike_minutes` con 65.069 vueltas: el contador del
  sensor volvió más bajo tras horas sin paquetes y se aceptó como de la misma conexión. Arreglado en
  `CrankRevolutionCounter` (hueco > 10 s = reconexión; contador que baja = nada) y tope de 300 vueltas/min en el
  resumen (la fila falsa deja de contar sin tocar la base). +4 tests → **814/814** (17:16).
- Nombre del archivo de la APK sin la hora («/» y «:» no valen en Windows). Instalada la **1.6.292**: «Pasos hoy»
  3.605 (bici 3.068), la fila falsa ya no cuenta, sin errores.
- Prueba 17:19–17:25: el sensor llega con el contador a 0 tras dormirse (confirma la causa) → solo base; 63–85
  vueltas/min, widget cada minuto. **T-03 completada** («Sí, márcala»).
- **Cierre del hilo:** traspaso en `specs/023-bike-without-session/traspaso.md`. Queda T-04 (un día y batería, con
  permiso) y, aparte, **Ajustes desde Tabata** (otra spec; toca navegación).
- El usuario: **desde Tabata no se puede ir a Ajustes**; hay que cambiarlo (toca navegación: otra spec, sin empezar).

## 2026-12-09 (14.º hilo) — Bici sin sesión (023): spec en borrador
- El usuario tiene la 1.6.244 (019 T-04). Este PC (ApoHP, clave `5D:2F:6C:10…`) tiene `version.properties` en
  BUILD=234: las builds 235–244 del otro PC no se subieron. **No compilar aquí** hasta subir ese archivo desde el otro
  PC (si no: versión más baja y otra clave → desinstalar y perder rutas).
- Pregunta: en la estática, sin sesión, el widget no sube. Es lo esperado (la bici solo cuenta con sesión, y el widget
  se refresca al guardarla). Propuesta aceptada («Sí, escríbela»): **spec 023 «Bici sin sesión»** en
  `specs/023-bike-without-session/` (spec, plan, tasks): el podómetro deja el cadenciómetro BLE memorizado en espera
  (`autoConnect`), cuenta las vueltas con el contador del sensor, cede el sensor a las sesiones, tabla `bike_minutes`
  (15 → 16), widget cada minuto pedaleando, interruptor en Ajustes. **Aprobada** («Sí, aprobada»). **T-00 hecha:** cadenciómetros memorizados con BLE: XOSS_C6277_Spinning_Sergio (estática) y CAD-BLE0381956_eMTB. La APK del S22 lleva la clave de este PC (`5d2f6c10…`).
- **T-01 «Cálculos»** escrita: `CrankRevolutionCounter` (contador de vueltas del sensor, reconexión, desbordamiento)
  y vueltas sin sesión en `DailyActivitySummary` (+19 tests). Tests **800/800** (08:34). **Completada.**
- **T-02 «Tabla de vueltas por minuto»** escrita: `bike_minutes`, `BikeMinuteDao`, migración 15 → 16 (SQL probado en
  Python sobre la copia `backup_db_20261209_bici/`), repositorio la lee. +4 tests (se esperan 804). `version.properties`
  a BUILD=244 → la próxima APK es la 1.6.245. Tests **804/804** (08:39). Copia antes de instalar en
  `backup_db_20261209_antes245/`. **Cierre del hilo:** traspaso en `specs/023-bike-without-session/traspaso.md`;
  falta instalar la 1.6.245 y comprobar la base v16 en el S22.

## 2026-12-08 (13.º hilo) — Aspecto de Ajustes (022): mosaicos
- El usuario ve Ajustes «muy fea» (captura 11:58). Causa del gris-lila: `surfaceVariant` no está en el tema oscuro y
  Material pone el suyo. Tres maquetas (A tarjetas como la portada, B lista agrupada, C mosaicos): **elige C**.
- Spec `specs/022-settings-look/` (spec, plan, tasks) aprobada con el plan.
- **T-01 «Mosaicos y hoja»** escrita: colores de la portada pasan a `TabataColors` (la portada no cambia); Ajustes con
  cabecera como la portada, 6 mosaicos (2 columnas en el móvil, 3 desde 600 dp) con el dato de cada apartado, y hoja
  inferior con el contenido de siempre (Dispositivos sigue abriendo su hoja). Falta compilar y captura.
- T-01 instalada y validada con capturas (12:13–12:14): «quedó bonito». Pide más: naranja siempre presente en las
  hojas (Ruta Libre sosa), Copias más vistosa, y en Dispositivos ver cuál está activo. Spec ampliada: T-02 naranja
  en las hojas, T-03 Copias, T-04 Dispositivos «EN USO» (hueco + señal llegando).
- Pide también pasos de días anteriores (semana, mes): **otra spec**. No hace falta tocar la base: `step_minutes`
  no borra nada (caminando desde el 07/12 por la noche) y la bici sale de las rutas guardadas (todas).
- **T-02 «Naranja en las hojas»** escrita: opción elegida naranja (también en la hoja del engranaje y el diálogo de
  vueltas), interruptores y campos naranjas, títulos de Ruta Libre naranjas, zonas con su punto de color. Falta captura.
- T-02 validada: tests 778/778 y «todo ok».
- **T-03 «Copias vistosa»** escrita: recuadro de estado con icono de color (verde, rojo o gris), hora grande y
  sesiones; copia ahora en naranja relleno; importar con borde naranja bajo «Recuperar una copia».
- T-03 validada: tests 778/778 y «todo ok comprobado» en el móvil.
- **T-04 «Dispositivos: el activo resaltado»** escrita en la hoja de Dispositivos: el que tiene hueco y dato sale
  arriba con borde naranja, «EN USO · HR1» y nombre naranja; los sin dato, apagados al 60 %.
- T-04: la 1.ª captura (13:03) no lo mostraba porque la APK era la de las 12:46; con la 1.6.242 (13:04) se ve bien.
- **Aspecto de Ajustes (022) cerrada:** el usuario da todo por bueno. Sin resultados de tests posteriores a T-04
  (los últimos, 778/778 de las 12:46). Queda propuesta, sin spec: historial de pasos (semana, mes).
- El usuario: todas las pruebas del móvil están hechas. Cerradas **Terminar con confirmación (019) T-03** y
  **Podómetro propio (021) T-03**. Sin código aún: 019 T-04/T-05 y 021 T-04/T-05.
- **Terminar con confirmación (019) T-04** escrita: Pausa / Seguir en la notificación de Ruta libre y Tabata
  (`NotificationPause`, receptor solo mientras vive el servicio). Tests 781/781; 1.6.244 probada: «todo ok», Logcat
  con Pausa y Seguir desde la notificación en Ruta y Pausa en Tabata. En Samsung hay que desplegar la notificación
  (flechita) para ver el botón. Queda 019 T-05 («Seguir esta salida»): antes, Python sobre copia y análisis de NavGraph.
- «Podómetro propio» (021) sigue con T-03 a medias (falta la prueba con pantalla bloqueada).

## 2026-12-08 (13.º hilo) — Salida en bici de hoy: pulso de la app frente al Garmin (banda estropeada)
- Sin código. «Podómetro propio» (021) sigue parado a la espera del usuario (falta la prueba con pantalla bloqueada).
- Contraste de `D:/DOWNLOAD/25329609771_ACTIVITY.fit` (08:36–11:04, 22,6 km) con la ruta `5a7081f1` (08:32–11:04) de
  una copia de la base del S22 sacada por `run-as` en solo lectura (scratchpad, no en el repo). La hora del FIT ya es
  la local (PC y móvil en hora de Canarias = UTC): **no sumar 1 h** (la nota «+1» del 11.º hilo estaba mal escrita;
  aquel FIT también coincide sin sumar nada). Desfase de relojes app/Garmin: 5 s, como ayer.
- **La app tuvo más pulso que el Garmin:** app 99 % de los segundos, Garmin 96,6 % (299 s sin pulso en 44 cortes,
  casi todos 10:23–10:27). Donde coinciden, mismos valores (diferencia media 0,3 lpm).
  - 10:23–10:27: el Garmin pierde la banda; la app sigue recibiendo valores normales y cambiantes → la banda emitía;
    el fallo fue la recepción del Garmin (ANT+), no el contacto. La app usó **solo BLE** hoy (dicho por el usuario).
  - Único corte de la app: **10:14:23–10:14:44 (22 s)**; el Garmin sí tenía pulso ahí.
- **Pérdida de contacto real (los dos la ven igual): 09:26:11–09:26:50**, el pulso «baja» suave de 134 a 57 y salta a
  164 → valores falsos de la banda. La **mínima 57** de la sesión es falsa; la real en ese tramo, ~160. La máxima
  186/187 (08:52) es real (subida gradual).
- **Relleno de pulso escrito en la base del S22** (permiso del usuario: «sí, rellénalo»). Solo pulso: rellenar
  también la cadencia (como ayer) metía 1.797 s y subía las vueltas a 4.221 (Garmin 4.079, app 4.069) → descartado.
  - `fit_fill_session.py` con opción nueva **`--hr-only`**: no rellena cadencia en filas de la app ni recalcula
    medias de cadencia; las filas nuevas llevan la cadencia del Garmin de ese segundo (sin ella, la cuenta de vueltas
    del día bajaba a 4.053).
  - Resultado: 82 filas nuevas `GARMIN` (82 s de pulso, 48 con cadencia), vueltas 4.069 → 4.070, FC media 133,
    máx 186, mín 57 (la falsa de 09:26 sigue: el Garmin tiene lo mismo), 60 de 89 vueltas recalculadas, nota en la
    sesión. Segunda pasada = nada nuevo.
  - Procedimiento: app parada (`am force-stop`; no había ruta en marcha, solo la espera del servicio), copia previa
    en `backup_db_20261208_garmin/` (misma huella md5 que el móvil; deshacer = volver a ponerla), WAL fusionado,
    `integrity_check` ok, solo +82 lecturas y lo demás igual, subida por `/data/local/tmp` + `run-as cp`, misma
    huella en el móvil, `-wal`/`-shm` viejos borrados. En Git Bash hace falta `MSYS_NO_PATHCONV=1` para `adb push`.
  - Al parar la app se paró también «Contando pasos»: vuelve al abrir la app. Volvió a las 11:53:45 (por el widget),
    contador 1.667 = el mismo que al parar → no se perdió ningún paso.
- **Pasos: app frente a Samsung Health** (pregunta del usuario). Logcat 11:53: `caminando=976 bici=8140 total=9116`.
  - La app guarda **todos** los pasos del sensor del móvil: 1.667 desde el reinicio de anoche (23:08) = 1.667 en
    `step_minutes` (408 ayer + 1.259 hoy).
  - Caminando 976 = 1.259 − 283 pasos que el móvil contó en minutos con pedaleo (traqueteo de la bici, regla P5).
  - Bici 8.140 = 4.070 vueltas × 2. Samsung no cuenta pedaladas.
  - **Samsung Health marca 1.259 a las 11:55 (captura del usuario) = exactamente los pasos del móvil de hoy en la
    app.** Cuadra al paso: la única diferencia es que la app quita los 283 de minutos con pedaleo y suma la bici.
    Samsung no aparece entre quienes escuchan el sensor estándar (`dumpsys sensorservice`), así que lo lee por otra
    vía, pero da la misma cifra.

## 2026-12-07 (12.º hilo) — Podómetro propio todo el día (021): cálculos
- Spec 021 **aprobada** por el usuario («Sí, empieza»). Plan §1 precisado: el reinicio del móvil se detecta por el
  número de arranque (`BOOT_COUNT`), no por la hora; las kcal que necesitan un dato del perfil que falta salen vacías.
- **T-01 «Cálculos»** escrita: `StepMinuteAccumulator` (contador → pasos por minuto), `DailyActivitySummary`
  (caminando sin los minutos de pedaleo, tiempo de actividad, distancia, kcal de actividad y totales, barras por hora,
  datos que faltan), `Sex`, `DailySteps.revolutionsByMinute`. 22 tests nuevos. Tests del usuario **769/769** → T-01 completada.
- **T-02 «Tabla de pasos por minuto»** escrita: tabla `step_minutes`, `StepMinuteDao`, migración 14 → 15. SQL probado
  en Python sobre una copia de la base del S22 (sin cambios en ningún dato). Copia previa en
  `backup_db_20261207_pasos/` (22:25). Test nuevo `StepMinuteMigrationTest`. Tests **773/773**; la base del móvil sigue igual a la copia. Instalada la **232**: base en la 15, íntegra, sin perder nada (37 sesiones, 20.660 lecturas,
  17.370 puntos, 214 vueltas), Logcat sin errores → T-02 completada. Desde ahora, instalar una APK anterior borra
  las sesiones: `git pull` antes de compilar.
- **T-03 «Servicio Contando pasos»** escrita (plan §3–§4 precisados antes: arranque desde `MainActivity` y no desde
  `TabataApp`, también al instalar versión nueva, apagar borra la base, Health Connect sale de Ajustes). Servicio
  `PedometerService` (tipo health), `PedometerBootReceiver`, `PedometerSettings`, `PedometerTime` (5 tests),
  repositorio con `step_minutes`. Tests **778/778**. Instalada la **234**.
- Prueba de T-03: de 20:55 a 23:05 el sensor de pasos del móvil no dio ningún paso a nadie (ni a Samsung Health ni a
  la app, tampoco durante una actividad con GPS). El usuario forzó Samsung Health, borró su caché y reinició (23:05):
  desde ahí la app cuenta en directo y guarda por minutos (383 pasos caminando + 5.211 bici = 5.594 en «Pasos hoy»).
  El servicio arrancó solo tras el reinicio (contaba a las 23:08, app abierta a las 23:09). Causa del atasco sin
  saber; con nuestro contador encendido el sensor va bien. Samsung Health ahora sube a saltos (cosa suya).
  **Falta:** prueba de 5 min con pantalla bloqueada (ver si los pasos se reparten por minutos o caen en uno).

## 2026-12-07 (11.º hilo) — Pasos del día con la bici · ruta de hoy completada con el Garmin
- Instalada la **228**, tests **747/747**. Logcat: `HC=OK` (permiso dado) pero **móvil=0**: Samsung Health no pasa sus
  pasos a Health Connect (lo activa el usuario en Samsung Health → Health Connect → Pasos). Los 2.706 eran solo bici.
- Script nuevo `specs/020-daily-steps-bike/herramientas/fit_fill_session.py` (usa el lector de la spec 015): solo
  rellena huecos de pulso (HR1) y cadencia con el .fit, alinea por pulso (±30 s), filas nuevas `GARMIN` y rellenas
  `GARMIN_FILL`, recalcula medias de la sesión y de las vueltas tocadas, nota en la sesión. Dos pasadas = nada nuevo.
- **Escrito en la base del S22** (permiso del usuario: «completa la ruta… con los datos de Garmin»), con la app
  parada. Copia previa en `backup_db_20261207_garmin/` (sin subir a git; deshacer = volver a ponerla).
  - `af005438` (12:13–13:31): desfase +5 s (0,80 lpm), 1.136 filas rellenas y 2.018 nuevas; FC media 124, máx 182.
  - `2471e302` (12:07–12:11, primer trozo de la misma salida): desfase 0 (sin pulso en común), 60 rellenas, 79 nuevas.
  - Vueltas de pedal del día 1.353 → **2.605** (Garmin 2.600); bici **5.211** pasos. Logcat al abrir: `bici=5211`.
  - Base íntegra (`integrity_check` ok, misma huella md5 en el móvil); WAL y SHM viejos borrados.
- Health Connect («Salud conectada») **sin ningún dato**: Samsung Health no le manda nada aunque ya tiene el permiso
  de escribir pasos (comprobado por adb). Falta activar el envío dentro de Samsung Health (Ajustes → Health Connect).
- Franja «Pasos hoy» de Inicio: **caminando y bici en dos niveles, uno sobre otro, sin la meta** (pedido del usuario).
  Sin compilar.
- Instalada la **230**: la franja se ve bien; cifras descuadradas → arregladas (dos columnas), sin compilar.
- Samsung Health: el usuario no encuentra la opción de compartir (solo «grupo familiar», que no sirve). Pide contar
  los pasos nosotros. **Elegida la opción A** (servicio con aviso fijo «Contando pasos»).
- **Spec 021 «Podómetro propio todo el día» (borrador):** `spec.md`, `plan.md`, `tasks.md` (T-01 a T-06). Pasos por
  minuto en tabla nueva (migración 14 → 15), servicio de pasos, pantalla «Pasos de hoy» como la de Samsung (pasos por
  hora, tiempo de actividad, kcal de actividad y totales, distancia), sexo en el perfil. Pendiente de aprobación.

## 2026-12-07 (10.º hilo) — Pasos del día con la bici · T-01 programada (sin compilar)
- Spec 020 **aprobada** (D1–D6, P1–P7). Meta por defecto 6.000 (se cambia en Ajustes). P3 (vueltas del contador del
  sensor) aplazada a T-02. Nuevos `plan.md` y `tasks.md`.
- **Dependencia nueva:** `androidx.health.connect:connect-client:1.1.0` (catálogo de versiones y módulo app).
- Código T-01:
  - `util/steps/DailySteps.kt` + `DailyStepsTest` (10 tests) → tests esperados **747**.
  - `SensorReadingDao.getCadenceReadingsBetween` (solo consulta, sin migración): sesiones fuera de la papelera con
    pedaleo en el rango (un tramo de «Seguir esta salida» sin unir cuenta).
  - `data/steps/`: `HealthConnectSteps` (estado, permisos, `aggregate` de pasos; fallo → null),
    `DailyStepsSettings` (meta y última cifra del móvil del día), `DailyStepsRepository` (`DailyStepsSnapshot`).
  - `widget/DailyStepsWidget.kt` (RemoteViews, anillo verde en bitmap, «👣 móvil · 🚴 bici», toque = abre la app como
    el icono) + `layout/widget_daily_steps.xml`, `xml/daily_steps_widget_info.xml` (2×2, 30 min), fondos y cadenas.
  - Manifiesto: permisos `READ_STEPS` y `READ_HEALTH_DATA_IN_BACKGROUND`, `<queries>`, receptor del widget, pantalla
    `HealthPermissionsRationaleActivity` y su alias de Android 14.
  - Ajustes → sección **«Pasos del día»** (permiso, meta, «Poner el widget en la pantalla de inicio»). Inicio →
    franja **«Pasos hoy»** en vertical y horizontal (toque = Ajustes).
  - Refresco del widget al abrir la app, al volver a Inicio / Ajustes y tras guardar una sesión (los dos servicios,
    junto a la copia automática; ciclo de vida igual). `NavGraph` sin cambios.
- S22 visible por adb: instalada la **226**; `version.properties` = 226 → la APK nueva será la **227**.
- **Terminar con confirmación (019) · T-03:** Logcat del S22 (21:13) muestra Hoja de fin → Seguir grabando → Hoja de
  fin → Guardar → «Finalizando ruta» en Ruta libre. Falta ver Descartar y el Tabata.
- Pendiente: el usuario compila, pasa tests (747) e instala sin desinstalar; prueba de T-01 en el S22.

## 2026-12-07 (9.º hilo) — Terminar con confirmación · «¿Descartar?» eliminado (D3 anulada) y T-03 programada
- `git pull`: main al día (`70cc286`).
- **Decisión del usuario:** fuera la pregunta «¿Descartar?» al terminar (D3 y las propuestas P3 / P4). «Yo descarto
  aquellas sesiones que yo quiera. Tú no me tienes nunca que proponer nada.» Una sesión de interior (rodillo,
  spinning, Tabata sin GPS, 0 m, con pulso y tiempo) es un entrenamiento más y se guarda como cualquier otro.
  Queda resuelto con ello el caso del rodillo (las opciones A/B/C ya no aplican).
- La hoja de fin queda siempre igual: **Guardar** (principal), **Seguir grabando**, **Descartar** (pequeño y aparte,
  solo si el usuario lo toca; va a la papelera).
- Actualizados spec, plan §1 / §3 y tasks. En T-03 se borra `util/finish/FinishSheetMode.kt` y su test (−5 tests;
  nadie más lo usa).
- **T-03 (botón de mantener y hoja de fin): código hecho, sin compilar** (permiso del usuario, «Sí, empieza»).
  `ui/components/FinishControls.kt` nuevo: `HoldToFinishButton` (anillo blanco 2 s, vibración, aviso «Mantén pulsado
  para terminar» si se suelta antes) y `FinishSheet` (Guardar / Seguir grabando / Descartar pequeño; atrás = Seguir
  grabando; cada opción una sola vez). Sustituye a los 6 botones de parar (2 Tabata, 4 Ruta libre) y al
  `ControlButtonsBar` sin uso. `stopRide` / `stopWorkout` ganan `discard` (guardar entera + papelera antes de la copia
  automática) y `onSaved`; `SessionTrash` inyectado en los dos servicios; `WorkoutService` toma el id al terminar.
  Descartar: Ruta → vuelve atrás; Tabata → sin resumen. Si el Tabata acaba solo con la hoja abierta, sale el
  resumen. Contratos escritos en plan §3 / §6. `FinishSheetMode` y su test borrados → tests esperados **737**.
- **Tests T-03: 737/737 en verde** (XML 21:06 hora local, 78 archivos, sin `FinishSheetModeTest`). Falta la prueba
  en el S22.
- Versión: `adb devices` no vio el S22 (sin depuración inalámbrica); según el hilo anterior tiene la 224.
  `version.properties` = 224 y `build.gradle.kts` sube BUILD **antes** de compilar → la APK será la **225**.
- **Pasos del día con la bici (spec 020, borrador nuevo, sin código):** el usuario quiere sumar a los pasos del móvil
  las vueltas de pedal (**1 vuelta = 2 pasos**, decidido) y verlo en un **widget de la pantalla de inicio** con el
  aspecto del de Samsung Health, más una opción en Ajustes para ponerlo y una tarjeta en Inicio. Simulacro del 07/12:
  5.000 (widget, cifra del usuario) + 2.600 vueltas del Garmin (`D:/DOWNLOAD/25320011134_ACTIVITY.fit`,
  `total_cycles`) × 2 = **≈ 10.200**; con los datos de la app solo 1.353 vueltas (huecos) → ≈ 7.700. Visto: la app
  **no** lee los pasos de Samsung (solo el contador del teléfono durante la Ruta libre) → propuesta Health Connect.
  Los cadenciómetros (BLE y ANT+) mandan vueltas acumuladas → propuesta de contarlas en vez de sumar rpm.
- **Health Connect aceptado** para leer los pasos del móvil (spec 020, P1).
- **Unidades de medida = las de Samsung Health** (captura del usuario): altura cm, peso kg, temperatura °C,
  distancia km, glucosa mg/dl, tensión mmHg, HbA1c %, agua ml. Apuntadas en `docs/unidades-de-medida.md` (no en `AGENTS.md`: el usuario quiere ahí solo lo importante) y spec 020 (D6). **Pendiente, sin spec:** sección «Unidades de medida» en Ajustes. La app ya
  no usa ninguna otra (revisado: ni millas, ni libras, ni °F).
- T-03 sigue sin validar en el S22 por Logcat (`adb` no ve el móvil); el usuario dice que el botón le encanta.

## 2026-12-07 (8.º hilo) — Terminar con confirmación · T-01 (núcleo puro) completada
- `git pull`: main al día (`aab9d72`).
- **T-01: 736/736 tests en verde** (XML 17:19 UTC en Apo-pc, 78 archivos, los 5 de `util/finish/` incluidos).
  Marcada en `tasks.md`.
- **T-02 (papelera en la base), punto a — enlace del tramo nuevo** (permiso del usuario): columna
  `workout_sessions.continuesSessionId` en la misma migración (3 columnas). Visible = `deletedAt IS NULL AND
  continuesSessionId IS NULL`. Enlace escrito en el mismo alta del tramo; la unión lo borra. Limpieza de tramos
  sueltos al abrir, solo los empezados antes de arrancar la app. Escrito en spec, plan §2 / §5 y tasks.
- **Decisión D6 del usuario (sustituye a la propuesta P8 borrar/papelera):** si la app se cierra o el móvil se apaga
  durante un tramo de «Seguir esta salida», al abrir la app **avisa y pregunta si unirlo** (lleva el móvil en la
  mochila y no puede vigilarlo). Unir = cifras rehechas desde la base + unión normal; No = papelera; Descartar a mano
  = papelera. Va en T-05 (plan §5 bis); T-02 solo crea la columna y el filtro. Sin código.
- **T-02 punto b — SQL de la migración probado** (permiso del usuario): copia de la base del S22 por `run-as` en solo
  lectura (fichero del 07/12 13:31, versión 13, 35 sesiones) al scratchpad, y la prueba sobre otra copia. Script
  `specs/019-stop-confirmation/herramientas/migration_sql_test.py`: **todo OK** (ningún dato cambiado, columnas
  correctas, las 8 consultas iguales con el filtro, papelera y tramo oculto bien). Un primer fallo era del script
  (`SELECT *` trae las columnas nuevas), no de la migración.
- **T-02 código hecho, sin compilar** (permiso del usuario, «Claro, sigue»): migración 13 → 14, filtro de visibles en
  las 8 consultas, `SessionTrash` (papelera / recuperar / borrar de verdad / purga a 30 días al abrir la app),
  Historial y Detalle mandan a la papelera, pantalla Papelera desde el icono del Historial (ruta nueva `trash` en
  `NavGraph`: solo se apila sobre el Historial y atrás vuelve a él). +6 tests → esperado **742**. Pendiente del
  usuario: copiar la base del S22, tests, instalar sin desinstalar, borrar y recuperar una ruta de prueba.
- **Instalación:** primero falló («newer version… uninstall?»): el S22 tenía BUILD 222 del portátil y este PC iba por
  215 (`version.properties` sin subir). El usuario canceló (no se borró nada); subido BUILD a 222 → instalada la
  **224** (17:57). Logcat: «🧹 Purga de la papelera: 0 borradas», sin errores. Copia de la base en solo lectura:
  **versión 14**, `integrity_check` ok, 35 sesiones (35 visibles), 14 813 puntos GPS (todos tramo 0), 16 463
  lecturas, 190 vueltas: igual que antes de instalar; las tres columnas nuevas con su tipo.
- **Tests T-02: 742/742 en verde** (XML 17:58 UTC; `TrashMigrationTest` 6/6). Prueba del usuario: a la papelera y recuperar OK (Logcat
  17:59:44 / 18:00:13, sesión `997f37b8`). **T-02 completada.** Siguiente: T-03 (botón de mantener y hoja de fin),
  antes preguntar al usuario por la ruta sin GPS (rodillo) que saldría con «¿Descartar?».
- **Duda del usuario para el siguiente hilo:** no entiende para qué sirve preguntar «¿Descartar?» (D3/P4). Pide que se
  le explique y desarrolle allí antes de decidir el caso del rodillo (opciones dadas: A no contar los metros si hubo
  pedaleo o pulso > 1 min; B quitar los 100 m; C dejarlo). No empezar T-03 sin eso.
- **Claude Code:** este hilo llegó a **222.963 tokens sin compactar** (antes compactaba a ~155 mil) → el 260000 funciona.
  El aviso de 200.000 se disparó (marca `.warned_1ae8cfd1…` de las 17:46).
- **Ojo, versión de la base:** la papelera ha usado la migración 13 → 14; la cadencia media sin ceros (011, T-12) pasa
  a **14 → 15** (corregido en su spec, plan y tasks). Tras instalar esta versión, **instalar una APK anterior borra
  todas las sesiones** (`fallbackToDestructiveMigrationOnDowngrade`): en el portátil, `git pull` antes de compilar.
- Visto de paso (sin tocar, fuera de la tarea): el borrado de verdad (`SessionDeletion`) no borra los puntos de
  interés (`poi_points`) de la sesión; quedan sueltos. Ya pasaba antes.
- Aviso: `adb devices` dice «server version (40) doesn't match client (41)» (hay otro adb más viejo en el PC); los
  comandos `adb shell` funcionan igual.
- **Claude Code:** `CLAUDE_CODE_AUTO_COMPACT_WINDOW` = 260000 activo en este hilo (y `autoCompactWindow` 260000).
  Hook de aviso probado con un registro falso de 210.000 tokens: avisa una vez y no repite. El hilo anterior
  compactó en 151–162 mil (aún con 190000). Pendiente ver en qué cifra compacta este hilo.

## 2026-12-07 (7.º hilo) — Diagnóstico de la salida en bici (BUILD 222); sin código
- Base del S22 copiada en solo lectura; Logcat de la ruta perdido (buffer desde 14:18); `raw_log` apagado. Evidencia:
  BD, `logcat -b events`, `dumpsys bluetooth_manager`.
- **Sesión corta (12:07–12:11):** sin pulso (ni BLE), cadencia sí. Nada la cierra salvo el botón Terminar (un toque,
  sin confirmar): lo más probable, un toque sin querer. El pincho ANT+ se enchufó a las 12:12:12.
- **Sesión larga (12:13–13:31):** el usuario **apagó el Bluetooth 12:29:37 → 13:26:20** para «forzar ANT+»: sin
  respaldo BLE. Pantalla apagada 12:30–13:20. Desde ~12:32 faltan ~40 % de segundos (pulso y cadencia a la vez,
  ciclo ~15 s). **13:05:49–13:22:17 sin pulso ni cadencia**: el servicio USB de ANT+ dispara su CPU (pincho atascado).
- **FC máx 167 falsa:** pico a las 12:19:24 parado (76 → 167 → 62 en segundos), al tocar el Bluetooth. La real
  (~178–180 según el usuario) cae probablemente en el hueco de 13:05–13:22.
- Registro: la banda Geonaute está como **dos aparatos sin unir** (BLE y `ANT:33951`); el cadenciómetro sí está unido.
- **Spec 007 R13 sin hacer** (`tasks.md`): `AntRadio` busca 15 s / pausa 15 s siempre (`wantsAntSearch` = menos de 2
  canales), nunca cada 120 s. Pista para los cortes, sin confirmar.
- Propuesto al usuario: unir la banda en «Dispositivos», no apagar el Bluetooth, prueba en casa con pantalla apagada.
- **Contraste con el FIT del Garmin** (`25320011134_ACTIVITY.fit`, hora UTC → local +1): cuando la app registra,
  sus valores coinciden con el Garmin (±1–2 ppm). El problema son **huecos**, no valores malos.
  - **FC máx real 182 a las 13:12** (Garmin), dentro del hueco 13:06–13:21 de la app.
  - **El 167 de las 12:19 NO es fallo de la app:** el Garmin marca 168 en el mismo segundo → pico de la banda.
    (Corrige el punto de arriba.)
  - El Garmin tenía pulso por ANT+ desde las 12:09; la app ninguno hasta 12:13. El FIT lista también un pulsómetro
    por BLE en el Garmin: compatible con que el BLE de la banda estuviera ocupado (sin confirmar).
  - Timeline del usuario: «minuto 11:40 y 20:30» del Garmin = 12:21 y 12:30, vuelta a casa a por el pincho.
- **GPS continuo (60/min) 12:32–13:05 mientras faltan lecturas** → el servicio vivía; lo que fallaba era la llegada
  de datos ANT+.
- **CPU (`am_cpu`):** servicio USB de ANT+ (`com.dsi.ant.usbservice`, de Garmin/Dynastream, no nuestro) ≈ 0,3 s/min
  hasta 13:05; **desde 13:06 sube a 17→95 s/min y tras 13:22 a 200–300 s/min** (varios núcleos) aunque los datos
  vuelven. A las 13:05:49 bloqueo de 3 s en el plugin ANT+ (`dvm_lock_sample`, AntChannelExecutor) y desde 13:06
  la notificación de la radio ANT+ se cancela/reaparece cada pocos segundos (reconexiones). La app: ~20 s/min con
  pantalla apagada (alto; pendiente mirar por qué).
- **«Por qué ahora»:** la búsqueda 15/15 s ya existía en septiembre (`git show c04f360^`) → no es lo nuevo. Lo nuevo:
  radio ANT+ compartida pulso+cadencia (spec 007, 21/11), BleLinkWatch (28/11) y **hoy ANT+ como única fuente ~50 min
  con pantalla apagada** (Bluetooth apagado). La base solo guarda rutas desde el 02/12 (35 sesiones); 02, 03 y 04/12
  sin huecos; 04/12 11:29 ya tuvo solo 27 % de pulso. Sin datos de meses atrás para comparar.
- **Decidido por el usuario:** confirmación al pulsar Terminar (requiere spec antes del código).
- **Spec 011 · D21 aprobada** (cadencia media sin ceros en Ruta y Tabata, sesión y vueltas; los segundos sin dato no
  cuentan; columna «Cadencia media con paradas» en el Excel). Escritos RF-2.6, RF-2.7, plan §8 quater y **T-12**
  (sin código). Hallado: el Excel y las vueltas leen la cifra guardada al Detener; solo el detalle recalcula. La media
  de hoy suma cada mensaje del sensor, con ceros (11,7), no cada segundo. **RF-2.8** (recalcular al abrir para las
  rutas viejas) pendiente de decidir.
- **RF-2.8 aprobada:** recalcular al abrir y al exportar desde `sensor_readings` (sin reescribir lo grabado), mostrar
  «cadencia en el X % del tiempo», versión del cálculo si se guarda, copia de la base antes de escribir. Comprobación:
  la ruta `af005438` da **48,2 rpm** (1205 s con dato, ~26 % de 4649 s); Garmin 52,4. Metido en T-12.
- **Spec 019 nueva (BORRADOR):** Terminar con pulsación de 2 s, hoja Guardar / Seguir grabando / Descartar,
  «¿Descartar?» si < 1 min o < 100 m, papelera de 30 días, «Seguir esta salida» durante 6 h. Notificación solo con
  Pausa y Seguir. **Aprobada** con las propuestas P1–P7: sigue grabando con la hoja abierta, borrar desde el
  historial también va a la papelera, «Seguir esta salida» solo en Ruta libre. **Plan y tareas escritos** (5 tareas:
  núcleo, papelera, botón y hoja, notificación, seguir salida). Diseño de «Seguir»: el tramo nuevo se graba aparte y
  se une a la salida original al Guardar, en una transacción. Sin código.
- Preferencia del usuario: nombrar las specs y tareas por su tema, no solo por el número.
- **Terminar con confirmación · T-01 (núcleo puro) código hecho, sin compilar:** `util/finish/` (`HoldToFinish`,
  `FinishSheetMode`, `TrashPolicy`, `ContinuationMerge`, `ContinuationMergeSql`) + 25 tests. Unión SQL probada en
  Python sobre copia de la base (todo OK). Pendiente: el usuario pasa los tests (esperado **736**: recuento de `@Test`;
  el último XML anotado, 709, es de antes de la importación de copias). Duda abierta: una ruta sin GPS (rodillo) de más de 1 min saldría con
  «¿Descartar?» por medir < 100 m.
- **Claude Code:** compactación subida (`CLAUDE_CODE_AUTO_COMPACT_WINDOW` 190000 → 260000, para compactar entre
  200k y 250k) y hook `Stop` que avisa una vez al pasar de 200.000 tokens. Efecto desde el siguiente hilo.
- Mejoras propuestas sin elegir: preferir ANT+ con aviso si se apaga el BT, aviso si un sensor pasa 10–15 s sin
  dato, R13 de la 007, reinicio del pincho atascado, CPU con pantalla apagada.

## 2026-12-07 (6.º hilo) — 012 · T-05 (Auto abierto): port y código, sin compilar
- Base del S22 copiada por `run-as` en solo lectura a `backup_db_20261207/` (BUILD 213, clave `5d2f6c10` = la de
  este PC).
- **Port** (`specs/012-settings/herramientas/auto_back_port.py`, 13 rutas con cadencia del 02 al 06/12): **W = 30,
  P = 20** sin pasos falsos a A pie en paradas de bici; 20 / 10 da un cambio falso de 3 s. Detalle en `plan.md` §5.
- **Código:** `RideSportDetector` vuelve de Bici a A pie (RF-7.2); `FreeRideService.updateSport()` pasa los pasos/min
  y cierra el tramo de bici como vuelta al volver (RF-7.3). Tests +7 → **680/680 en verde** (XML 10:47).
- Pendiente: instalación del usuario (desde este PC); prueba en una salida con Auto bajándose a andar ≥ 30 s.
- El usuario deja **todas las pruebas en exterior para más adelante** y sigue con lo pendiente: **aprueba la spec 017**
  (copia automática en Documentos/TabataTrainer/Copias tras cada sesión). Escritos `plan.md` y `tasks.md` de la 017
  (T-01 núcleo puro, T-02 copia automática, T-03 Ajustes, T-04 importar).
- **017 · T-01 código hecho** (sin compilar; autorizada por el usuario): `data/backup/` `BackupName`,
  `BackupRetention`, `BackupCompat`, `BackupMergeSql`. SQL de unión probado con Python sobre bases reales. Tests +25
  → **705/705 en verde** (XML 11:37).
- **017 · T-02 código hecho** (sin compilar; autorizada): `BackupManager` (VACUUM INTO en la caché → MediaStore en
  Documentos/TabataTrainer/Copias, limpieza, estado en preferencias `backup`) y la llamada al guardar en los dos
  servicios. Tests **705/705 en verde** (XML 11:41). **BUILD 218** instalada (11:44): el Tabata de prueba dejó
  `Documents/TabataTrainer/Copias/tabata_20261207_1145_v13.db` (33 sesiones, íntegra). T-02 funciona.
- **017 · T-03 código hecho** (sin compilar; autorizada): Ajustes → «Copias de seguridad» (última copia, carpeta,
  «Hacer copia ahora», importar en gris) y aviso «La última copia falló» en Home. Tests **709/709 en verde** (XML 11:50).
- El usuario no veía la copia en el PC: el S22 tenía el USB en «solo carga» (sin MTP).
- **BUILD 220** instalada (11:53): «Hacer copia ahora» funciona (dos copias, la segunda con « (1)»). T-03 probada.
- **017 · T-04 código hecho** (sin compilar; autorizada): «Importar copia…». Cambio de diseño (plan §4): sin `ATTACH`
  (en Android apagaría el WAL de Room); copia fila a fila en una transacción. `BackupMergeSql` → `BackupImport`.
  Tests esperados **711**.

## 2026-12-07 (5.º hilo, corto) — Salida en bici pospuesta; T-05 autorizada; relevo
- El usuario pospone la salida en bici y **autoriza empezar la T-05**. Este hilo solo deja el relevo
  (`specs/012-settings/traspaso.md`, bloque de arriba): el hilo nuevo empieza por el port.
- En este PC no hay copia de la base (`backup_db_*` vacías): hay que sacarla del S22 por `run-as` (solo lectura).
- **Error del agente:** empezó la T-05 en `RideSportDetector.kt` antes de leer la bitácora y el traspaso (que decían
  esperar). Deshecho con `git checkout`, sin commit. El diseño queda descrito en el traspaso.

## 2026-12-06 / 07 (4.º hilo) — Preparada la salida en bici; sin código
- Guion de la salida en bici dado al usuario (cierra T-02c, T-02d y T-04; Bici en 2 km para ver la T-04b).
- **Logcat del S22 limitado a 5 MiB:** `adb logcat -G 16M` → «MAX log buffer size is 5 MiB»; el usuario puso 8 MB en
  Opciones de desarrollador y reinició, y sigue en 5 MiB. En ruta caben ~20 min → Detener al pasar el km 4.
- El usuario paró un hilo en el otro PC que había empezado a avanzar; el traspaso (`specs/012-settings/traspaso.md`)
  lleva arriba un bloque «LEER PRIMERO» para cualquier PC: solo esperar la salida, no instalar desde el otro PC.

## 2026-12-06 (noche, 3.er hilo, cierre) — BUILD 213 instalada; T-04b validada
- El usuario pasó los tests (**673/673**) e instaló la BUILD 213 desde este PC, sin desinstalar.
- **T-04b validada** (prueba corta, 20:00–20:02): vuelta automática pasada a Apagada en marcha a los 81 s; al Detener
  solo el tramo final de ACTIVIDAD, sin AUTO; sin cierres. Las vueltas de 2 / 5 km se verán en la salida en bici.
- Siguiente: salida en bici con pulso > 130 (cierra T-02c, T-02d y T-04). Después, T-05 con permiso del usuario.

## 2026-12-06 (noche, 3.er hilo) — BUILD 211 validada en parte; 012 · T-04b (vuelta automática), sin compilar
- **BUILD 211** (otro PC, sin desinstalar): tests **662/662**; la zona **Reposo** funciona → **T-02e validada**. El
  otro PC quedó al día (`git checkout -- version.properties` + `git pull`).
- Siguen sin cerrar T-02c, T-02d y T-04: falta un cambio de zona real en bici (pulso > 130).
- **T-04b (aprobada por el usuario):** vuelta automática por distancia, A pie y Bici: Apagada / 1 / 2 / 5 km
  (por defecto 1 km). En marcha cuenta desde la última vuelta; si esa marca ya pasó, la primera por delante
  (decisión del agente, escrita en la spec RF-5.4, revisable). Apagada: sin aviso del km ni tramo final AUTO.
  Tests +11 → **673** esperados. Irá en la BUILD 212.

## 2026-12-06 (noche, 2.º hilo) — 012 · T-02d (criterio Auto) y T-04 (cambios en marcha), sin compilar
- **Petición del usuario:** con Auto, las vueltas a pie por Velocidad y en bici por Pulso, por defecto. Hecho como
  criterio nuevo **«Auto»** (spec RF-5.2 bis, T-02d): primero de la lista y el de por defecto; quien tenga otro
  guardado lo conserva (el usuario lo elige una vez). Servicio sin cambios.
- **T-04 (el usuario pidió seguir mientras iba al otro PC):** Deporte y Vueltas cambiados en marcha se aplican en el
  tic siguiente (cierra el tramo en curso); deporte guardado = el de más tiempo. La vuelta automática por distancia
  pasa a una **T-04b** aparte.
- Borradores sin aprobar: `specs/017-auto-backup/spec.md` (copia automática en Documentos e importar juntando) y
  `specs/018-vehicle-detection/spec.md` (en vehículo → pausa automática).
- **BUILD 210** (próxima) llevará: 007 R6.1 (color de la etiqueta), T-02d y T-04. Tests esperados **660**.

## 2026-12-06 (noche) — Rama unificada en `main`; 012 · T-03 hecha
- **Unión cerrada:** el usuario da la app por buena; `main` avanza a `union-dia4-ajustes` (avance rápido, sin force)
  y se sube. Este PC trabaja en `main`. El otro PC: `git switch main` + `git pull`, y copiar el `debug.keystore`.
- Recuperación de rutas cerrada (temporales del móvil borrados). La ruta de la mañana del 6 (~8:30) se perdió con la
  desinstalación de las 11:44: no está en ninguna copia de este PC.
- **012 · T-03 validada** (BUILD 209, 648/648): engranaje en Ruta Libre y hoja «Ajustes de la ruta»; al volver de
  Ajustes la ruta sigue. Arreglos en `FreeRideService`: la notificación ya no vuelve a «Buscando sensores...» ni a
  «Pulsa iniciar» con una ruta en marcha.
- **007 R6.1 (petición del usuario):** texto del hueco del color de su recuadro (azul BLE, verde ANT+). Sin compilar.
- Pendiente: prueba en ruta de la T-02c (Pulso); siguiente código, T-04. Ver `specs/012-settings/traspaso.md`.

## 2026-12-06 (tarde) — Unión: trabajo del 2026-12-04 (PC de casa) + Ajustes de hoy (otro PC)
- **Qué pasó:** lo hecho el 2026-12-04 después del commit `9071231` (aviso Sin GPS / Bluetooth / ANT+ de la 014,
  vueltas por zonas en directo de la 013, ventana «Vueltas» de la 016, specs 012 borrador, 015 y 016; BUILD 201)
  se quedó en el PC de casa **sin commit ni push**. El otro PC partió de `9071231`, rehízo la 012 y subió la BUILD 196,
  que pisó en el S22 a la 201: por eso faltaban el aviso, la ventana Vueltas y las zonas.
- **Rescate:** rama `rescate-dia4` en GitHub con todo lo del 2026-12-04 (commit `d837601`).
- **Unión:** rama `union-dia4-ajustes` = `origin/main` (012 T-01, T-02, T-02b) + `rescate-dia4`. «Zonas» pasa a ser
  «Pulso» dentro del criterio único de la 012 (T-02c) con las zonas del Perfil (FC máx o edad); `HeartRateSettings`
  se quita; `util/laps/HrZones` → `PulseZones`. 014 y 016 entran tal cual. BUILD 201. **648** tests esperados.
- **Pendiente:** el usuario ejecuta los tests e instala sin desinstalar. Si va bien, `main` avanza a la unión (sin
  force) y el otro PC hace `git pull`. Si no, plan B: `main` = `rescate-dia4` y lo de hoy aparte (con confirmación).
- **Regla nueva:** commit y push al acabar cada tarea; `git status` + `git pull` antes de empezar en cualquier PC.

## 2026-12-06 — Spec 011 cerrada; Spec 012 «Ajustes, Perfil y cambios en marcha» escrita
- (Las sesiones de las specs 009 bis–011 se anotaron en los `traspaso.md` de cada spec, no aquí.)
- **011 cerrada:** el usuario da por aceptadas sin prueba T-06, T-07, T-09, T-09 bis, T-10 y T-11 (598/598, BUILD 190).
- **Pedido del usuario:** engranaje de ajustes accesible también con la ruta en marcha (dispositivos, deporte,
  vueltas, sensibilidad), perfil (peso, altura, FC máx / R3+, zonas con su explicación) y que «Auto» no se quede
  atado a Bici. Diseño a decisión del agente.
- El borrador antiguo de la 012 había desaparecido del disco (nunca se commiteó): se reescribió desde cero en
  `specs/012-settings/`. La 013 (vueltas por zonas) pasa su R1 (FC de R3+ y zonas) a la 012 y va justo después.
- Stash de GitHub Desktop: solo `version.properties` BUILD 169 del 28/11 (viejo, sin valor). No se tocó.
- El usuario hizo una ruta el 2026-12-06: se usará en la T-05 de la 012 (Auto Bici → A pie).
- **012 · T-01 hecha:** `util/profile/` (`UserProfile`, `ProfileRules`, `ProfileSettings`, `HrZones`,
  `HrMaxSuggestions`) y consulta de solo lectura `SessionDao.getHighestRecordedHeartRate`. Redondeo de zonas
  corregido en el plan (`round`, no `ceil`). Tests +18 → **616/616** (XML de las 11:22). Siguiente: T-02.
- **012 · T-02 hecha:** pantalla Ajustes (Perfil, Zonas, Ruta Libre, Dispositivos), Home «Ajustes».
  Tras la 1.ª prueba el usuario pide: zonas desde su **FC máx** (o la edad), sin campo FC de R3+; apartados plegables;
  icono genérico de sensores (Bluetooth y ANT+); «Auto (a pie y bici)». Validada en pantalla con FC máx = 185
  (R3 167–180, R3+ 181–185, R4 ≥ 186). Tests sin pasar aún (**622** esperados).
- **Pérdida de datos:** la app se desinstaló antes de la instalación de las 11:44 → historial y dispositivos borrados
  en el S22. Solo queda `backup_db_20260925/`. Aviso al usuario: no aceptar desinstalar.
- **Pedido del usuario:** una sola opción «Vueltas» para a pie y bici con criterio Apagado / Velocidad / Cadencia /
  Pulso. Nuevas T-02b (Velocidad y Cadencia) y T-02c (Pulso, lo que más le interesa).
- **012 · T-02b código hecho (sin compilar):** un solo criterio de vueltas (Apagado / Velocidad / Cadencia) y una
  sensibilidad para a pie y bici, en Ajustes y en la ventana de PREPARADO; los ajustes viejos se migran (RF-5.3).
  Tests esperados **628**. Pendiente: tests, instalar sin desinstalar y ruta corta andando.

## 2026-11-28 (noche, 3.ª parte) — Spec 009 · T-07, segunda versión (código hecho, sin compilar)
- El usuario compiló (BUILD 167), suite **397/397** (XML de las 19:57), y probó en la azotea: «Ver todo», banderita,
  arrastre del mapa y franja inferior, bien (lo dice él; sin Logcat, adb no veía el móvil). Sin probar: zancada,
  vuelta parcial y desnivel (pocos metros).
- Pide cambiar el gesto: **deslizar a cualquier altura cambia de ventana** y **mantener el dedo 0,3 s y desplazar mueve
  el mapa** (con vibración al cogerlo). `Modifier.holdToPan` en `FreeRideScreen`, arrastre propio del mapa apagado,
  `MapFollowPolicy.HOLD_TO_PAN_MS`. Con dos dedos no se cambia de ventana.
- Tests +2 → suite esperada **399**.
- T-01 y T-02 marcadas como hechas con el visto bueno del usuario (397/397 y su prueba en el móvil).

## 2026-11-28 (noche, 2.ª parte) — Spec 009 · T-05, T-06 y T-07 (código hecho, sin compilar)
- El usuario compiló T-01..T-03 (BUILD 165) y pasó la suite: **373/373** (XML de las 19:31). Falta la prueba en el móvil.
- Pedido por el usuario: desnivel con barómetro, vuelta parcial al parar y poder arrastrar el mapa en vivo.
- **T-07 Mapa:** el cambio de ventana se quedaba con el arrastre horizontal. Ahora, en el Mapa, `HorizontalPager` no
  desliza (`userScrollEnabled` con `settledPage`); se cambia de ventana con los puntos o deslizando por la franja de
  métricas (`MapFollowPolicy.swipeTarget`, 48 dp). Sigue volviendo a la posición a los 10 s (RF-9.1 de la spec 006).
- **T-05 Desnivel:** `util/elevation/BaroAscent` (media por segundo, media de 10 s, subidas de 3 m o más valle→cima) y
  `sensor/BarometerAltimeter`. Solo Ruta Libre; sin barómetro, GPS como antes. Comprobado con los `baro.csv` reales
  mediante una copia en Python: mañana **110,7 m** (Garmin 165, app por GPS 471), tarde **33,8 m**.
- **T-06 Vuelta parcial:** `LapBook.addAutoPartial` / `addFinalManual` y `FreeRideService.closePartialLaps` al parar.
- Tests +24 (14 + 7 + 3) → suite esperada **397**. Sin tocar Room, `NavGraph`, `WorkoutService` ni `SensorManager`.
- Salida de la tarde (`rawlog_9e36f675…`, coche y feria): grabada con 1.6.163; sin analizar salvo el barómetro.

## 2026-11-28 (noche) — Spec 009 · T-01, T-02 y T-03 (código hecho, sin compilar)
- Aprobado por el usuario en el chat; se hicieron las tres seguidas porque estaba fuera 1 h. Spec, plan y tareas
  en `specs/009-route-laps-stride/`. Sin rama: todo en `main`.
- **T-01 Ruta entera:** `util/map/RouteSimplifier` (quita puntos que no cambian la forma más de 2 m; conserva el
  primero y el último) sustituye al tope de 1000 puntos en `FreeRideService.addMapPoint`. Room y registro bruto
  igual que antes. Botón «Ver todo»/«Seguir» arriba a la derecha del mapa en vivo (`MapFollowPolicy` con
  `isOverview`, `shouldRecordUserZoom`, `canShowOverview`).
- **T-02 Vuelta:** al guardarse una vuelta manual, vibración de 80 ms (servicio), aviso «🏁 Vuelta N» con zoom de
  entrada (1,5 s) y banderita amarilla en el mapa (`LapMark`, `lapMarks`, `lapEvents`).
- **T-03 Zancada por velocidad:** `util/laps/StrideSpeedBins` (bloques de 10 s, tramos de 1 km/h hasta 7 y de 2
  km/h después), columna `workout_sessions.strideBySpeed` (Room **10 → 11**, `ALTER TABLE` nullable) y tarjeta
  «Zancada según velocidad» en el detalle (tramos con 100 pasos o más).
- Tests +27 → suite esperada **373** (346 + 27). Sin tocar `NavGraph`, `WorkoutService` ni `SensorManager`.
- Pendiente: el usuario compila, pasa los tests, instala y hace una ruta corta (T-04).

## 2026-11-28 (tarde) — Salida de 3 h analizada; solo rama `main`
- **Git:** `main` estaba 2 commits por detrás de `spec-008-raw-logging` (BLE de la spec 007 y T-08). Se avanzó
  `main` hasta la 008 sin mezcla y se borraron las ramas 006, 007 y 008 (local y GitHub). A partir de ahora se
  trabaja solo en `main`; no se crean ramas salvo que el usuario lo pida.
- **Salida 1.6.163 (14,7 km, 3 h):** informe completo en `specs/008-raw-logging/salida_2026-11-28.md`. T-08 se ve
  bien en el móvil (5 archivos, 0 errores); falta que el usuario la dé por hecha.
- Hallazgos clave: el mapa en vivo solo guarda los últimos 1000 puntos (no se ve la ruta entera); al guardar una
  vuelta no hay confirmación; desnivel de +471 m en ruta llana (ruido de altitud GPS); el último tramo no se guarda
  como vuelta al parar; al hacer foto la app entera se congela ~5 s; el cambio ANT+ → Bluetooth no deja rastro.
- Pendiente: el usuario elige por dónde empezar la spec 009. Sin código tocado.

## 2026-11-28 — Spec 008 · T-08 Satélites, barómetro por segundo, llamadas (código hecho, sin compilar)
- Pedido por el usuario para una salida andando de 2 h; plan en `tasks.md` T-08, aprobado en el mismo mensaje.
  En 1.6.158–1.6.160 no estaban satélites, barómetro por segundo ni llamadas; la nota de mA solo estaba en
  `tasks.md` (T-04) y la lista de archivos de `meta.json` ya salía sola.
- `gnss_status.csv` (`RawGnssStatusRecorder/Source`, R16), `baro.csv` una fila por segundo con media, n, mín. y
  máx. (`BaroSecondAverager`; `BaroDecimator` renombrado a `MinGapGate`), `audio_mode` en `events.csv`
  (`AudioModeWatcher`, `getMode()` cada 5 s, sin permisos), `meta.json` `format_version` 2 con
  `current_now_unit_note` (S22 Ultra: mA).
- `gnss_status.csv`: recuentos de satélites distintos (constelación + svid, el S22 da L1 y L5), C/N0 por señal.
- Tests +14 → suite esperada **346** (332 + 14, si la base estaba en verde). APK esperada 1.6.161.
- Pendiente: el usuario compila, `./gradlew test`, salida de 2 h y el zip.

## 2026-11-25 — Spec 007 · Arreglos tras la prueba (BLE código hecho, sin compilar; ANT+ pendiente)
- T-06 de la spec 008 en pausa a petición del usuario: en la prueba 1 ANT+ se cayó y el BLE no volvió al encender
  el Bluetooth. Diagnóstico y diseño en `specs/007-dual-signal-devices/plan.md` §15 (R12 BLE, R13 ANT+).
- **Causa BLE** (`dumpsys bluetooth_manager`): al apagar, el sistema da de baja la conexión de la app sin avisar
  «desconectado»; la banda se queda en `gatts` y el escaneo descarta sus anuncios (1138 tras encender). Además
  `ensureBle` soltaba el escaneo sin pararlo (Samsung deja la radio en modo solo BLE) → 4 escaneos vivos.
- **Causa ANT+** (logcat): Freecess congela las apps de ANT entre búsquedas; la búsqueda se repetía cada 15 s con
  HR1 ya enganchado → fallos USB, huecos de 6–10 s y al final `ADAPTER_NOT_DETECTED` sin fin cada 15 s.
- **Hecho (A, BLE):** `BleLinkWatch` (+5 tests → suite esperada **332**); en `HeartRateHub` y `CadenceHub`:
  receptor de encendido/apagado del Bluetooth, escáner guardado y parado con él (nunca dos), escaneos viejos sin
  efecto, sin conectar con el Bluetooth apagado y conexión muda cerrada a los 20 s (pulso) / 30 s (cadencia).
- Pendiente: el usuario compila, prueba A (guion en el chat); luego B (ANT+) y su ajuste de batería de las apps
  de ANT; después retomar T-06.
- **Error del agente:** durante el diagnóstico ejecutó `adb logcat -c` y vació el búfer del móvil. El logcat de
  la prueba ya estaba guardado junto al zip; no se perdió nada, pero no debe repetirse.

## 2026-11-24 — Spec 008 · T-06 Prueba de campo (guion entregado, pendiente del usuario)
- Sin cambios de código. Estado del móvil leído por adb: 1.6.157, «Registro bruto» apagado, batería de la app en
  «Optimizado» (no está en la lista blanca de Doze → `ignoring_battery_optimizations=false`), 31 % y por USB.
- Reparto: **Paseo** con «Optimizado» (`false`) y **Salida** con «No restringido» (`true`), cambiado a mano en
  Ajustes → Aplicaciones → Tabata Trainer S. CELIS → Batería. Ojo: andar y rodar no son iguales (Doze depende del
  movimiento), así que la comparación entre las dos no es pura.
- Logcat: el búfer principal del móvil (5 MiB) solo guarda ~20 min; una salida de 40 min no cabe entera.
- Zips a `H:\PROTON DRIVE\My files\Tabata trainer\Track\Reg Bruto`; el agente saca además la carpeta por `run-as`.
- 2026-11-25 Prueba 1 (Paseo, sesión 7701dccb): todo bien salvo que la pantalla apagada fue 17,8 min seguidos, no
  30 (detalle en `tasks.md`). Zip y Logcat en `H:\MisProyectos\PROYECT_TRACK_GPS\19_fases\gpx_referencia\Reg bruto`.
- Pulsómetro (fuera de T-06): pulso hasta 12:01:03 y luego nada; antes, cortes de 6–10 s cada 15 s. Logcat (solo
  desde 12:14): ANT+ USB `ADAPTER_NOT_DETECTED`, el servicio ANT de Dynastream se cae a las 12:20 y el Bluetooth se
  encendió a las 12:15:35 (estaba apagado). La causa del corte de las 12:01 no queda en el Logcat.
- 2026-11-25 Prueba 2 (Paseo, «No restringido», 1.6.160, sesión 4d99e1f7): 34,6 min seguidos de pantalla
  apagada, sin huecos en GPS, barómetro ni batería; solo Doze ligero, igual que la prueba 1. Pulso completo.
  Zip, Logcat y Garmin (`ruta 2 garmin`) en la misma carpeta. Faltan las dos pruebas quietas en la terraza (60 min).

## 2026-11-24 — Spec 008 · T-05 Exportar (hecha, 327/327)
- Detalle de sesión: tarjeta «Registro bruto» (ruta, tamaño, «Compartir registro bruto») solo si existe la
  carpeta; el zip `rawlog_<id>.zip` se crea en la caché tras borrar los viejos y se comparte por el `FileProvider`.
- R14: borrar una sesión (Historial o Detalle) borra también `files/rawlog/<id>/` (`SessionDeletion`).
- Plan §6.2. Tests +4 → suite esperada **327**.
- Prueba (1.6.157, S22 Ultra): suite **327/327**. Zip de f2dc38ee compartido a Proton Drive: 5 archivos, `;` y
  punto decimal (A6 bien); un solo zip en la caché. Sesión sin carpeta (19:59): sin tarjeta. Borrada 2cb8865f:
  carpeta y datos de Room fuera (R14 bien).

## 2026-11-24 — Spec 008 · T-04 `baro.csv` y `battery.csv` (hecha, 323/323)
- `RawBaroRecorder` (puro) + `RawBaroSource` (Android): barómetro a 200 ms sin lotes, una fila cada ≥ 950 ms,
  contadores y datos del sensor a `meta.json`; sin barómetro → `source_error` y sin archivo.
- `RawBatteryRecorder` (puro) + `RawBatterySource` (Android): lectura al empezar, cada 60 s (`postDelayed`, sin
  WakeLock), en cada encendido/apagado de pantalla y al parar; cada fila al disco al instante.
- `RawSessionLogger`: arranca y para las tres fuentes por separado; `meta.json` + `baro` y `battery`.
- Tests +13 → suite esperada **323**. Plan §5.1 y §6.1. Falta: compilar, test y Ruta de 5 min (usuario).
- Prueba (1.6.155, S22 Ultra, sesión f2dc38ee, 4,5 min, pantalla apagada 1 min 46 s): suite **323/323**.
  `baro.csv` 269 filas, una por segundo también con la pantalla apagada (ningún hueco > 1,5 s); el sensor dio
  ~10 muestras/s aunque se pidieron 5 (2683 recibidas, 2414 descartadas). `battery.csv` 8 filas: start, 4
  periodic (cada 60,0 s también con pantalla apagada), screen_off, screen_on, stop (la última). `current_now_ua`
  entre −257 y −1959: en este Samsung parece venir en mA, no en µA (se guarda crudo, R-4). `gps_fused` sin huecos
  > 1,5 s. 0 errores; `meta.json` cuadra con los archivos.

## 2026-11-24 — Spec 008 · T-03 `gps_fused.csv` (hecha, 310/310)
- `RawFusedRecorder` (Kotlin puro): abre `gps_fused.csv`, una fila por posición de cada resultado con la misma hora
  de llegada y `batch_index`/`batch_size`, `source_started`/`source_error`/`location_available` (detalle `true`/`false`)
  y contadores. `RawFusedSource` (Android): petición propia alta precisión 1000/500 ms, distancia 0, sin lotes ni
  espera, callback en el hilo «RawLog»; cada campo con su `hasX()`; `isMock`/`isFromMockProvider`.
- `RawSessionLogger`: arranca la fuente al abrir la sesión (solo con el interruptor encendido) y la quita en todas
  las paradas antes de `session_stop`; `meta.json` gana `raw_gps_params` y `fused`. Línea «Fused: petición quitada».
- `plan.md` §4.1 con los detalles. Tests +9 (`RawFusedRecorderTest`) → suite esperada **310**. Sin compilar ni
  commit. Sin tocar `GpsManager`, Room, `NavGraph.kt`, servicios, `SensorManager` ni Gradle.
- Prueba 1 (1.6.153, S22 Ultra, sesión f04787cd, 6,1 min): suite 310/310; 532 posiciones, 0 errores,
  ningún hueco > 1,5 s, lote siempre 1; parado y en pausa sigue escribiendo (Room 0 en esos tramos); rumbo vacío
  en 67 filas (parado), nunca 0; petición quitada al detener. **A5 dudoso:** en marcha Room recibió 82,5 puntos/min
  y 76 % de intervalos < 0,9 s, frente a ~68/min y ~37 % en las rutas del 22 y 23-11 sin esta petición (R-1).
  Falta la misma prueba con el interruptor apagado para confirmarlo.
  Prueba 2, mismo guion con el interruptor apagado (sesión bf552a55): sin carpeta nueva (R2 bien). Room en marcha
  72/min y 49 % < 0,9 s, frente a 82,5/min y 76 % con el interruptor encendido. Andando (~1,3 m/s): ~1,05 puntos/s
  apagado frente a ~1,2 encendido (+14 %). A ~3 m/s: igual (~1,55/s en los dos). **R-1 confirmado a paso de
  andar:** la petición propia hace que la app reciba más puntos.
- Decisión del usuario: se queda la petición **activa** (mide lo que el móvil da a una petición propia de 1 s sin
  distancia mínima, como TrackCan; en pasivo no se distinguiría un corte del móvil de uno de la petición de
  Tabata). Efecto aceptado: R8, plan §8 R-1 y `meta.json` (`observer_effect`). T-03 marcada `[x]`, commit.

---

## 2026-11-24 — Spec 008 · T-02 interruptor, registrador y eventos (hecha, 301/301)
- `plan.md` §3.1 fija los detalles: cada llamada lleva el nombre del servicio (los dos pueden estar vivos porque
  Config enlaza `WorkoutService`); pausa/reanudación/parada solo del servicio de la sesión; motivos `user`,
  `completed`, `service_destroyed`, `replaced`; estado de partida con `,initial`; eventos vaciados al instante;
  un hilo «RawLog» por sesión.
- Código: `RawLogSettings` (preferencias `raw_log`, apagado por defecto) + interruptor «Registro bruto (pruebas)»
  en Config (al final, en vertical y en la columna izquierda en horizontal). `RawSessionCore` (Kotlin puro:
  carpeta, `events.csv`, reglas por servicio, `write_error`, filas por archivo). `RawSessionLogger` (hilo,
  receptores de pantalla/Doze/Doze ligero/ahorro, permisos, `meta.json` con `.tmp` + renombrar, Logcat «RawLog»).
  `AppVisibilityTracker` registrado en `TabataApp` (girar la pantalla no cuenta como salir).
- Servicios: una línea en `onCreate`, `start*`, `pause*`, `resume*`, `stopRide`/`finishWorkout` (Tabata solo con
  GPS) y `onDestroy` (antes de `super`); nuevos `onTaskRemoved`/`onTrimMemory` que llaman a `super` y anotan.
  Sin tocar Room, Gradle, `NavGraph.kt`, `GpsManager`, `SensorManager` ni `START_NOT_STICKY`.
- Tests +17 (`RawSessionCoreTest`) → suite esperada **301**. Sin compilar ni probar (lo hace el usuario). Sin commit.
- Suite del usuario **301/301** (RawSessionCoreTest 17/17).
- Prueba en S22 Ultra (1.6.149, Android 16): dos Rutas Libres. Apagado → sin carpeta. Encendido → una carpeta con
  `events.csv` (16 filas: `service_created`, `session_start`, 7 `,initial`, pausa, reanudación, app a segundo
  plano, pantalla off/on, app delante, `session_stop reason=user`) y `meta.json` completo, 0 errores. Logcat igual.
- Cambio pedido tras la prueba: el interruptor está ahora en **dos sitios con el mismo ajuste** — Ruta Libre (pastilla
  «Registro bruto», solo antes de Iniciar; vertical bajo «PREPARADO», horizontal bajo el cronómetro) y Config del
  Tabata (tarjeta). Componente común `ui/components/RawLogToggle.kt` con su `RawLogToggleViewModel`;
  `ConfigViewModel` vuelve a como estaba. R1 en `spec.md`, `plan.md` §2 y `tasks.md` actualizados antes del código.
  Tabata con GPS sigue grabando si está encendido (decisión del usuario).
- Flecha atrás añadida en Config del Tabata (no la tenía desde el commit inicial): llama al «atrás» del sistema
  (`LocalOnBackPressedDispatcherOwner`), así que vuelve al inicio sin tocar `NavGraph.kt`.
- Usuario (1.6.151): suite 301/301 (confirmado en los XML), interruptor en los dos sitios a la par y flecha
  correctos. T-02 marcada `[x]`. Siguiente: T-03 (`gps_fused.csv`), solo cuando el usuario lo pida.

---

## 2026-11-24 — Spec 008 · T-01 formato y escritor (hecha, 284/284)
- Usuario aprobó `plan.md` (§10: `onTaskRemoved`/`onTrimMemory` solo anotan; borrar la carpeta con la sesión;
  prueba de pantalla apagada dos veces, sin excluir y excluyendo a mano del ahorro, sin botón para pedirlo).
  Rama `spec-008-raw-logging` desde la punta de la 007. Móvil: S22 Ultra (SM-S908B), corregido en notas y specs.
- T-01, paquete nuevo `rawlog/` sin conectar a nada: `RawCsvFormat` (`;`, punto decimal, sin notación
  científica, vacío y no 0 si falta), `RawRows` (filas y cabeceras), `RawFileWriter` (búfer, vaciado a 5 s / al
  momento / al cerrar, nunca lanza, avisa una vez), `BaroDecimator` (mínimo 950 ms por hora del sensor),
  `RawLogExporter` (tamaño, zip, borrado; rechaza ids no seguros).
- Tests +40 (5 clases) → suite esperada **283**. Sin compilar (lo hace el usuario). Sin tocar Room, Gradle,
  `NavGraph.kt`, servicios ni `SensorManager`. Sin commit.
- Usuario compiló y pasó la suite: **283/283** en verde (leído en los informes XML de los tests).
- Decisiones tras T-01 (anotadas en `plan.md`): barómetro pedido a **200 ms** (con 1 Hz y retrasos de ±40 ms el
  filtro de 950 ms perdería muestras); fallo de almacenamiento solo como fila `write_error` en `events.csv` y línea
  en Logcat, nunca ventana; exportar no borra la carpeta (solo el `.zip` viejo de la caché, en T-05).
- +1 test (`zipping_keeps_the_session_folder_untouched`) → **284/284** en verde (usuario y XML). T-01 marcada y
  commit en `spec-008-raw-logging` (1.6.147).

---

## 2026-11-24 — Spec 008 · Registro en bruto: spec, plan y tareas (pendiente de aprobar `plan.md`)
- Pedido del usuario: guardar en archivos aparte (sin Room) GPS, barómetro, estado de la app y batería, sin filtrar,
  para estudiar el S22 en rutas reales (ideas para TrackCan). Creados `specs/008-raw-logging/` (`spec.md`,
  `plan.md`, `tasks.md`). Sin código.
- Comprobado en el código: no hay WakeLock (permiso declarado sin uso) ni gestión de Doze/ahorro; filtros de
  `GpsManager` como describió el usuario; `onDestroy` de los servicios no vacía el búfer de puntos; GPX con
  `<ele>0.0</ele>` inventado y `<speed>` fuera de norma (anotados, no se tocan). Ninguna prueba previa con la
  pantalla apagada (X-01 de la 006 sin marcar).
- Copia de BD del 2026-09-25: rutas más largas 4 238–5 385 filas; mediana entre filas 0,72–0,93 s, máximo
  10–348 s (los huecos largos no se distinguen de pausas con esa tabla).
- Pendiente del usuario: aprobar `plan.md`, los métodos `onTaskRemoved`/`onTrimMemory` que solo anotan, borrado
  de la carpeta con la sesión, rama y modelo del móvil. Sin commit, en la rama de la 007.

---

## 2026-11-22 — Spec 007 · Arreglos tras el paseo (pendiente de prueba)
- El usuario probó Ruta en un paseo (1.6.140) y pidió reparar dos fallos. Anotados antes del código (`spec.md`
  R2.1, R8.2, R10; `plan.md` §13; entrada propia en `tasks.md`). Fuera de T-06 y T-07.
- **Pulsómetro ajeno como HR2:** su canal ANT+ quedó "buscando" y el hueco siguió dando y grabando 142 fijo 36 min.
  Ahora: sin dato 3 s → el hueco no da valor (conserva el aparato); Ruta no graba pulso de más de 5 s; un canal
  ANT+ "buscando" más de 30 s se cierra y se vuelve a buscar. En la hoja, "No es mío" ignora esa señal (suelta su
  hueco, no se conecta ni se graba) hasta "Volver a usar" o cerrar la app.
- **Pulsómetro propio perdido:** "Reconectar" en Ruta y Tabata no reiniciaba las radios. Ahora sí (conserva huecos e
  ignoradas). La causa de la caída no se pudo ver: el Logcat del paseo ya no estaba; el volcado Bluetooth muestra
  una caída del Bluetooth a las 09:13 y llamadas por auriculares entre 10:10 y 10:44.
- Tests +6 → suite esperada **236**. Sin compilar (lo hace el usuario). Sin tocar Room, Gradle ni `NavGraph.kt`;
  `SensorManager` solo añade funciones (contrato anotado en la spec). Sin commit.
- Abierto (decide el usuario): reinicio automático de radios.
- **Después, R11 (aprobado por el usuario: "Sí, así"):** un pulsómetro o cadenciómetro sin guardar ya no entra solo en
  ningún hueco. Tras 15 s oyéndose sale arriba, en cualquier pantalla, "¿Es tuyo?": "Sí, usar" lo guarda para
  siempre; "No es mío" lo ignora. Si deja de oírse, el aviso se quita y su canal ANT+ se suelta a los 30 s. Las
  bandas propias aún sin guardar preguntarán una vez. Aviso arriba y no abajo: abajo tapaba Pausa/Detener.
  `spec.md` R11, `plan.md` §14. Tests +7 → **243/243 en verde** (1.6.143, 17:39); falta la prueba con bandas. `MainActivity` dibuja el aviso; `NavGraph.kt` sin
  tocar.

---

## 2026-11-21 — Spec 007 · Arreglos tras la prueba parcial de T-06 (pendiente de prueba)
- El usuario pidió terminar los pendientes menores mientras él prueba T-06. Anotados antes del código
  (`spec.md` R3.1, `plan.md` §12, entrada propia en `tasks.md`). Fuera de T-06 y T-07; T-06 sigue `[ ]`.
- **2.ª banda sin espera de 30 s (R3.1):** al comparar valores, una señal ya agrupada en la sesión solo se compara
  con su pareja; ya no hace de rival (con dos bandas en el mismo pecho daba empate). El recuento para guardar
  para siempre no cambia. Misma regla en cadencia.
- **Ruta horizontal, página 3:** separaciones más pequeñas (8 → 4 y 6 → 4 dp) para que quepa la 3.ª fila; el
  margen del indicador de páginas no se toca.
- **Config:** salir ya no deja "Error crítico en collector" (era la cancelación normal).
- **Visto al limpiar:** el aviso "Batería baja en HRx" no salía en Tabata ni Ruta desde T-04/T-05 (nadie leía las
  baterías). `BatteryLowWarnings` las vuelve a leer. Borrado `rememberSensorBatteries` (sin uso).
- No hecho (decide el usuario): acortar la pausa de 15 s entre búsquedas ANT+.
- Tests +3 → suite esperada **230**. Sin compilar (lo hace el usuario). Sin tocar Room, Gradle, `NavGraph.kt`,
  servicios ni contrato de `SensorManager`. Sin commit.

---

## 2026-11-21 — Spec 007 · T-06: hoja "Dispositivos" + `SensorBar` programadas (pendiente de prueba)
- El usuario aprobó `plan.md` §11 («Aprobado, sigue»). Código hecho; sin compilar ni instalar (lo hace el usuario).
- Sensores (solo se añade): señales vistas con su aparato y hueco (`VisibleSignal`, `signals` en los hubs),
  "no son el mismo aparato" (`unlinkSession` + `block` en el registro). Arreglo: tras separar, el asignador ya no
  vuelve a juntar ANT+ y BLE (ni relevo ni espera de 30 s con parejas bloqueadas).
- Nuevo `ui/devices/` (hoja, ViewModel y lógica pura de tarjetas y modo guiado) y `ui/components/SensorBar.kt`.
  La barra común sustituye a las de Home, Config, Tabata y Ruta; tocarla abre la hoja, la flecha reconecta.
- Notas (`plan.md` §11.9): en Home no sale el aviso de "sesión en curso"; Tabata muestra GPS verde/gris (no
  "buscando"); la barra compacta de Ruta en horizontal mantiene su tamaño.
- Tests nuevos: 18 → suite esperada 227. Sin tocar Room, Gradle, `NavGraph.kt` ni el ciclo de vida de los
  servicios. Página 3 de Ruta horizontal sin tocar (menor pendiente). Nada marcado `[x]`. Sin commit.
- Falta: prueba del usuario con la evidencia de `plan.md` §11.8.
- **Prueba parcial 1.6.138 (18:45–18:52):** suite **227/227**. Logcat: hoja abierta/cerrada en Home, Config,
  Tabata y Ruta; renombrar (Decathlon → "…_SER") y hueco fijo HR1 (XOSS) guardados; tras Reconectar, "XOSS ocupa
  su hueco guardado". Captura 18:52: HR1 y HR2 en ANT+ con batería. Sin errores ni cierres.
- ANT+ "tarda": de 18:45 a 18:49 el lápiz USB ANT+ no estaba (`ADAPTER_NOT_DETECTED`; `USB_DEVICE_ATTACHED` a
  las 18:49:24). Luego: xoss ANT+ entra en HR1 en ~15 s (se agrupa por valores). Decathlon ANT+ (8298) se agrupó
  en 14 s, pero Reconectar (18:49:58) borró la agrupación de sesión; la 2.ª vez esperó los 30 s y entró por "ANT+
  preferente" (~57 s desde Reconectar). Causa: las dos bandas en el mismo pecho dan casi el mismo pulso y la
  comparación por valores (`PairingPolicy`) ve empate, porque también cuenta el BLE de la XOSS ya agrupado en la
  sesión. No es de T-06. Remedio sin código: unir cada banda en la hoja (queda guardada y entra sin espera).
- Ruido previo, no de T-06: `ConfigViewModel … Error crítico en collector` con `JobCancellationException` al salir
  de Config (ya salía en la 1.6.137).
- El usuario sigue la prueba mañana (orden en `traspaso.md` → "Siguiente"). Commit de T-06 hecho a petición del
  usuario, con T-06 aún `[ ]`. Relevo de hilo: texto dado en el chat.

---

## 2026-11-21 — Spec 007 · T-06: plan de la hoja "Dispositivos" + `SensorBar` (aprobado)
- Leídos AGENTS, constitución, spec/plan/tasks/traspaso y código de Home, Config, Tabata, Ruta, hubs y registro.
- `plan.md` §11 escrito (datos para la hoja, arreglo de "separar" en el asignador, hoja, barra común, tests,
  evidencia). `spec.md` Restricciones: T-06 amplía `SensorManager` (`hrSignals`, `cadenceSignals`, `unlinkSession`).
- Visto en el código: tras separar, el asignador podía volver a juntar ANT+ y BLE en la sesión (relevo y espera
  de 30 s no miran parejas bloqueadas) → arreglo propuesto en §11.2.
- Sin código. Esperando aprobación del usuario.

---

## 2026-11-21 — Spec 007 · Prueba 1.6.132 y arreglos de Ruta en horizontal (validados con la 1.6.134)

### Prueba del usuario (1.6.132, instalada 17:54:44)
- Tests (17:53): 209/209 verdes, ya tras el cambio del recuadro de color.
- Logcat: sin cierres ni errores. ANT+ no respondió en toda la prueba (ADAPTER_NOT_DETECTED cada 15 s); HR1
  XOSS y HR2 Decathlon por BLE → recuadros azules, correcto.
- Capturas: Ruta página 1 vertical y horizontal con tarjeta partida HR1 | HR2 y recuadro azul; página 3
  vertical con "Pasos/min" (7 ppm) sin cadenciómetro (R7.2 bien).
- Fallos vistos: (1) página 3 en horizontal: botones parar/vuelta/pausa encima del indicador de páginas y
  última fila de la rejilla cortada; (2) barra compacta de Ruta en horizontal con puntos, sin recuadro (R6.1).
- Visto, de la spec 006 (no se toca sin pedirlo): en la página 3 en vertical el título "Vuelta manual M1" queda
  bajo la flecha de volver.

### Hecho (aprobado por el usuario)
- `spec.md` R6.1 y `plan.md` §8/§10 actualizados antes del código.
- `LandscapeLapsPage`: botones al pie de la columna izquierda (como la página 1); columna derecha con
  `PAGE_INDICATOR_CLEARANCE`; botón "NUEVA VUELTA" 44 dp; casillas 22 sp, relleno 5 dp.
  Columna izquierda: huecos, estado, tiempo (52 sp) y última vuelta en un bloque desplazable; botones fijos abajo
  (con una vuelta cerrada la franja crece y, si no, recortaría los botones).
- `CompactSensorRow` usa `SensorSlotBadge` (texto `slotSignalColor`, sin batería); `SensorSlotBadge` gana
  `showBattery = true` por defecto.
- Sin tocar Room, Gradle, `NavGraph.kt`, servicios ni lógica. Tests sin cambios (suite esperada 209).
- Falta: compilar, instalar y capturas de página 3 en horizontal (sin y con una vuelta manual cerrada),
  página 1 en horizontal con pasos > 0, Tabata con el recuadro y, si ANT+ responde, un recuadro verde en Ruta.

### Prueba del usuario (1.6.134, instalada 18:07:24)
- Tests (18:06): 209/209 verdes. Logcat sin cierres; ANT+ otra vez sin responder (ADAPTER_NOT_DETECTED), HR1 y
  HR2 por BLE.
- Página 3 horizontal: botones a la izquierda, indicador libre, "Pasos/min" 57 ppm. La 3.ª fila se ve con su
  título pero el borde de abajo de las casillas queda recortado unos dp bajo "NUEVA VUELTA" (menor).
- Página 1 horizontal con pasos (38): franja Pasos / Pasos/min / Zancada encima del indicador, sin solaparse.
- Barra compacta horizontal con HR1/HR2 en recuadro azul; no toca la flecha de volver.
- Tabata: HR1/HR2 en recuadro azul (BLE) con batería.
- Sin ver: página 3 horizontal con una vuelta cerrada; recuadro verde ANT+ en Ruta/Tabata (ANT+ no respondió;
  verde visto en Config en la 1.6.130).
- El usuario confirma (ANT+ ya se veía bien antes) → `[x]` en `tasks.md` para los tres arreglos (§8, §9, §10).
  Siguiente: T-06 cuando el usuario lo diga. Sin commit. Nada marcado `[x]` aún. Sin commit.

---

## 2026-11-21 — Spec 007 · Ruta: un pulsómetro → tarjeta grande; cadencia o pasos/min (pendiente de prueba)

### Contexto
Peticiones del usuario antes de T-06 (traspaso "Siguiente"). Sin compilar ni instalar.

### Hecho
- `spec.md` R7.1 (tarjeta única con un pulsómetro) y R7.2 (casilla "Cadencia" o "Pasos/min"); `plan.md` §9;
  `tasks.md` actualizado. T-06 sin empezar.
- Decisión del usuario (página 3): no se añade casilla; la misma casilla dice "Cadencia" (rpm) con cadenciómetro
  y "Pasos/min" (ppm de la vuelta) sin él. El valor ya era así; cambia el título (`CurrentLapView.cadenceLabel`).
  Los ppm salen a partir de 10 s de vuelta (sin cambios).
- `SlotStatus.fresh` (nuevo, por defecto `false`): el hueco tiene dato reciente. Hacía falta porque
  `connected` y `FreeRideStats.heartRate*` siguen "vivos" ≈ 14 s tras quitar una banda.
- Nuevo `util/laps/HeartRateCardPolicy` (+ test, 5): única con un solo hueco fresco, partida con dos; sin ninguno
  se queda como estaba; de única a partida espera 8 s (un dato suelto no la parte), el resto 2 s.
- `FreeRideScreen.MetricsGrid` (vertical y horizontal): `SingleSlotCard` con el número hasta 96 sp y hueco +
  señal + batería en una línea. Log `FreeRideScreen: Ruta: tarjeta de pulso única HR1/HR2 / partida HR1 | HR2`.
- Tests: +1 `DualSlotAllocatorTest`, +5 `HeartRateCardPolicyTest`, +1 `CurrentLapModelTest` → suite esperada 209.
- Sin tocar Room, Gradle, `NavGraph.kt` ni el ciclo de vida de los servicios.

### Prueba del usuario (1.6.128, instalada 16:17:11)
- Tests (16:16): 209/209 verdes (`HeartRateCardPolicyTest` 5/5, `CurrentLapModelTest` 10/10,
  `DualSlotAllocatorTest` 12/12).
- Una banda (xoss, ANT+): HR1 asignado 16:17:26.1 → `Ruta: tarjeta de pulso única HR1` 16:17:29.7. Captura:
  tarjeta única "88 bpm" con HR1 + ANT+. Sin cierres de la app.
- Visto: al arrancar, `Registro: 0 aparatos` (sin aparatos guardados).
- Dos bandas (xoss HR1 + Decathlon 8298 HR2, ANT+): HR2 asignado 16:19:04.4 → partida 16:19:12.4 (espera 8 s).
  Quitada la Decathlon: BLE "sin contacto" 16:19:58.7, ANT+ "sin latidos nuevos" 16:20:01.0 → única HR1
  16:20:07.1. Puesta otra vez: ANT+ "latidos de nuevo" 16:20:25.6 → partida 16:20:35.3. Un cambio por paso, sin
  parpadeo (HR2 pasó un momento por su BLE al reconectarse y la tarjeta no se movió). Capturas: partida HR1 | HR2
  con ANT+ y batería, parada y en ruta.
- Con esto queda vista también la parte ANT+ de los arreglos menores (§8, "sin latidos nuevos").
- Falta: página 3 ("Pasos/min" / "Cadencia") y horizontal (incluida la página 1 con pasos de §8).
- Propuesta nueva del usuario (16:2x): quitar el texto ANT+/BLE y marcar la señal con un recuadro de color
  alrededor de HR1/HR2/C1/C2 (verde ANT+, azul BLE). Aprobada y hecha (ver abajo).

### Señal por recuadro de color (pendiente de prueba)
- `spec.md` R6.1, `plan.md` §10, línea nueva en `tasks.md`.
- Solo `ui/components/SensorSlotBadge.kt`: el nombre del hueco va dentro de un recuadro (borde 1,5 dp + fondo
  al 15 %) verde ANT+ / azul BLE; sin señal, borde transparente con el mismo hueco (no salta al conectar). Fuera
  la etiqueta de texto "ANT+"/"BLE" (`ProtocolBadge` borrado, no tenía más usos; queda `protocolColor()`).
  Lector de pantalla: "HR1, ANT+" / "HR1, sin señal". Batería igual.
- Afecta a la vez a Tabata, Config y Ruta (barra y tarjetas) sin cambiar sus llamadas; Home lo heredará en T-06.
- Prueba 1.6.130 (16:28): Config bien (HR1/HR2 en recuadro verde, ANT+). Logcat sin errores; HR1 BLE → ANT+ a
  los 15 s, caída breve a BLE a las 16:29:02 y vuelta a ANT+ a los 3 s. Los tests no se han vuelto a pasar tras el
  cambio (últimos: 209/209 de las 16:16). Falta: tests y capturas de Tabata y Ruta.

### Traspaso
- `traspaso.md` reescrito: "Siguiente" = cerrar con evidencia los tres arreglos previos (§8, §9, §10) y luego
  T-06 cuando el usuario lo diga. Sin commit (el usuario no lo ha pedido).

---

## 2026-11-21 — Spec 007 · Arreglos menores antes de T-06 (validados en parte)

### Contexto
T-01…T-05 validadas (1.6.120). El usuario pidió empezar por los "pequeños fallos detectados" (pendientes vistos
en T-04/T-05) antes de T-06. Sin compilar ni instalar.

### Hecho
- `spec.md` R2.1 (sin valores congelados al quitar una banda); `plan.md` §8; nota en `tasks.md`. T-06 sin empezar.
- `HeartRateHub`: un dato ANT+ solo cuenta si el contador de latidos ha cambiado en los últimos 3 s
  (`AntBeatWatch`); sin latidos, la señal deja de ser fresca a los 5 s y el hueco pasa a BLE o se apaga. El
  dato BLE con "sin contacto con la piel" (bits de banderas 0x2A37) se descarta, solo si esa conexión ya dijo
  antes "con contacto" (`BleContactWatch`; una banda que nunca activa el aviso sigue como antes). Logs
  `💓 … sin latidos nuevos` / `latidos de nuevo` / `sin contacto con la piel` / `contacto de nuevo`.
- Nuevo test `HrStaleValueTest` (8 tests): suite esperada 202 (194 + 8).
- `FreeRideScreen`: rejilla de tarjetas extraída a `MetricsGrid` (vertical y horizontal); en horizontal la
  columna derecha ya no se desplaza y deja 56 dp abajo para el indicador de páginas; la franja de pasos queda
  encima.
- "Lápiz" de Config: el usuario confirma que es su S Pen (Air command), imprescindible en su móvil y ajeno a la app.
  Descartado como fallo: no se toca.
- Visto: el móvil conectado es 1440×3088 a densidad 600 (384×823 dp) y ahora sale en `adb devices` como
  `R3CTA0JHTEZ` (el inalámbrico aparece "offline").

### Prueba del usuario (1.6.123, instalada 15:23:54)
- Tests: 202/202 verdes (`HrStaleValueTest` 8/8).
- Ruta 2dd852b4 con dos bandas, las dos por BLE: ANT+ dio `ADAPTER_NOT_DETECTED` toda la prueba.
- Al quitar la Decathlon (HR2): último valor 15:24:32.9 y a las 15:24:33.8 "sin contacto con la piel, no se usa
  su valor". Desde ahí, solo HR1. El valor congelado por BLE queda resuelto.
- Visto: la banda quitada se desconecta y reconecta sola (15:24:47 / 15:24:49) y en la conexión nueva pasó **un**
  valor suelto (70 bpm), porque esa conexión aún no había visto "con contacto". Sin importancia práctica.
- Sin probar: la parte ANT+ ("sin latidos nuevos") y las capturas de Ruta (horizontal con pasos y vertical tras
  `MetricsGrid`).

### Peticiones nuevas del usuario (para el hilo siguiente; formalizar antes en spec/plan)
- Ruta página 1: si solo hay **un** pulsómetro con señal (p. ej. se quitó una de las dos bandas), una sola
  tarjeta de pulso con el número lo más grande posible. Con dos, HR1 | HR2 como ahora.
- Ruta página 3 (vueltas): falta la **cadencia de pasos** (pasos/min, no la de bici) en la vuelta en curso;
  cree que hay hueco para otra casilla. Ahí le da igual que se vean los dos pulsos.

---

## 2026-11-21 — Spec 007 · T-05: Ruta Libre separada (validada)

### Contexto
T-04 validada (1.6.117). El usuario pidió empezar T-05 sin compilar ni instalar.

### Hecho
- `plan.md` §7 "Detalle (T-05)" anotado antes del código.
- Nuevo `util/laps/DualSlotSamples.kt` (+ `DualSlotSamplesTest`, 7 tests): lecturas por hueco; "hueco principal"
  = HR1/C1 y, si no tiene lecturas, HR2/C2.
- `FreeRideService`: `FreeRideStats` con `heartRate2`, `avgHeartRate2`, `maxHeartRate2`, `isHr2Connected`,
  `cadence2`, `avgCadence2`, `isCadence2Connected`, `cadence2Active`. Antes HR1 y HR2 se mezclaban en las medias
  de ruta y vuelta; ahora van separadas. Escucha C2 (antes no). Vigilante de cadencia por hueco. Vueltas y
  Room siguen con un solo valor (el del hueco principal); la sesión guarda HR2 aparte como ya hacía Tabata.
- `FreeRideScreen`: tarjeta de pulso partida HR1 | HR2 y, si emite alguna cadencia, C1 | C2 (si no, ritmo);
  cada mitad con hueco + ANT+/BLE + batería. Vuelta en curso con "HR1" y "HR2". Barra superior con GPS y los 4
  huecos; en horizontal, punto por hueco.
- Sin tocar Room, Gradle, `NavGraph.kt`, ciclo de vida del servicio, Home ni `SensorBar` (T-06).

- Primera compilación falló: `TabataColors.HrCyan` es privado de `WorkoutScreen`; Ruta usa su propio
  `HR2_COLOR` (mismo cian).

### Validación (1.6.120, instalada 15:04)
- Tests (15:03): 194/194 verdes (187 + 7 de `DualSlotSamplesTest`), 0 fallos, 0 errores.
- Logcat: sin cierres de la app. Ruta d43a75d0 15:05:34–15:07:23; HR1 = xoss y HR2 = Decathlon 8298, ambas por
  ANT+ (~4 lecturas/s cada una); C1/C2 escaneando sin aparato. El "Conectado a" cada segundo ya salía antes.
- BD (copia por `run-as`): sesión con avg/max/min HR1 80/93/67 y HR2 80/92/72; `sensor_readings` 108 filas,
  HR1 media 80,6 (68–93) y HR2 81,4 (72–92): cada banda con lo suyo, sin mezclar.
- Capturas: vertical página 1 (barra GPS + 4 huecos con ANT+ y batería, refrescar visible; tarjeta HR1 | HR2;
  ritmo sin cadencia), página 3 (casillas HR1 y HR2) y horizontal páginas 1 y 3: bien.
- No probado: vueltas (0 cerradas en la prueba), C2 y cadencia real (sin sensores de cadencia).
- Visto: en horizontal la franja de pasos queda bajo el indicador de páginas (ahora la tarjeta HR es más alta;
  la columna se desplaza).

---

## 2026-11-21 — Spec 007 · T-04: hueco y señal en Tabata y Config

### Contexto
T-01…T-03 validadas (1.6.113). El usuario pidió empezar T-04 sin compilar ni instalar.

### Hecho
- `plan.md` §7 anotado antes del código: ampliación del contrato de `SensorManager` y detalle de T-04.
- `SensorManager`: `hrSlotStatus(slot)` / `cadenceSlotStatus(slot)` (solo lectura; no arrancan los sensores).
- Nuevo `ui/components/SensorSlotBadge.kt`: `ProtocolBadge` (sale de `WorkoutScreen`), `SensorSlotBadge`
  (hueco + ANT+/BLE + batería), `SensorSlotsViewModel` + `rememberSensorSlots()`, `SlotStatus.signalState`.
- Tabata: panel de métricas con señal y batería desde `SlotStatus` (el número sigue saliendo del servicio); chips
  superiores sin icono, punto verde/naranja/rojo por hueco; la barra deja 44 dp a la flecha de volver (tapaba HR1).
- Config: HR1 HR2 / C1 C2 en rejilla 2×2 con valor, señal y batería; 0 rpm con señal se ve "0".
- Sin tocar `WorkoutService`, Home (usa `BleScanStatus`, se queda igual hasta T-06), Room, Gradle, `NavGraph.kt`.

### Validación (1.6.117, instalada 14:25)
- Logcat: sin cierres. Una banda dual (xoss 56551 / XOSS_X2P_842983) → HR1 por ANT+; paso a BLE 9 s y vuelta a
  ANT+ sin cambiar de hueco. Tabata en marcha 14:26–14:28 sin errores de la app (el
  `JobCancellationException` de `ConfigViewModel` al pulsar INICIAR ya salía antes: su `catch` lo registra).
- Tests (14:29): 187/187 verdes, 0 fallos, 0 errores.
- Capturas del usuario (Tabata vertical en Preparado y Calentamiento, horizontal en Trabajo): HR1 ya no queda
  bajo la flecha; punto verde en HR1 y naranja en HR2/C1/C2 (sin aparato); panel con "HR1 ANT+" verde y
  batería 100 %; huecos vacíos con "--". Bien en las tres.

- Capturas 14:35–14:41 con dos bandas: Config muestra "73 HR1 ANT+ 100 %" y "77 HR2 ANT+ 100 %", C1/C2 "--";
  Tabata con HR1 y HR2 por ANT+ y batería cada uno. HR1 = XOSS X2P, HR2 = Decathlon Dual HR (ANT+ 8298).
- Pregunta del usuario: la línea azul (HR2) sale más "ruidosa" que la amarilla. Análisis de `sensor_readings`
  (sesión 489fe1df, 14:38–14:41, copia de la BD por `run-as`): salto medio por segundo HR2 1,21 / 1,86 / 0,93
  frente a HR1 0,82 / 0,69 / 0,42 en los tres tramos; tras intercambiar la posición de las bandas el ruido sigue
  en la Decathlon → es la banda, no la posición ni la app (las dos van por el mismo código ANT+, sin filtro; el
  valor lo calcula cada banda). La diferencia de nivel (+5 bpm sentado) bajó a −1 bpm al final (contacto/postura).
- Visto de paso: al quitarse una banda, ANT+ sigue mandando el último valor ~10–20 s (HR1 fijo en 83, HR2 en 70)
  antes de apagarse. No es de T-04.

### Cierre
- T-04 marcada `[x]` en `tasks.md` con el visto bueno del usuario; `traspaso.md` al día.

### Pendiente
- Commit de T-04 cuando el usuario lo pida (incluye `version.properties`).
- Siguiente: T-05 (Ruta Libre separada), solo cuando el usuario la pida.

---

## 2026-11-21 — Spec 007 · T-03: prueba real 1.6.111 y arreglo del tirón ANT+

### Contexto
El usuario probó la 1.6.111 (T-03) con las dos bandas; no tiene los cadenciómetros a mano. Logcat leído por adb.

### Visto
- Dos bandas en HR1/HR2 por ANT+ con la búsqueda compartida; HR2 pasó de BLE a ANT+ en 16 s sin cambiar de hueco.
- Tirón de ~1 s cada 30 s: el cierre de la búsqueda ANT+ (`MultiDeviceSearch.close()`) bloqueaba el hilo principal.
- Al arrancar, ADAPTER_NOT_DETECTED durante 1–2 min (también antes de T-03): por eso una banda tarda en pasar a ANT+.
- Ruta: un solo "HR" y una cadencia → T-05. Detalle de sesión sin C2 → fuera de alcance (Room).

### Hecho
- `plan.md` §4 anotado. `AntRadio`: cierre en segundo plano y en orden; `awaitClosed()` antes de abrir otra
  búsqueda y antes de `requestAccess` en `HeartRateHub` y `CadenceHub`.

### Validación (1.6.113)
- Suite 187/187 verde (22 clases). Logcat: el cierre de la búsqueda ya no bloquea el hilo principal; ANT+ a
  los 3 s del arranque; dos bandas en HR1/HR2 por ANT+; un corte ANT+→BLE de 14 s en HR2 sin cambiar de hueco.
- T-02 y T-03 marcadas `[x]`. A T-07: cadencia real y HR2 apagado en Home al quitar una banda.

### Pendiente
- Commit `7ccad3a` hecho a petición del usuario. `traspaso.md` reescrito para empezar T-04 en un hilo nuevo
  (punto de partida: `SlotStatus` aún no expuesto en `SensorManager`; Tabata con `ProtocolBadge` propio; Config
  solo HR1/C1; flecha de volver tapa HR1 en Tabata).

---

## 2026-11-21 — Spec 007 · T-03: cadencia (CadenceHub y radio ANT+ compartida)

### Contexto
T-02 con prueba real OK y el arreglo de batería ya en el commit `9c89ebb` (falta compilarlo). El usuario pidió
empezar T-03 sin compilar ni instalar.

### Hecho
- `plan.md` §4 ampliado antes del código: 0 rpm válido, emparejado con ceros, radio ANT+ compartida.
- `sensor/AntRadio.kt`: una única búsqueda ANT+ para pulso y cadencia (la búsqueda ocupa la radio; dos
  búsquedas a la vez se pisaban). `HeartRateHub` pasa a usarla.
- `sensor/CadenceHub.kt` (espejo de `HeartRateHub`) + `sensor/CscParser.kt`. C1/C2 con las mismas reglas de
  huecos que HR1/HR2; parado = 0 rpm sin desconectar.
- `PairingPolicy`: solo ceros no empareja por valores (evita juntar dos cadenciómetros distintos parados).
- `SensorManager` queda como fachada (contrato igual). Borrado `BleManagers.kt` y todo el código viejo de
  cadencia y autoconexión (≈2 400 líneas). Room sin tocar.
- Tests: `CadenceSlotAllocatorTest`, `CadencePairingTest`, `CscParserTest`.
- Primera pasada de la suite (usuario): los tests nuevos de cadencia OK; fallaba uno de T-02
  (`una ANT caida un momento no cede su hueco…`). Causa: la cuarentena de 30 s, al cumplirse sin hueco libre,
  se reiniciaba, y el aparato nunca llegaba a usar el hueco que quedaba libre. Corregido en
  `DualSlotAllocator.assignPending` (la espera se borra solo al dar hueco).

### Pendiente
- Commit de T-03 (con el arreglo de cuarentena) hecho a petición del usuario; traspaso listo para hilo nuevo.
- Usuario: repetir la suite y prueba real (Logcat `🚴` y `💓`; el agente los lee por adb): un cadenciómetro (ANT+ y/o BLE) en
  C1; parar de pedalear → 0 rpm en ~3 s sin perder el hueco; dos cadenciómetros → C1 y C2; las dos bandas de
  pulso siguen conectando con la búsqueda compartida. Con eso, cerrar T-02 y T-03.

---

## 2026-11-21 — Spec 007 · T-02: reparto de huecos (DualSlotAllocator)

### Contexto
T-01 validada por el usuario: compila, suite OK y prueba real con dos bandas puestas una tras otra → HR1 y
HR2, las dos por ANT+. Esperaba ya la hoja de dispositivos (es T-06) y HR1/HR2 en Ruta (T-05); pidió seguir
con T-02. Pregunta abierta: abrir la hoja también tocando HR1/HR2/C1/C2 en Tabata (además de Home).

### Hecho
- `sensor/DualSlotAllocator.kt` (lógica pura, común a pulso y cadencia): sale de `HeartRateHub.tick()` el
  reparto de huecos, la cuarentena, el relevo y la elección de fuente. Novedades:
  - Hueco preferido (lo asigna el usuario desde la hoja, T-06; T-02 no lo guarda solo). Reserva blanda.
  - ANT+ desplaza a BLE: con 2 aparatos ANT+ ningún hueco se queda en un aparato solo-BLE (en el mismo
    hueco). Un hueco ANT+ caído no pasa a un solo-BLE antes de 60 s (evita saltos en búsquedas ANT+).
  - `SlotStatus` por hueco (aparato, alias, señal, protocolo, valor, batería) → `HeartRateHub.slotStatus()`.
- `HeartRateHub`: usa el asignador; sin observadores para las radios a los 5 s pero recuerda los huecos
  55 s más (R9). `restart()` sigue siendo parada completa. Contrato de `SensorManager` intacto.
- `DeviceDirectory` (interfaz) en `SensorDeviceRegistry.kt`, implementada por `DeviceBook` y el registro.
- Tests: `DualSlotAllocatorTest` (dual en un hueco, caída/vuelta ANT+, dos bandas con BLE antes → ANT+,
  ANT caída no cede hueco, hueco preferido, reserva blanda, reanudar tras parar radios).

### Pendiente
- Usuario: compilar, pasar la suite de tests y prueba real (Logcat `💓`): dos bandas encendiendo antes los
  BLE; una banda dual en reposo solo en HR1; salir 20–30 s de las pantallas con sensores sin que cambien los
  huecos.

### Después (misma fecha)
- Commits: spec 006 T-11 en `spec-006-outdoor-laps`; spec 007 T-01/T-02 en la rama nueva
  `spec-007-dual-signal-devices`. Traspaso para hilo nuevo en `specs/007-dual-signal-devices/traspaso.md`.
- Decisión del usuario (R8.1–R8.3 en la spec): la hoja "Dispositivos" se abre tocando la barra de sensores en
  todas las pantallas (Home, Tabata, Ruta también en marcha, Config) con una barra común `SensorBar`; la
  flecha de refrescar sigue reconectando. Va en T-06.
- Prueba real de T-02 (usuario): ANT+↔BLE, dos bandas, poner y quitar → todo bien. Fallo: tras quitar una
  banda, Home seguía mostrando HR2 activo con batería. Causa: Home deduce HR2/C2 "conectado" de la batería
  y el asignador mantenía la batería de las señales del aparato aunque estuvieran desconectadas. Arreglo en
  `DualSlotAllocator.pickSource`: sin fuente → batería null; la batería prestada solo de señales conectadas.
  Test `aparato quitado deja el hueco sin bateria`. El estado real por hueco en Home sigue siendo T-06.

---

## 2026-11-21 — Spec 007 · T-01: aparatos de doble señal (registro genérico + emparejado seguro)

### Contexto
El usuario ve un solo pulsómetro en HR1 y HR2: la app detecta señales (ANT+ y BLE), no aparatos. Pide un
aparato = un hueco (HR1/HR2, C1/C2), ANT+ siempre preferente, ver hueco y señal en toda pantalla, que aguante
dos bandas a la vez y el mismo criterio para la cadencia. Decisiones: emparejado automático (solo si es seguro)
+ manual; gestión en hoja desde el bloque de sensores de Home; hueco fijo por aparato; Ruta con HR1/HR2 y
C1/C2 separados.

### Hecho
- Documentación: `specs/007-dual-signal-devices/{spec,plan,tasks}.md` (diagnóstico completo, 7 tareas).
- T-01 (código): `sensor/SensorDeviceRegistry.kt` sustituye a `HrDeviceRegistry.kt` — `DeviceBook` para pulso
  y cadencia, fichas de una señal, hueco preferido, manual manda, separar bloquea la pareja, formato v2 que
  migra el de la spec 003 (mismo archivo de preferencias). `sensor/PairingPolicy.kt`: guarda el vínculo solo
  si el nº ANT+ va en el nombre BLE o si durante 30 s solo se ven 1 ANT+ y 1 BLE sin pareja; si no, solo en
  la sesión (pareja mutua sin empate, también en reposo hasta 4 bpm). Al arrancar, el registro vuelca en
  Logcat (`💓🚴 Registro`) lo guardado, para detectar vínculos erróneos heredados de la spec 003.
- Conocido y anotado en T-02: con dos bandas indistinguibles los huecos aún pueden quedar en BLE (o
  BLE:A + ANT:A); no hacer todavía la prueba de dos bandas.
- `HeartRateHub`: solo cambian el tipo del registro y `detectTwins` (ahora usa `PairingPolicy`). Huecos,
  cuarentena y relevo sin tocar (T-02).
- Tests: `DeviceBookTest`, `PairingPolicyTest` (sustituyen a `HrDeviceBookTest`).

### Pendiente
- Usuario: compilar y `./gradlew test`. Siguiente tarea (T-02, huecos) solo tras su confirmación.
- Los cambios de la spec 006 (T-11, mapa) siguen sin confirmar en la rama `spec-006-outdoor-laps`; decidir si
  se confirman antes de abrir la rama `spec-007-dual-signal-devices`.

---

## 2026-11-21 — Ruta Libre: valor de Ritmo solapado en la ventana Métricas

### Contexto
Captura en exterior caminando: la celda «Ritmo» mostraba `10:15` partido en dos líneas encima de sí
mismo y la unidad `/km` en vertical letra a letra (el valor a 55 sp no cabía en media pantalla).

### Hecho
- `FreeRideScreen.LapMetricCardNoIcon`: el valor pasa a `BasicText` de una línea con
  `TextAutoSize.StepBased` (de 55 sp baja hasta 16 sp si no cabe); la unidad se mide primero y no se
  parte. Afecta a todas las celdas que usan esa tarjeta (Métricas y tablas de vuelta), solo si no caben.
- Lógica sin cambios (`CadenceDisplayPolicy`): con sensor de cadencia emitiendo → «Cadencia» en rpm;
  sin sensor o >5 s sin datos → «Ritmo» en min/km del GPS (caminar o correr). Validado por el usuario.
- Franja de pasos (Pasos · Pasos/min · Zancada) recortada en portrait: se veían los números pero no las
  etiquetas. `MetricsPage`: las 4 tarjetas van en un `BoxWithConstraints` con weight, la franja se mide
  antes y el tamaño del número de las tarjetas se calcula con el alto sobrante (28–55 sp). Etiquetas
  de la franja a 12 sp y más contraste. Landscape sin cambio de layout (ya tenía scroll).

### Estado
- Validado por el usuario en el S22 Ultra (portrait): celda Ritmo y franja de pasos se leen enteras.

---

## 2026-11-21 — Spec 006 · T-11 (R9): mapa en vivo sin zoom

### Contexto
Prueba en exterior: en la ventana Mapa, durante la actividad, el mapa queda a escala mundial y no deja
hacer zoom; en el resumen final el track se ve bien. El usuario pide ir fallo a fallo y con tests.

### Hecho
- Causa en código: `RealTimeGoogleMap` lanzaba `animate(newLatLng)` en cada fix (~1 s), que corta el
  pellizco en curso y conserva cualquier zoom alejado; +/- y logo tapados por la franja de métricas.
- Nuevo `util/map/MapFollowPolicy.kt` (+ `MapFollowPolicyTest`): no sigue mientras el usuario toca ni
  10 s después; luego centra con su zoom; si la cámara está en un zoom que el usuario no eligió
  (p. ej. mundial) restaura el suyo o 16 si nunca tocó.
- `FreeRideScreen`: `move` instantáneo según la política, detección de gesto/+/- por
  `cameraMoveStartedReason`, `contentPadding` inferior de 172 dp. Fuera `savedZoom`/`savedPosition`.
- Log temporal `MapDiag` (zoom al aparecer el mapa, zoom que deja el usuario, restauraciones) para
  confirmar la causa del zoom mundial en Logcat; retirar al validar.
- Spec R9 (RF-9.1…9.4) y tarea T-11 añadidas. Pager, `NavGraph` y `FreeRideService` sin tocar.

### Pendiente
- Usuario: compilar, `./gradlew test`, instalar y probar zoom durante una ruta; aportar Logcat `MapDiag`.
- Detectado y no tocado (fallo aparte): la etiqueta «Mapa» del indicador de páginas se solapa con el
  tiempo de la franja de métricas.

---

## 2026-10-10 — Spec 006: Ruta Libre (cadencia/ritmo, vueltas AUTO/MANUAL, tabla de vueltas)

### Contexto
Brief del usuario R1–R8 para la pantalla de actividad exterior con GPS. Sesión de
**análisis y planificación**: no se ha tocado código Kotlin.

### Hecho
- Creada `specs/006-outdoor-laps/` con `spec.md`, `plan.md` y `tasks.md` (T-01…T-09
  secuenciales e independientes + mejoras M-01…M-05 pendientes de aprobación).
- Hallazgos clave: las vueltas **nunca se persisten** (`insertLap` sin llamadas);
  numeración AUTO/MANUAL compartida; autolap pierde km si el GPS salta y mide ≈1,03 km;
  no existe ritmo en ningún sitio; la cadencia de sensor es de bici (rpm), los pasos
  salen del podómetro; Excel infiere AUTO/MANUAL por distancia 900–1100 m.
- Vuelta fantasma: hipótesis H1 (botón Vuelta bajo el dedo al pulsar Iniciar), H2
  (Excel), H3 (sin fix GPS). Se confirma con Logcat en T-02.

### Decisiones del usuario
- Q1: dos cadencias distintas — bici (sensor, rpm, en vivo) y carrera (pasos del podómetro,
  ppm, media por tramo/vuelta). Q3: sin hueco cadencia/ritmo en Tabata con GPS por ahora.
- Q4/R8: el pager de FreeRideScreen pasa a 4 ventanas (4ª = tabla de vueltas); botonera
  inferior con la vuelta manual fija en todas.

### T-10 (código escrito; SIN PROBAR en dispositivo)
- Petición del usuario tras probar T-09: la ventana 3 seguía mostrando «Historial de Vueltas» (colapsado, sin pasos a la
  vista). Ahora es el panel de la vuelta manual en curso: Vuelta · Tiempo · Distancia · Ritmo · Velocidad · FC · Pasos ·
  Cadencia · Desnivel+, más franja «Última vuelta» (tiempo, ritmo, FC, pasos). El historial se quita (vive en la ventana 4).
- `FreeRideStats` + `currentLapSteps` y `currentLapElevationGainM` (se refrescan cada segundo; `FreeRideService`
  sin cambios de ciclo de vida). Nuevo `util/laps/CurrentLapModel.kt` (+ `CurrentLapModelTest`).
- `LapHistoryList` queda sin uso en pantalla (se conserva el fichero; candidata a limpieza si el usuario lo aprueba).
- Pendiente: usuario compila, pasa la suite y prueba la ventana 3 (portrait y landscape) con una ruta con 1–2 vueltas.
- Checklist estructurado de pruebas en exterior (GPS + ANT+) para validar T-04…T-08 y T-10:
  `specs/006-outdoor-laps/checklist-pruebas-exterior.md`. El usuario va marcando y responde por fase.

### T-09 (validada por el usuario: compiló y probó, todo bien)
- Pager de 3 → 4 ventanas en `FreeRideScreen` (portrait y landscape): 1 Métricas · 2 Mapa · 3 Vueltas · 4 Tabla.
  Sin cambios en `NavGraph` ni en el ciclo de vida de `FreeRideService`.
- Nuevo `util/laps/LapTableModel.kt` (+ `LapTableModelTest`, incluye caso de 20 vueltas): celdas de la tabla; `--` sin
  dato; cadencia ppm (pasos ÷ min de esa vuelta), con sensor de bici se muestra rpm y nunca ppm; estilo R5.
- Nuevo `ui/freeride/LapTable.kt`: columna nº fija + 9 columnas con scroll horizontal compartido (un `ScrollState`
  para cabecera y filas) y scroll vertical independiente (`LazyColumn`). El relevo al pager en los bordes es el
  comportamiento por defecto de `horizontalScroll` (nested scroll): SIN VALIDAR en dispositivo.
- `PageIndicatorBar`: 4 entradas pulsables (toque = salto a la ventana).
- Botón de vuelta flotante fuera del pager en las ventanas Mapa y Tabla (las ventanas 1 y 3 ya tenían el suyo).
- `LapHistoryList` (ventana 3): nueva columna "Pasos".
- Plan B si el gesto es ambiguo: desactivar el swipe del pager solo en la ventana 4 y navegar con la barra.
- No se ha creado androidTest (no existe el módulo; M-04): el test de 20 vueltas es JVM sobre el modelo.
- Pendiente: usuario compila, pasa la suite y prueba T-04…T-09 juntas (especialmente: arrastrar la tabla en
  vertical y horizontal, relevo al pager en el borde izquierdo, toque en la barra de pestañas, botón de vuelta en
  Mapa y Tabla, tabla con ≥20 vueltas, landscape).

### T-08 (código escrito; SIN PROBAR en dispositivo)
- Nuevo `util/laps/SessionLapSummaryModel.kt` (+ `SessionLapSummaryModelTest`): por cada vuelta MANUAL, tiempo,
  distancia, ritmo medio, vel. media, FC media/máx, pasos, cadencia (ppm) y desnivel+; `--` sin dato (nunca 0);
  la cadencia ppm se omite si la fuente es `BIKE_SENSOR`; las AUTO no llevan resumen.
- Nuevo `util/laps/LapDuration.kt`: duración de la vuelta guardada = distancia ÷ vel. media (tiempo de ruta, sin
  pausas); 0 m → reloj de pared. Ahora también lo usa el Excel (antes: fin − inicio de reloj de pared, que
  incluía pausas) — afecta a la columna "Tiempo (s)" de la hoja Laps de T-06.
- `SessionDetailScreen`: nueva tarjeta `ManualLapsSummaryCard` ("Vueltas manuales (n)") tras las métricas GPS,
  visible solo si hay manuales. Usa `laps` que ya expone `SessionDetailViewModel` desde T-06 (sin cambios en el VM).
- Pendiente: usuario compila, pasa la suite y prueba T-04…T-08 juntas (finalizar ruta con 2–3 manuales y abrir el
  detalle desde el Historial; probar también una ruta antigua sin vueltas guardadas: no debe salir la tarjeta).

### T-07 (código escrito; SIN PROBAR en dispositivo)
- Q2 resuelta con la propuesta de la spec: `cadenceSource = BIKE_SENSOR` si el sensor de pedal emitió dentro de la
  ventana de la vuelta; si no, `PEDOMETER` si hay pasos; si no, `NONE`.
- Nuevo `util/laps/LapBlockMetrics.kt` (+ `LapBlockMetricsTest`): pasos y desnivel de la ventana = diferencia de
  contadores acumulados (`BlockCounters`); `cadencePpm(steps, duración, fuente)` = pasos ÷ minutos, `null`
  con sensor de bici o sin pasos (`--`, nunca 0). Las ventanas contiguas no cuentan nada dos veces.
- `FreeRideService` (solo estado interno, sin tocar el ciclo de vida): foto de contadores al abrirse la ventana
  de cada serie (`manualWindowStartCounters`, `autoWindowStartCounters`), `stepsSeen` (0 pasos ≠ sin podómetro),
  `currentCounters()`. `LapData.steps/elevationGain/cadenceSource` ya salen rellenos y se guardan en `lap_records`.
  Sin cambios de esquema Room ni de contratos.
- Límites conocidos: (1) las AUTO se procesan al llegar el fix GPS, así que los pasos de su frontera llevan el
  retraso de ese fix (~1 s); las MANUAL son exactas (instante del botón). (2) En un hueco de GPS que cruza varios
  km de golpe, esas AUTO quedan sin pasos/desnivel. (3) Sin altitud GPS el desnivel queda sin dato, no 0.
- Aún no se muestra en pantalla: la UI llega en T-08 (resumen) y T-09 (tabla).
- Pendiente: usuario compila, ejecuta la suite y prueba T-04…T-07 juntas (en una carrera con vueltas manuales,
  comprobar en Logcat/BD que `steps` de cada manual suma ≤ pasos totales).

### T-06 (código escrito; SIN PROBAR en dispositivo)
- Excel: `ExportUtils.exportToExcel(..., laps)` recibe las vueltas persistidas; la hoja "Laps" sale de
  `LapExportRows` (tipo Auto/Manual = `type` guardado; fuera la heurística 900–1100 m y la agrupación por
  `gpsPoints.round`). Columnas: Lap #, Tipo, Nº en su serie, Tiempo, Dist. m/km, Vel. media/máx, HR media/máx,
  Cadencia media (rpm), Pasos; `--` si no hay dato. Sesiones sin vueltas guardadas → no hay hoja "Laps".
  Tiempo de la vuelta = fin − inicio en reloj de pared (incluye pausas si las hubo).
- Borrado: nuevo `SessionDeletion` (vueltas → GPS → lecturas → sesión). Lo usan `SessionDetailViewModel` y
  `HistoryViewModel` (que antes solo borraba la fila de la sesión y dejaba huérfanos GPS/lecturas/vueltas).
  `HistoryViewModel` ahora inyecta también `GpsDao` y `SensorReadingDao` (ya provistos por Hilt).
- `SessionDetailViewModel` expone `laps` (la reutilizará T-08).
- Tests nuevos: `LapExportTest`. Pendiente: usuario compila, ejecuta la suite y prueba T-04+T-05+T-06 juntas
  (finalizar una ruta con autos y manuales → exportar Excel → comprobar hoja "Laps"; borrar desde Historial y
  desde Detalle).

### T-05 (código escrito; SIN PROBAR en dispositivo)
- Nuevo `util/laps/LapRowFormatter.kt` (+ `LapRowFormatterTest`): fila = etiqueta A/M + nº de su serie ·
  distancia · tiempo · ritmo; ritmo de ESA vuelta, `--` si distancia 0 o > 60:00/km; estilo solo
  por `type` (AUTO tenue/normal `#B0BEC5`; MANUAL negrita, acento ámbar `#FFB74D`, bandera y fondo tintado);
  contraste ≥ 4.5:1 verificado en test sobre el fondo de la pantalla (#36454F / #2D2D2D).
- Nuevo `ui/freeride/LapHistoryList.kt`: composable único para portrait y landscape (antes había
  dos bloques duplicados en `LapsPage` y `LandscapeLapsPage`). Columnas: # · Dist. · Tiempo · Ritmo · FC
  (la columna Vel. se sustituye por Ritmo; la tabla completa de 10 columnas llega en T-09).
  Fuera el sombreado por posición (par/impar) y los colores verde/naranja anteriores.
- Pendiente: usuario compila, ejecuta la suite y revisa en móvil (vertical y horizontal) con vueltas
  AUTO y MANUAL mezcladas: legibilidad al sol, ritmo correcto en cada fila, `--` en una manual con 0 m.

### T-04 (código escrito; SIN PROBAR en dispositivo — el usuario aclaró que no hizo las comprobaciones de T-04/T-05/T-06)
- Nuevo `util/laps/LapBook.kt` (`LapType`, `CadenceSource`, `LapRecord`, `LapBook`): dos series
  independientes AUTO/MANUAL con numeración propia (`typeNumber`) y orden global (`order`); ventana
  de cada manual contigua con la anterior; manual < 5 s rechazada sin mover la ventana;
  `lastManual` = última manual con distancia/tiempo reales. Tests `LapBookTest`.
- Room **9 → 10**: `lap_records` + `type`, `typeNumber`, `steps`, `cadenceSource`
  (`MIGRATION_9_10` registrada en `ALL_MIGRATIONS`); `LapEntity` ampliada. Test `LapMigrationTest`
  (el esquema 10 y la migración añaden exactamente las mismas columnas; mapeo `LapData.toEntity`).
- `FreeRideService`: `addLap()`/`addAutoLap()` usan `LapBook` (fuera las variables sueltas
  `lastLap*`/`lastAutoLap*`); `LapData` gana `type`, `typeNumber`, `steps`, `elevationGain`,
  `cadenceSource`, `startDistanceMeters`, `startTimestamp` (`isAutoLap` es ahora derivada);
  `FreeRideStats.manualLapsCount`; **las vueltas se guardan por fin** en `stopRide()` →
  `saveLaps()` (borra y reinserta; si falla, la sesión ya está guardada).
- `FreeRideScreen`: la tarjeta "Vuelta" cuenta solo manuales (`manualLapsCount + 1`) y la columna "#" de
  la lista muestra el número dentro de su serie (la lista sigue mezclando AUTO ⚡ y MANUAL hasta T-05).
- Pendiente: usuario compila (la migración 9→10 se aplica al instalar sobre la app existente),
  ejecuta la suite, y en una ruta comprueba: manuales y autos no se alteran entre sí; "Vuelta" de la
  tarjeta sube solo con el botón; tras finalizar, las vueltas quedan guardadas (Logcat `💾 N vueltas guardadas`).

### T-03 (validada por el usuario: compiló y probó, todo bien)
- Nuevo `util/laps/AutoLapTracker.kt` (cruces de 1000 m con tiempo interpolado, multi-km, sin parcial),
  `KmAlertGate.kt` (+ `KmAlert.bannerText()`), tests `AutoLapTrackerTest` y `KmAlertGateTest`.
- `FreeRideService`: `processGpsReading` usa el tracker (fuera el disparo con `_stats` desfasado y la
  protección de 2 s de reloj de pared); `addAutoLap(crossing, resetCounters)` mide exactamente 1000 m;
  `SharedFlow<KmAlert> kmAlerts`; sonido (`Sound.BEEP`) + vibración desde el servicio; inyecta `SoundPlayer`.
- `FreeRideScreen`: banner "KM n · m:ss/km" 4 s en la parte superior.
- Pendiente: usuario compila, ejecuta la suite de tests, y en la calle (o simulando GPS) comprueba: autolap en
  cada km de 1000 m exactos, un único aviso por km (sonido + vibración + banner, también con pantalla
  apagada), y que al finalizar no aparece una vuelta parcial.

### T-02 (validada por el usuario: compiló y probó, todo bien)
- Nuevo `util/laps/LapGuard.kt` (solo tiempo: ≥5 s; la distancia no cuenta, para series explosivas en el sitio) + `LapGuardTest`.
- **Causa raíz confirmada con Logcat (`LapDiag`): H1.** `addLap` llegó 159 ms después de
  `startRide` con tiempo 0 y distancia 0 (GPS conectado): el botón Vuelta aparece bajo el
  dedo donde estaba Iniciar. No era H2 ni H3.
- Corrección en origen: `FreeRideScreen` ignora toques de Vuelta durante 1 s tras Iniciar
  (`LAP_TAP_GUARD_AFTER_START_MS`). Red de seguridad en `FreeRideService.addLap()`: devuelve
  Boolean y rechaza parado/pausa/corta/vacía (Toast "Vuelta ignorada"); `addAutoLap()` no
  actúa en pausa. Logging `LapDiag` retirado.
- Pendiente: usuario compila, ejecuta la suite y comprueba que al iniciar no aparece vuelta
  fantasma (el Logcat ya no existe; se ve en la lista de vueltas).

### T-01 (validada por el usuario: compiló y los tests pasan)
- Nuevo: `util/laps/PaceCalculator.kt`, `util/laps/CadenceDisplayPolicy.kt`; tests
  `PaceCalculatorTest`, `CadenceDisplayPolicyTest`.
- `FreeRideService`: `FreeRideStats.cadenceActive` + `paceSecPerKm`; marca de tiempo del
  último dato de cadencia, vigilante de 1 s, ritmo en vivo en el tick del cronómetro.
- `FreeRideScreen`: composable `CadencePaceCard` en las 3 vistas (portrait, landscape
  métricas, landscape vueltas).
- Pendiente: el usuario compila, ejecuta `./gradlew test` y prueba (sin sensor → ritmo;
  con sensor → rpm; apagar/encender sensor → conmuta en ≤ ~6 s).

---

## 2026-09-27 — Pulsómetro dual: fusión ANT+/BLE y etiqueta de protocolo

### Contexto
En la Tab 9, una única banda dual aparecía como HR1 **y** HR2 (dos líneas casi
calcadas). Trabajo sobre `sensor/HeartRateHub.kt` (Fase C, gestor único de HR).

### Cambios hechos
1. **Fusión de gemelos por media móvil** (`detectTwins`): antes comparaba bpm
   instantáneo con igualdad estricta (18/20), que falla al variar la HR por el
   desfase ANT+/BLE. Ahora usa ventana de ~10 muestras y fusiona si la diferencia
   media de bpm ≤ 5 (`TWIN_WINDOW`, `TWIN_MIN_SAMPLES`, `TWIN_MAX_AVG_DIFF`).
   → Resultado verificado: una banda dual ocupa un solo hueco (HR1). ✅
2. **Etiqueta de protocolo persistente** (`tick`): el hub emitía `Connected` una
   sola vez y luego muchos `Value`; con `replay=1` un suscriptor tardío solo veía
   el `Value` y perdía el protocolo → badge vacío. Ahora reemite `Connected` cada
   tick. → Verificado: la etiqueta ya aparece bajo HR1. ✅

### Abierto / en investigación
- **ANT+ no engancha en la última sesión**: la etiqueta de HR1 sale **BLE** y al
  apagar el Bluetooth se queda sin señal (no hay ANT+ de respaldo). El hub ya
  prioriza ANT+ si está fresco; el problema es que el ANT+ no conecta ahora
  (antes sí: en la 1ª captura HR2 tenía ANT+). **Pendiente: capturar logcat**
  (filtro `ANT|BLE|Hueco|aparato`) iniciando Tabata → 20 s → apagar BT, para ver
  si el ANT+ no detecta, no conecta o llega stale.

### Notas de flujo de trabajo (acordadas hoy)
- Compilar/reinstalar lo hace el usuario (Ctrl+Shift+O). Claude solo avisa
  "compila y reinstala".
- `adb` no está en el PATH: usar
  `C:\Users\APO\AppData\Local\Android\Sdk\platform-tools\adb.exe`.

## 2026-09-27 — Spec 003: registro persistente de pulsómetros (ANT+ ↔ BLE)
- Problema: una banda dual salía en HR1 (ANT+) y HR2 (BLE). Causa: se asignaba hueco
  antes de decidir si eran gemelos, la comparación (media |Δbpm| ≤ 5) fallaba por el
  desfase ANT/BLE y el vínculo se borraba en cada `stop()`.
- Solución (`specs/003-hr-device-registry/`):
  - `HrDeviceRegistry` (SharedPreferences, sin Room): guarda para siempre nº ANT+ ↔ MAC BLE.
  - `HeartRateHub`: el hueco pertenece al aparato físico; cuarentena de 30 s para un
    desconocido que podría ser la otra cara de uno asignado; comparación con desfase
    (±5 s, exige variación de HR para guardar); relevo sin solapamiento (quitas pincho
    ANT+/apagas BLE y la otra señal hereda el hueco).
  - Tests: `HrDeviceBookTest`.
- Pendiente (T-04): compilar, `./gradlew test` y probar la secuencia BLE → +ANT+ →
  −ANT+ → −BLE/+ANT+ mirando Logcat `💓` (debe salir "vinculado ... guardado").
- Prueba en 1.6.25 (logcat): el registro no llegaba a actuar porque
  (a) ANT+ 56551 se encontraba pero requestAccess daba SEARCH_TIMEOUT y luego
  CHANNEL_NOT_AVAILABLE / ALL_CHANNELS_IN_USE: la MultiDeviceSearch continua del hub
  acaparaba la radio del pincho (también bloqueaba la cadencia ANT+);
  (b) BLE tras desconectar (status 22) el reintento connectGatt quedaba colgado y el
  escaneo ignoraba el aparato para siempre.
  Arreglo: búsqueda ANT+ por ventanas (15 s busca / 15 s pausa), se cierra antes de
  conectar, recuperación de aparatos perdidos volviendo a buscar; vigilante BLE de 20 s
  que cierra la conexión colgada para que el escaneo la reenganche.

## Sesión 2026-09-27 — Spec 004: Home responsive
- `HomeScreen.kt` rehecho con `BoxWithConstraints`: 4 layouts (móvil/tablet × vertical/horizontal).
  Arreglado: la tablet en vertical usaba el layout horizontal (`screenWidthDp > 600`).
- Vertical: las tarjetas reparten el alto (sin huecos); scroll si alto < 620dp.
  Horizontal: panel lateral + tarjetas lado a lado a todo el alto.
- Pendiente (T-02): compilar e instalar (usuario) y validar en S22 Ultra y Tab S9.
- Revisión 2: actividades en la misma fila; fila 2 = Última actividad (datos reales) +
  Esta semana (desde lunes: sesiones, tiempo, km, FC media); fila 3 = Historial | Perfil | Cerrar.
  Nuevo `HomeViewModel` (solo lectura de `SessionDao.getAllSessions()`) + `HomeSummaryTest`.

## Sesión 2026-09-27 — Spec 005: batería de sensores
- `SensorBattery` (+test), batería BLE HR en `HeartRateHub` (validado XOSS 75 %, Decathlon 100 %),
  arranque automático del escaneo BLE al encender Bluetooth, ANT+ HR usa la batería del gemelo BLE.
- Cadencia BLE/ANT+ en `SensorManager` (T-04, pendiente de validar en el otro estudio).
- UI (T-05): `BatteryBadge` en Home (2 filas HR1+C1 / HR2+C2), Tabata y Ruta Libre, aviso único de batería baja.
  Tabata vertical validado; horizontal compactado para dar alto a la gráfica (pendiente de validar).
- Todo integrado en `main`; ramas eliminadas.
