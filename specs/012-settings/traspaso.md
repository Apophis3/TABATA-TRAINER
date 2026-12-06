# Traspaso — 2026-12-06 (tarde): unión, claves de firma y rutas recuperadas

Para el hilo nuevo. Leer antes `AGENTS.md` (5 Claves), `00_estado_proyecto_y_memoria.md` (entrada «2026-12-06 (tarde)»)
y `specs/013-hr-zone-laps/tasks.md` («Unión»). Todo en español con el usuario.

## Estado de git
- Rama activa en este PC: **`union-dia4-ajustes`** (subida a GitHub). `main` (local y remoto) **sin tocar** todavía.
- `rescate-dia4` (GitHub): copia de seguridad de lo del 2026-12-04 que no se había subido.
- Unión = 012 de hoy (Ajustes, Perfil, criterio único) + 014 (aviso GPS/Bluetooth/ANT+) + 016 (ventana Vueltas) +
  013 en directo como criterio **«Pulso»** con las zonas del Perfil (FC máx o edad).
- **Tests del usuario: 648/648** (XML del 2026-12-06 18:07), sin fallos. BUILD 203 instalada en el S22 a las ~18:12.
- Pendiente: cuando el usuario dé por buena la app, `main` avanza a `union-dia4-ajustes` (fast-forward, sin force),
  push, y en el otro PC `git pull` (`git switch main`).

## Claves de firma (causa de la pérdida de datos)
- Cada PC firmaba con su clave de depuración: este PC `5d2f6c10…`, el otro PC `583a55c0…`. Instalar con la otra clave
  obliga a desinstalar y borra todo (pasó esta mañana a las 11:44).
- **Decisión del usuario:** se queda la clave de **este PC**. Ya está instalada en el S22 (desinstalación aceptada a
  propósito tras hacer copia). **Falta:** que el usuario copie `C:\Users\Apo\.android\debug.keystore` de este PC al
  otro (`C:\Users\<usuario>\.android\`, renombrando antes la de allí). Hasta entonces, **no instalar desde el otro PC**.
- Antes de cualquier instalación: comprobar la clave de la APK (`apksigner verify --print-certs`, java de Android
  Studio + `build-tools/36.0.0/lib/apksigner.jar`) contra la del móvil (`adb shell pm path` + `adb pull`).

## Recuperación de rutas (HECHA)
Copias en la carpeta del proyecto (ignoradas por git, `/backup_db_*`):
- `backup_db_20261204_1218/` — 22 rutas (2–4 dic), copia hecha por el agente el 4 dic.
- `backup_db_20261206_movil/` y `backup_db_20261206_antes_reinstalar/` — 4 rutas de hoy + `shared_prefs`.
- `backup_db_20261206_tras_reinstalar/` — la base tras reinstalar (1 ruta de prueba).
- **`backup_db_20261206_unida_27rutas/`** — la base juntada: 27 rutas, 13 321 lecturas, 11 135 puntos GPS,
  127 vueltas, integridad ok, Room `a5adc18f…` (v13, igual que la app).

Hecho en el móvil: app parada; perfil, `activity_laps` y `ride_sport` restaurados en `shared_prefs`; la base juntada
está en `/data/local/tmp/tt_db`.

**HECHO 2026-12-06 18:17:** el usuario borró `-wal` / `-shm` y el agente copió la base: en el móvil es idéntica a
`backup_db_20261206_unida_27rutas/` (27 rutas, 127 vueltas, integridad ok). **Cerrado del todo:** el usuario ve
las 27 rutas en la app, `profile.xml` del móvil con FC máx 185 y `/data/local/tmp/tt_*` ya borrados (comprobado por
el agente). Pasos que se siguieron:
1. El usuario borra los temporales de la base vieja (al agente se lo bloquea el control de borrados):
   `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" shell run-as com.tuapp.tabatatrainer rm databases/tabata_trainer_db-wal databases/tabata_trainer_db-shm`
2. El agente: `adb shell am force-stop com.tuapp.tabatatrainer`, luego
   `adb shell run-as com.tuapp.tabatatrainer cp /data/local/tmp/tt_db databases/tabata_trainer_db`, y comprobar
   copiando la base de vuelta (solo lectura) que hay 27 rutas.
3. El usuario abre la app y mira el historial (27 rutas) y Ajustes → Perfil (FC máx 185).
4. Quedan en `/data/local/tmp/` los archivos `tt_db`, `tt_profile.xml`, `tt_activity_laps.xml`, `tt_ride_sport.xml`:
   el usuario puede borrarlos con `adb shell rm /data/local/tmp/tt_*`.
- **Ruta de la mañana del 2026-12-06 (~8:30): perdida.** Existía a las 10:59 (anotada en `00_estado…`), pero la
  desinstalación de las 11:44 la borró y ninguna copia de este PC la tiene (la más vieja de hoy es de después). Solo
  podría estar en el otro PC si allí se copió la base entre las 8:30 y las 11:44 (buscar `backup_db_20261206*`).
  En el móvil sí están las de hoy 12:44 (19 km), 16:20 (5 km) y las de prueba de la tarde; la 17:36 (`ae471e2f`,
  sin terminar, sin hora de fin) ya no está.
- Sensores: no hay copia (`hr_device_registry` ya no existía desde esta mañana). El usuario los empareja de nuevo.
- Si el otro PC tiene `backup_db_20260925/`, esas rutas de septiembre también se pueden juntar igual.

## Propuestas pendientes de decidir con el usuario (spec antes que código, Clave 2)
1. **Detección de vehículo** (pedido del usuario): en las rutas de hoy (`6d3cee03` 12:44 y `0aed3fb7` 16:20) el coche
   va a 40–97 km/h sin pasos ni cadencia; andando, 2–4 km/h con 80–99 pasos/min. Propuesta del agente: estado
   «🚗 En vehículo» en Auto que pone la ruta en pausa automática. Cuidado en bici: bajando sin pedalear también hay
   velocidad alta. Encaja en la T-05 de la 012 («Auto abierto», `RideSportDetector`). Esas dos rutas sirven para el port.
2. **Copia de seguridad automática** (spec nueva, 017): tras cada ruta, copia de la base en Documentos del móvil (no se
   borra al desinstalar) y botón para importarla y juntarla.
3. Clave de firma compartida en el repo (`signingConfigs` en `app/build.gradle.kts`): necesita spec (Clave 2).
   Con copiar el `debug.keystore` al otro PC basta de momento.

## Siguiente tarea de la 012
- T-02c (Pulso): tests en verde, **falta la prueba en ruta** (el usuario no podía salir el 2026-12-06).
- T-03 (engranaje en Ruta Libre): **código hecho 2026-12-06, sin compilar** (ver `tasks.md`). En el S22 está la
  BUILD 205 (mismo código que la 203); la siguiente será la 206. Prueba de la T-03 en casa: no hace falta salir
  (iniciar una ruta parado, abrir el engranaje, Dispositivos, «Perfil y zonas», volver).
- Después: T-04 (cambios en marcha).
