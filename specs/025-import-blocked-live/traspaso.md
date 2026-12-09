# ⚠️ LEER PRIMERO — 2026-12-09 (16.º hilo → 17.º)

Hilo cerrado al llegar a ~200k de contexto. En el S22: **1.6.299** (18:00). Tests **814/814** (17:50, APOHP). PC: ApoHP.

## Abierto (por orden)
1. **Spec 025 «Importar bloqueado con sesión en marcha»** (`specs/025-import-blocked-live/`): **el usuario la aprobó**
   («Sí, aprobada», a la pregunta «¿Apruebas la spec 025 para empezar T-01?») → **T-01 autorizada, sin empezar**.
   Los archivos aún dicen BORRADOR: marcar spec/plan/tasks como aprobados al empezar.
   - Datos ya mirados: `WorkoutPhase` está en `data/local/Entities.kt` (IDLE, WARMUP, WORK, REST, FINISHED).
     `BackupManager(@ApplicationContext context, database)`. Los dos servicios: `serviceScope`
     (`SupervisorJob + Default`), `onCreate` (rawLogger, canal, `notificationPause.register()`), `onDestroy`
     (`super.onDestroy()` y luego `serviceScope.cancel()`). Tests de servicio en
     `app/src/test/java/com/tuapp/tabatatrainer/service/` (estilo JUnit4, `assertEquals`).
   - `WorkoutScreen.kt` tiene un `private val WorkoutPhase.isActive` propio (línea ~1402): no tocar.
2. **Spec 024 «Ajustes desde Tabata»**: T-01 hecha, tests 814/814, 1.6.299 instalada (Logcat sin errores, no se abrió
   ningún Tabata). **Falta la prueba del usuario** (pasos 1–4 de `specs/024-settings-from-tabata/tasks.md`).
3. **Spec 023 T-04** (prueba de un día y batería): 10/12 interruptor ENCENDIDO, 11/12 APAGADO. Cada noche, antes de
   cargar, S22 por USB → leer `dumpsys batterystats --charged com.tuapp.tabatatrainer`, `dumpsys battery`,
   `logcat -d -s Pedometer`, `bike_minutes` del día. Criterio en `specs/023-bike-without-session/tasks.md`.

## Notas
- adb: `$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe` (no está en el PATH de bash). Si sale «offline»: el
  usuario desbloquea y acepta la depuración USB.
- Versión: BUILD = nº de commits + 100. La clave de firma de ApoHP es la del S22.
