# Plan 015 — Importar el pulso de un archivo .fit a una ruta

Estado: **aprobado por el usuario el 2026-12-04** (con `spec.md`). Los nombres son los de `main` hoy.

## Impacto (Claves 2 y 3)
- **Sin dependencias** (lector propio, D8) y **sin migración** (D5: valores nuevos en columnas que ya existen).
- **Sin tocar servicios ni `NavGraph.kt`**: todo pasa en el detalle de la sesión, con la ruta ya guardada. Una ruta
  en marcha no se puede importar (su detalle no existe hasta Detener).
- DAO: consultas nuevas de solo esta función en `SensorReadingDao` y en el DAO de vueltas (`GpsDao.kt`); el esquema
  no cambia.

## 1. Port en Python (T-01) — `herramientas/fit_records.py` (ya escrito) y `herramientas/fit_hr_port.py`
- Lector FIT (D8) y alineado (D3) sobre la copia de la base y `documentos/rutas/MontanaArinaga.fit`: desfase, segundos
  a rellenar (esperado: +5 s y 1696), medias nuevas de la sesión y de las 25 vueltas. Son las cifras que deben dar
  los tests de Kotlin.

## 2. Lector y fusión — Kotlin puro (T-02)
- `util/fit/FitHrReader`: `read(bytes: ByteArray): List<FitHrSample>` (`epochSec`, `bpm`). Cabecera de 12 o 14 bytes,
  mensajes de definición (orden de bytes, campos, campos de desarrollador), datos y tiempo comprimido; mensaje 20
  (`record`): campo 253 (tiempo, s desde 1989-12-31 UTC → +631065600) y campo 3 (pulso, 0xFF = sin dato).
- `util/fit/HrMerge` (D2–D4): `plan(sessionStartMs, sessionEndMs, readings, fit): HrMergePlan` con `offsetSec`,
  `meanDiff`, `overlapFraction`, `inserts` (segundos sin fila), `fills` (filas sin pulso) y `ok`.
- Tests: `FitHrReaderTest` (archivos FIT pequeños escritos en el propio test: normal, comprimido, big-endian, con
  campos de desarrollador, cortado, sin pulso) y `HrMergeTest` (desfase, solape < 50 %, no pisa pulso, dos veces =
  nada nuevo).

## 3. Guardar, recalcular y deshacer (T-03)
- `SensorReadingDao`: `updateHeartRateAndPhase(ids, …)`, `deleteByPhase(sessionId, "FIT_HR")`,
  `clearFilled(sessionId)` (`FIT_HR_FILL` → pulso null y `FREE_RIDE`), `hasImported(sessionId)`.
- Vueltas: `updateLapHeartRate(id, avg, max)`; el cálculo por intervalo, puro (`LapHrRecalc`), con test.
- `HrImportRepository` (o en el `SessionDetailViewModel`): todo en una transacción de Room; después, medias de la
  sesión con las consultas que ya existen (`getAvgHeartRate`, `getMaxHeartRate`, `getMinHeartRate`) y la nota (D9).

## 4. Pantalla (T-04)
- `SessionDetailScreen`: botón junto a «Excel» (`ActivityResultContracts.OpenDocument`, tipos `*/*`: Android no
  conoce el tipo del .fit), ventana de confirmación (RF-1.2), aviso, y «Quitar pulso importado» (RF-2.1).
- Textos en un formateador puro (`HrImportFormatter`) con test.

## 5. Riesgos
- **Otra banda u otro deportista:** D3 lo enseña (diferencia media alta); el usuario decide.
- **Relojes muy desfasados (> 30 s):** sin pulso en común no se puede medir; se importa con desfase 0 (se avisa).
- **Archivo grande:** un .fit de 4 h ronda los 2 MB; se lee en memoria sin problema.
