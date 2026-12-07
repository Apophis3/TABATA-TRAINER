# Plan 021 — Podómetro propio todo el día

Estado: **APROBADO (2026-12-07)**, va con `spec.md`. Rutas relativas a `app/src/main/java/com/tuapp/tabatatrainer/`.

## §0 Base de hoy
- `sensor/StepCounter.kt`: `TYPE_STEP_COUNTER`, singleton que usa solo `FreeRideService`; su `stop()` quita el
  listener y pone el valor a null. **No se reutiliza** (si la Ruta libre lo para, cortaría el conteo del día): el
  podómetro del día lleva su propio listener.
- Spec 020: `DailySteps`, `DailyStepsRepository` (móvil por Health Connect + bici por `sensor_readings`),
  `DailyStepsWidget`, `DailyStepsStrip`, sección «Pasos del día» en Ajustes.
- Permiso `ACTIVITY_RECOGNITION` ya está en el manifiesto. Base en la versión 14. Perfil en SharedPreferences
  (`ProfileSettings`): peso, altura, nacimiento; **sin sexo**.

## §1 Núcleo puro (T-01) — `util/steps/`
- `StepMinuteAccumulator`: recibe lecturas del contador (valor acumulado, hora y número de arranque del móvil,
  `Settings.Global.BOOT_COUNT`) y devuelve los pasos nuevos y el minuto al que van (el de la lectura). Diferencia con
  la lectura anterior; si el móvil se ha reiniciado (cambia el número de arranque o el valor baja), la lectura nueva
  cuenta desde 0. La primera lectura solo fija la base (no suma). Se usa el número de arranque y no la hora porque
  cambiar la hora del móvil a mano haría creer que se reinició y sumaría de más.
- `DailyActivitySummary.compute(...)`: entra pasos por minuto, minutos con pedaleo (de `sensor_readings`), salidas
  en bici de hoy (km, pulso por segundo, duración), perfil y la hora actual; sale caminando, bici, total, tiempo de
  actividad (P6), distancia (P7), kcal de actividad (P8), kcal totales (P9), barras por hora (caminando y bici) y la
  lista de datos que faltan en el perfil (P10).
  - Minuto con pedaleo = minuto con vueltas de pedal (> 0), calculadas como en la spec 020 pero por minuto
    (`DailySteps.revolutionsByMinute`). Barras de bici por hora = 2 × vueltas de esa hora.
  - Cada salida en bici entra con sus km, su duración y su pulso medio (null si no hubo pulso). Keytel es lineal en el
    pulso, así que pulso medio × minutos da lo mismo que sumar segundo a segundo.
  - Una cifra que necesita un dato del perfil que falta sale vacía (null) y el dato va a la lista de faltantes; los
    pasos, las barras y el tiempo de actividad salen siempre. Reposo: 24 h de Mifflin × parte del día pasada (máx. 1).
- Fórmulas (constantes con nombre, ajustables):
  - caminar: `0.5 × kg × km`;
  - bici con pulso, Keytel por minuto: hombre `(-55.0969 + 0.6309·FC + 0.1988·kg + 0.2017·edad) / 4.184`, mujer
    `(-20.4022 + 0.4472·FC - 0.1263·kg + 0.074·edad) / 4.184`; sin pulso `6 MET × kg × h`;
  - reposo, Mifflin-St Jeor: `10·kg + 6.25·cm - 5·edad + 5` (hombre) / `- 161` (mujer), por la parte del día pasada.
- Tests: `StepMinuteAccumulatorTest`, `DailyActivitySummaryTest`.

## §2 Base (T-02) — migración 14 → 15
- Tabla `step_minutes` (`minuteStartMs` INTEGER PK, `steps` INTEGER NOT NULL). Solo se escriben minutos con pasos;
  si llega otro lote del mismo minuto se suma (`INSERT … ON CONFLICT DO UPDATE SET steps = steps + excluded.steps`).
- `StepMinuteDao`: `addSteps` (sin UPSERT, que no tienen Android 8–10: `INSERT OR IGNORE` del minuto a 0 y luego
  `UPDATE steps = steps + …`, en una transacción), `getBetween(from, to)`. La copia de seguridad la incluye (copia la
  base entera); importar una copia no trae los pasos (solo junta sesiones). Migración `MIGRATION_14_15` (CREATE TABLE).
