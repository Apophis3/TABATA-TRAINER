package com.tuapp.tabatatrainer.util.laps

/**
 * Un segundo en marcha de Ruta Libre (spec 010, fase B, `plan.md` §5.2). Los contadores ([steps],
 * [elevationGainM]) son los acumulados de la sesión; null = sin dato (distinto de 0).
 * [spm] = pasos/min de ese segundo (null = sin dato de pasos: se clasifica solo por la velocidad, RF-1.7).
 * Pulso y cadencia de bici: null si no hay lectura fresca de ese hueco.
 */
data class ActivitySecond(
    val tSec: Int,
    val wallMs: Long,
    val distanceM: Float,
    val speedKmh: Float,
    val spm: Int? = null,
    val hr1: Int? = null,
    val hr2: Int? = null,
    val bikeCadence1: Float? = null,
    val bikeCadence2: Float? = null,
    val steps: Int? = null,
    val elevationGainM: Float? = null
) {
    /**
     * La muestra que ve el detector; cadencia de bici de C1 o, si no hay, de C2 (spec 011, RF-2.4); pulso de HR1 o,
     * si no hay, de HR2 (spec 013, D5)
     */
    fun toGaitSample() = GaitSample(
        tSec, distanceM, speedKmh, spm,
        hr = hr1?.takeIf { it > 0 } ?: hr2?.takeIf { it > 0 },
        bikeCadence = bikeCadence1?.takeIf { it > 0f } ?: bikeCadence2?.takeIf { it > 0f }
    )

    val counters: BlockCounters get() = BlockCounters(steps = steps, elevationGain = elevationGainM)
}

/**
 * Lo que pasa en un segundo: [fixed] = vueltas que quedan fijas (casi siempre vacío);
 * [changedTo] = cambio de actividad confirmado este segundo (para el aviso, D1 = al confirmarse, RF-6.4).
 */
data class ActivityTick(
    val fixed: List<ActivityLap> = emptyList(),
    val changedTo: GaitKind? = null
)

/**
 * Una vuelta de actividad ya fija, con las mismas métricas que una AUTO (RF-6.3).
 * Pulso y cadencia: HR1/C1 si hay lecturas en la vuelta, si no HR2/C2 ([DualSlotSamples.primaryAvg]).
 * Pasos y desnivel: diferencia de contadores ([LapBlockMetrics]).
 */
data class ActivityLap(
    val kind: GaitKind,
    val startSec: Int,
    val endSec: Int,
    val startM: Float,
    val endM: Float,
    val startWallMs: Long,
    val endWallMs: Long,
    val avgHr: Int?,
    val maxHr: Int?,
    val avgBikeCadence: Float?,
    val maxSpeedKmh: Float,
    val steps: Int?,
    val elevationGainM: Float?,
    val cadenceSource: CadenceSource
) {
    val durationSec: Int get() = endSec - startSec
    val distanceM: Float get() = endM - startM
    val avgSpeedKmh: Float get() = if (durationSec > 0) (distanceM / 1000f) / (durationSec / 3600f) else 0f

    /** El tramo sin métricas, para compararlo con [GaitSegmenter.segment] (RF-6.5) */
    fun toSegment() = GaitSegment(kind, startSec, endSec, startM, endM)
}

/**
 * Vueltas por actividad en directo (spec 010, R6; `plan.md` §5.1–§5.2). Kotlin puro, sin Android ni reloj.
 *
 * - Un [GaitSegmenter] da los tramos en bruto; aquí se hace la unión de cortos de [GaitSegmenter.mergeShort]
 *   sobre la marcha, así que las vueltas son las mismas que da la fase A (RF-6.5).
 * - La vuelta del tramo anterior (L) queda **fija** cuando el tramo en curso (C) es de otra actividad y ya dura con
 *   seguridad su mínimo ([GaitSensitivity.minDurationFor]): hasta [GaitSegmenter.pendingChangeSec] si hay un cambio
 *   sin confirmar, porque el corte es retroactivo. A partir de ahí nada puede cambiar L.
 * - Guarda los [ActivitySecond] desde el inicio de L para sus métricas; al fijar L se borran.
 * - El llamante no pasa segundos en pausa (RF-2.5) y los [ActivitySecond.tSec] crecen.
 * - [classifier]: a pie por defecto; en bici, el de [BikeLapMode] (spec 011, RF-8.1: mismas reglas).
 */
