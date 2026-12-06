package com.tuapp.tabatatrainer.util.laps

/**
 * Tipo de vuelta: AUTO = cada 1000 m exactos (o 2 / 5 km, spec 012 RF-5.4); MANUAL = la marca el usuario con el botón;
 * ACTIVITY = cambio de actividad andar / correr / parado (spec 010, R6)
 */
enum class LapType { AUTO, MANUAL, ACTIVITY }

/** Origen de la cadencia de una vuelta (se persiste como texto en `lap_records.cadenceSource`) */
enum class CadenceSource { PEDOMETER, BIKE_SENSOR, NONE }

/**
 * Una vuelta ya cerrada.
 * [order] = orden global de creación; [typeNumber] = número dentro de su serie (AUTO 1,2,3… / MANUAL 1,2,3…).
 * Los instantes de reloj de pared ([startWallMs]/[endWallMs]) los aporta quien llama (el libro no tiene reloj propio).
 */
data class LapRecord(
    val order: Int,
    val type: LapType,
    val typeNumber: Int,
    val startSeconds: Int,
    val endSeconds: Int,
    val startMeters: Float,
    val endMeters: Float,
    val startWallMs: Long,
    val endWallMs: Long
) {
    val durationSeconds: Int get() = endSeconds - startSeconds
    val distanceMeters: Float get() = endMeters - startMeters
}

/**
 * Libro de vueltas de una sesión: tres series independientes.
 *
 * - AUTO: cada km exacto, o cada 2 / 5 km ([AutoLapCrossing]); su ventana arranca donde terminó la anterior.
 * - MANUAL: cada pulsación acepta un intervalo contiguo con la anterior manual (o con el inicio de la ruta).
 *   Las manuales NO alteran las AUTO ni al revés; cada serie tiene su propia numeración.
 * - ACTIVITY (spec 010, RF-6.2): las da ya cerradas [ActivityLapTracker]; el libro solo las numera.
 * - Una manual demasiado corta ([LapGuard]) se rechaza y NO mueve la ventana: el tiempo sigue contando
 *   para la siguiente pulsación.
 * - Sin Android y sin reloj: tiempo, distancia y reloj de pared entran por parámetro.
 */
class LapBook {

    companion object {
        /** RF-6.1 (spec 009): un tramo final más corto no se guarda */
        const val MIN_PARTIAL_METERS = 10f
    }

    private val _laps = mutableListOf<LapRecord>()

    private var autoStartSeconds = 0
    private var autoStartMeters = 0f
    private var autoStartWallMs = 0L

    private var manualStartSeconds = 0
    private var manualStartMeters = 0f
    private var manualStartWallMs = 0L

    /** Todas las vueltas, en orden de creación */
    val laps: List<LapRecord> get() = _laps

    val autoCount: Int get() = _laps.count { it.type == LapType.AUTO }
    val manualCount: Int get() = _laps.count { it.type == LapType.MANUAL }
    val activityCount: Int get() = _laps.count { it.type == LapType.ACTIVITY }

    /** Última vuelta manual registrada (con su distancia y tiempo reales), o null si no hay ninguna */
    val lastManual: LapRecord? get() = _laps.lastOrNull { it.type == LapType.MANUAL }

    /** Inicio (s de cronómetro) de la vuelta manual en curso */
    val currentManualStartSeconds: Int get() = manualStartSeconds

    /** Inicio (m acumulados) de la vuelta manual en curso */
    val currentManualStartMeters: Float get() = manualStartMeters

    /** Inicio (s de cronómetro) del tramo AUTO en curso */
    val currentAutoStartSeconds: Int get() = autoStartSeconds

    /** Inicio (m acumulados) del tramo AUTO en curso */
    val currentAutoStartMeters: Float get() = autoStartMeters

    /** Reinicia el libro al comenzar una ruta ([startWallMs] = instante de pared del inicio) */
    fun reset(startWallMs: Long) {
        _laps.clear()
        autoStartSeconds = 0
        autoStartMeters = 0f
        autoStartWallMs = startWallMs
        manualStartSeconds = 0
        manualStartMeters = 0f
        manualStartWallMs = startWallMs
    }