- SQL de la migración probado antes en Python sobre una copia de la base del S22. **Copia de la base antes** de
  instalar. Coordinación: la «Cadencia media sin ceros» (011, T-12) también pedía 14 → 15; la que vaya segunda pasa
  a 15 → 16.

## §3 Servicio (T-03) — `service/PedometerService.kt`
- Foreground service tipo `health` (permiso `FOREGROUND_SERVICE_HEALTH`; en Android 14+ exige además el permiso de
  actividad física, que ya pide la app). Aviso fijo de prioridad mínima «Contando pasos · 5.750 hoy» (canal propio,
  sin sonido, se actualiza con cada lote y vuelve a 0 a medianoche). Toque = abre la app.
- Antes de arrancarlo se comprueba el interruptor y el permiso (sin permiso, Android 14+ cerraría la app). Dentro,
  `startForeground` lo primero, con captura de errores: si falla, se apunta en Logcat y el servicio se para. Puede
  recibir varios arranques (app, encendido, reinicio del sistema): el sensor se registra una sola vez.
- Listener propio de `TYPE_STEP_COUNTER` con lotes de 60 s (`maxReportLatencyUs`). Cada lectura →
  `StepMinuteAccumulator` → `StepMinuteDao.addSteps`. A `onReading` va la hora **de cada lectura** (la del
  `SensorEvent`, pasada a hora del reloj con `PedometerTime.eventWallTime`, puro y con tests; si sale en el futuro o
  de hace más de un día, la hora actual), no la de llegada del lote: si no, los pasos de un lote caerían en el minuto
  de llegada y se colarían como «caminando» justo después de pedalear (P5). La base (último valor del contador y
  número de arranque) se guarda en `PedometerSettings` (SharedPreferences) para seguir tras un cierre del proceso.
- Refresca el widget como mucho cada 5 min si hubo pasos.
- Arranque: `BootReceiver` con `BOOT_COMPLETED` (al encender el móvil) y `MY_PACKAGE_REPLACED` (al instalar una
  versión nueva, que para el servicio), si el interruptor está encendido; y al abrir la app desde `MainActivity`
  (no desde `TabataApp`: el proceso también arranca en segundo plano, p. ej. por el widget, y ahí Android 12+ no deja
  arrancar servicios en primer plano).
- Ajustes → «Pasos del día»: interruptor «Contar pasos todo el día» (P3), con el permiso de actividad física si
  falta. Al apagarlo se para el servicio y **se borra la base**: al volver a encenderlo no se suman los pasos dados
  mientras estuvo apagado (P2). Ciclo de vida de `WorkoutService` / `FreeRideService` **sin cambios**.

## §4 Total, franja y widget (T-03)
- `DailyStepsRepository`: caminando y bici salen de `DailyActivitySummary.compute` (una sola regla para franja,
  widget, aviso y la pantalla de T-05): `step_minutes` de hoy quitando los minutos con pedaleo (P5). Health Connect
  fuera del total (P1): su bloque sale de Ajustes; la clase y las entradas del manifiesto se quedan sin uso.
- Franja «Pasos hoy» y widget: caminando + bici como ahora. El servicio pide los pasos sin escribir en Logcat la
  línea `👣 Hoy` cada minuto.

## §5 Perfil (T-04)
- `UserProfile.sex` (`MALE` / `FEMALE` / null) en `ProfileSettings` y una fila «Sexo» en Ajustes → Perfil.

## §6 Pantalla «Pasos de hoy» (T-05) — `ui/steps/DailyStepsScreen.kt`
- Ruta nueva `Screen.DailySteps` en `NavGraph.kt`: se abre desde la franja de Inicio y vuelve a Inicio con atrás.
  Análisis de impacto: destino hoja, sin argumentos ni servicios; no cambia el resto del grafo.
- Arriba tres cifras como Samsung (pasos, tiempo de actividad, kcal de actividad); debajo total de kcal y distancia;
  barras por hora con caminando (verde) y bici (azul) apiladas. Si falta un dato del perfil, aviso con botón a
  Ajustes.

## §7 Riesgos
- Fabricantes que cierran servicios: el aviso fijo lo evita casi siempre; si Samsung lo cierra, hay que quitar la app
  de «aplicaciones en suspensión» (se dirá en la prueba).
- Pasos con el proceso muerto: el contador los guarda y se apuntan al minuto en que vuelve el servicio (el total
  cuadra, la barra de esa hora no).
- Calorías: fórmulas generales; se comparan con Samsung el primer día y se ajustan las constantes si hace falta.