class ActivityLapTracker(
    private val sensitivity: GaitSensitivity = GaitSensitivity.NORMAL,
    classifier: GaitClassify = GaitClassifier::classify
) {

    private val segmenter = GaitSegmenter(sensitivity, classifier)

    /** Segundos desde el inicio de la primera vuelta sin fijar */
    private val seconds = ArrayDeque<ActivitySecond>()

    /** Último tramo ya unido (L); [lastFixed] = ya publicado como vuelta (solo le puede seguir C, largo y distinto) */
    private var last: GaitSegment? = null
    private var lastFixed = false

    /** Tramos cortos del principio, aún sin tramo largo al que pegarse (RF-2.4) */
    private var leadStartSec: Int? = null
    private var leadStartM = 0f
    private val leadDurations = LinkedHashMap<GaitKind, Int>()

    fun onSecond(s: ActivitySecond): ActivityTick {
        seconds.addLast(s)
        val fixed = mutableListOf<ActivityLap>()
        val closed = segmenter.onSample(s.toGaitSample())
        closed.forEach { absorb(it, fixed) }
        fixIfSafe(s.tSec, fixed)
        return ActivityTick(fixed, changedTo = if (closed.isNotEmpty()) segmenter.currentKind else null)
    }

    /**
     * Cierra al Detener con las reglas de [GaitSegmenter.segment] (RF-2.6). La última vuelta se descarta si dura
     * menos de [LapGuard.MIN_DURATION_SECONDS] (RF-6.6). Deja el tracker vacío, listo para otra ruta.
     * Los contadores finales son los del último segundo recibido.
     */
    fun finish(endSec: Int, endWallMs: Long, endDistanceM: Float): List<ActivityLap> {
        val lastSecond = seconds.lastOrNull() ?: return emptyList<ActivityLap>().also { reset() }
        val out = mutableListOf<ActivityLap>()
        val closing = segmenter.finish(endSec.coerceAtLeast(lastSecond.tSec), endDistanceM)
        closing?.let { absorb(it, out) }

        val finalSegment = last ?: closing?.let { allShortSegment(it) }
        if (finalSegment != null && !lastFixed) {
            val lap = lapOf(finalSegment, endWallMs, lastSecond.counters, isFinal = true)
            if (LapGuard.check(lap.durationSec) == LapGuard.Verdict.OK) out += lap
        }
        reset()
        return out
    }

    fun reset() {
        segmenter.reset()
        seconds.clear()
        last = null
        lastFixed = false
        leadStartSec = null
        leadStartM = 0f
        leadDurations.clear()
    }

    /** Un paso de [GaitSegmenter.mergeShort] con el tramo en bruto [seg] que acaba de cerrarse */
    private fun absorb(seg: GaitSegment, fixed: MutableList<ActivityLap>) {
        val short = seg.durationSec < sensitivity.minDurationFor(seg.kind)
        val l = last
        when {
            short && l != null -> last = l.copy(endSec = seg.endSec, endM = seg.endM)
            short -> {
                if (leadStartSec == null) { leadStartSec = seg.startSec; leadStartM = seg.startM }
                leadDurations[seg.kind] = (leadDurations[seg.kind] ?: 0) + seg.durationSec
            }
            l != null && l.kind == seg.kind -> last = l.copy(endSec = seg.endSec, endM = seg.endM)
            else -> {
                if (l != null && !lastFixed) fix(l, fixed)
                val start = leadStartSec
                last = if (start != null) seg.copy(startSec = start, startM = leadStartM) else seg
                lastFixed = false
                leadStartSec = null
                leadDurations.clear()
            }
        }
    }

    /** §5.1: L queda fija si C es de otra actividad y ya no puede quedar corto */
    private fun fixIfSafe(nowSec: Int, fixed: MutableList<ActivityLap>) {
        val l = last ?: return
        if (lastFixed) return
        val currentKind = segmenter.currentKind ?: return
        if (currentKind == l.kind) return
        val safeEnd = segmenter.pendingChangeSec ?: nowSec
        if (safeEnd - segmenter.currentStartSec >= sensitivity.minDurationFor(currentKind)) {
            fix(l, fixed)
            lastFixed = true
        }
    }

    private fun fix(segment: GaitSegment, fixed: MutableList<ActivityLap>) {
        val endSecond = seconds.firstOrNull { it.tSec >= segment.endSec } ?: seconds.last()
        fixed += lapOf(segment, endSecond.wallMs, endSecond.counters, isFinal = false)
        while (seconds.isNotEmpty() && seconds.first().tSec < segment.endSec) seconds.removeFirst()
    }

    /** Todos los tramos fueron cortos: uno solo con la actividad que más tiempo suma (igual que [GaitSegmenter.mergeShort]) */
    private fun allShortSegment(closing: GaitSegment): GaitSegment? {
        val start = leadStartSec ?: return null
        val kind = leadDurations.maxByOrNull { it.value }?.key ?: return null
        return GaitSegment(kind, start, closing.endSec, leadStartM, closing.endM)
    }

    /** Métricas sobre los segundos guardados de [segment]: [startSec, endSec), o hasta el final si es la última */
    private fun lapOf(segment: GaitSegment, endWallMs: Long, endCounters: BlockCounters, isFinal: Boolean): ActivityLap {
        val inLap = seconds.filter { it.tSec >= segment.startSec && (isFinal || it.tSec < segment.endSec) }
        val startSecond = inLap.firstOrNull() ?: seconds.first()
        val hr = DualSlotSamples()
        val cadence = DualSlotSamples()
        inLap.forEach { s ->
            s.hr1?.takeIf { it > 0 }?.let { hr.add(0, it.toFloat()) }
            s.hr2?.takeIf { it > 0 }?.let { hr.add(1, it.toFloat()) }
            s.bikeCadence1?.takeIf { it > 0f }?.let { cadence.add(0, it) }
            s.bikeCadence2?.takeIf { it > 0f }?.let { cadence.add(1, it) }
        }
        val metrics = LapBlockMetrics.of(startSecond.counters, endCounters, bikeSensorUsed = !cadence.isEmpty())
        return ActivityLap(
            kind = segment.kind,
            startSec = segment.startSec,
            endSec = segment.endSec,
            startM = segment.startM,
            endM = segment.endM,
            startWallMs = startSecond.wallMs,
            endWallMs = endWallMs,
            avgHr = hr.primaryAvg()?.toInt(),
            maxHr = hr.primaryMax()?.toInt(),
            avgBikeCadence = cadence.primaryAvg(),
            maxSpeedKmh = inLap.maxOfOrNull { it.speedKmh } ?: 0f,
            steps = metrics.steps,
            elevationGainM = metrics.elevationGain,
            cadenceSource = metrics.cadenceSource
        )
    }
}