    /** Cierra el AUTO de [crossing]: desde el cruce anterior (1000 m exactos con el intervalo de 1 km) */
    fun addAuto(crossing: AutoLapCrossing, endWallMs: Long): LapRecord {
        val endSeconds = Math.round(crossing.timeSeconds).toInt().coerceAtLeast(autoStartSeconds)
        val lap = LapRecord(
            order = _laps.size + 1,
            type = LapType.AUTO,
            typeNumber = autoCount + 1,
            startSeconds = autoStartSeconds,
            endSeconds = endSeconds,
            startMeters = autoStartMeters,
            endMeters = crossing.distanceMeters,
            startWallMs = autoStartWallMs,
            endWallMs = endWallMs
        )
        _laps += lap
        autoStartSeconds = endSeconds
        autoStartMeters = crossing.distanceMeters
        autoStartWallMs = endWallMs
        return lap
    }

    /**
     * Spec 009, RF-6.1: al parar, cierra el tramo AUTO a medias (desde el último km).
     * @return la vuelta creada, o null si dura menos de 5 s o mide menos de [MIN_PARTIAL_METERS]
     */
    fun addAutoPartial(nowSeconds: Int, nowMeters: Float, nowWallMs: Long): LapRecord? {
        if (LapGuard.check(nowSeconds - autoStartSeconds) != LapGuard.Verdict.OK) return null
        if (nowMeters - autoStartMeters < MIN_PARTIAL_METERS) return null

        val lap = LapRecord(
            order = _laps.size + 1,
            type = LapType.AUTO,
            typeNumber = autoCount + 1,
            startSeconds = autoStartSeconds,
            endSeconds = nowSeconds,
            startMeters = autoStartMeters,
            endMeters = nowMeters,
            startWallMs = autoStartWallMs,
            endWallMs = nowWallMs
        )
        _laps += lap
        autoStartSeconds = nowSeconds
        autoStartMeters = nowMeters
        autoStartWallMs = nowWallMs
        return lap
    }

    /**
     * Spec 009, RF-6.2: al parar, cierra la vuelta manual en curso. Sin ninguna manual previa no se crea
     * (sería la ruta entera repetida).
     */
    fun addFinalManual(nowSeconds: Int, nowMeters: Float, nowWallMs: Long): LapRecord? =
        if (manualCount == 0) null else addManual(nowSeconds, nowMeters, nowWallMs)

    /**
     * Cierra una vuelta manual hasta ([nowSeconds], [nowMeters]).
     * @return la vuelta creada, o null si [LapGuard] la rechaza (dura menos de 5 s)
     */
    fun addManual(nowSeconds: Int, nowMeters: Float, nowWallMs: Long): LapRecord? {
        if (LapGuard.check(nowSeconds - manualStartSeconds) != LapGuard.Verdict.OK) return null

        val lap = LapRecord(
            order = _laps.size + 1,
            type = LapType.MANUAL,
            typeNumber = manualCount + 1,
            startSeconds = manualStartSeconds,
            endSeconds = nowSeconds,
            startMeters = manualStartMeters,
            endMeters = nowMeters.coerceAtLeast(manualStartMeters),
            startWallMs = manualStartWallMs,
            endWallMs = nowWallMs
        )
        _laps += lap
        manualStartSeconds = nowSeconds
        manualStartMeters = lap.endMeters
        manualStartWallMs = nowWallMs
        return lap
    }

    /**
     * Spec 010, RF-6.2: añade una vuelta de actividad ya fija, con su propia numeración y el orden global de
     * siempre. No mueve las ventanas AUTO ni MANUAL.
     */
    fun addActivity(lap: ActivityLap): LapRecord {
        val record = LapRecord(
            order = _laps.size + 1,
            type = LapType.ACTIVITY,
            typeNumber = activityCount + 1,
            startSeconds = lap.startSec,
            endSeconds = lap.endSec,
            startMeters = lap.startM,
            endMeters = lap.endM,
            startWallMs = lap.startWallMs,
            endWallMs = lap.endWallMs
        )
        _laps += record
        return record
    }
}
