# Tasks 021 — Podómetro propio todo el día

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez. Spec aprobada por
el usuario el 07/12 (12.º hilo).

- [x] T-01 **Cálculos** (plan §1): pasos por minuto desde el contador y resumen del día (actividad, distancia,
  calorías, barras por hora). Tests nuevos.
  - Código hecho (12.º hilo): `util/steps/StepMinuteAccumulator.kt`, `util/steps/DailyActivitySummary.kt`,
    `util/profile/Sex.kt`, `DailySteps.revolutionsByMinute`. Tests `StepMinuteAccumulatorTest` (6),
    `DailyActivitySummaryTest` (14) y 2 más en `DailyStepsTest`. Tests del usuario **769/769** (07/12, 22:24).
- [x] T-02 **Tabla de pasos por minuto** (plan §2): migración 14 → 15 probada en Python sobre una copia; copia de la
  base del S22 antes de instalar.
  - Código hecho (12.º hilo): `StepMinuteEntity` (Entities.kt), `StepMinuteDao` (sumar con dos sentencias: Android
    8–10 no tienen UPSERT), `MIGRATION_14_15`, base en la versión 15, `provideStepMinuteDao`. SQL probado con
    `herramientas/migration_sql_test.py` sobre la copia: ningún dato cambia, columnas como la entidad, suma por minuto
    bien. Copia de la base del S22 (22:25, md5 9bf2551f…) en `backup_db_20261207_pasos/` (sin subir a git). Test
    nuevo `StepMinuteMigrationTest` (4). Tests del usuario **773/773** (22:29); copia sigue igual a la del móvil. Instalada la **232**: base en la versión 15, `integrity_check` ok, `step_minutes` vacía, 37 sesiones / 20.660
    lecturas / 17.370 puntos GPS / 214 vueltas (igual que la copia), Logcat sin errores (`bici=5211`).
- [x] T-03 **Servicio «Contando pasos»** (plan §3–§4): aviso fijo, arranque al encender, interruptor en Ajustes;
  franja y widget con el podómetro propio.
  - Código hecho (12.º hilo): `service/PedometerService.kt` (tipo health, aviso «Contando pasos · N hoy», lotes de
    60 s, escribe cada 5 s como mucho, widget cada 5 min, vuelve a 0 a medianoche), `PedometerBootReceiver`
    (encendido e instalación nueva), `PedometerSettings`, `util/steps/PedometerTime.kt`, arranque desde
    `MainActivity`, `DailyStepsRepository` con `step_minutes` vía `DailyActivitySummary` (Health Connect fuera),
    interruptor en Ajustes (bloque de Health Connect quitado), icono `ic_steps`. Manifiesto:
    `FOREGROUND_SERVICE_HEALTH`, `RECEIVE_BOOT_COMPLETED`. Test nuevo `PedometerTimeTest` (5). Tests **778/778**,
    instalada la **234**: cuenta en directo, guarda por minutos, arranca sola al reiniciar. Pantalla bloqueada: **probada** por
    el usuario (2026-12-08, 13.º hilo).
- [ ] T-04 **Sexo en el perfil** (plan §5).
- [ ] T-05 **Pantalla «Pasos de hoy»** (plan §6).
- [ ] T-06 **Prueba del usuario:** un día entero con el servicio encendido; comparar con Samsung Health (pasos,
  tiempo, kcal, distancia, barras) con una captura de cada una.
