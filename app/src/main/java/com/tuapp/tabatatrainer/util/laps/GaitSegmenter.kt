package com.tuapp.tabatatrainer.util.laps

/**
 * Actividad de un segundo o de un tramo. A pie (spec 010, R1): [RUN], [WALK]. En bici (spec 011, R7): [RIDE] por
 * velocidad; [INTERVAL] y [RECOVERY] por cadencia. Por pulso, a pie y en bici (spec 013, D1): zonas de Pallarés
 * [R0]…[R4] ([PulseZones]). [STOPPED] es común. Se guarda por nombre (`lap_records.label`): no cambiar los nombres.
 * [STOPPED] va el último para que los resúmenes la pongan al final.
 */
enum class GaitKind { RUN, WALK, RIDE, INTERVAL, RECOVERY, REST, R0, R1, R2, R3, R3_PLUS, R4, STOPPED }

/** Clasifica un segundo a partir de la clase del anterior (spec 011, `plan.md` §7): a pie o uno de bici */
typealias GaitClassify = (sample: GaitSample, previous: GaitKind?) -> GaitKind

/**
 * Sensibilidad de los cortes (spec 010, RF-3.1).
 * [confirmSec] = segundos para confirmar andar/correr; [stopMinSec] = parada mínima (y ventana para confirmarla);
 * [minSegmentSec] = tramo mínimo de andar/correr (uno más corto se une al anterior, RF-2.4).
 */
enum class GaitSensitivity(val confirmSec: Int, val stopMinSec: Int, val minSegmentSec: Int) {
    SOFT(25, 20, 45),
    NORMAL(15, 10, 30),
    TWITCHY(8, 6, 15);

    /** Ventana de confirmación para pasar a [kind] */
    fun windowFor(kind: GaitKind): Int = if (kind == GaitKind.STOPPED) stopMinSec else confirmSec

    /** Duración mínima de un tramo de [kind]: las paradas usan su propio mínimo (RF-2.3/RF-2.4) */
    fun minDurationFor(kind: GaitKind): Int = if (kind == GaitKind.STOPPED) stopMinSec else minSegmentSec
}

/**
 * Una muestra por segundo en marcha. [tSec] = segundos de cronómetro (no avanza en pausa);
 * [distanceM] = distancia acumulada; [spm] = pasos/min (null = sin dato de pasos ese segundo);
 * [hr] = pulso: HR1 o, si no hay, HR2 (spec 013, D5); lo usan los resúmenes y [HrZoneClassifier].
 * [bikeCadence] = rpm del cadenciómetro ese segundo (spec 011, plan §7); null = sin dato. Solo la usa
 * [BikeClassifier.byCadence]. Sin GPS (spinning), [speedKmh] = 0 y [distanceM] = 0.
 */
data class GaitSample(
    val tSec: Int,
    val distanceM: Float,
    val speedKmh: Float,
    val spm: Int? = null,
    val hr: Int? = null,
    val bikeCadence: Float? = null
)

/** Tramo contiguo de una misma actividad: de [startSec]/[startM] a [endSec]/[endM] */
data class GaitSegment(
    val kind: GaitKind,
    val startSec: Int,
    val endSec: Int,
    val startM: Float,
    val endM: Float
) {
    val durationSec: Int get() = endSec - startSec
    val distanceM: Float get() = endM - startM

    /** Ritmo (s/km); null si es una parada o mide menos de [MIN_PACE_METERS] (RF-4.4) */
    val paceSecPerKm: Int?
        get() = if (kind == GaitKind.STOPPED || distanceM < MIN_PACE_METERS) null
        else PaceCalculator.secPerKm(durationSec, distanceM)

    companion object {
        const val MIN_PACE_METERS = 50f
    }
}

/** Clasifica un segundo como correr / andar / parado (spec 010, R1). Sin estado: lo anterior entra por parámetro. */
object GaitClassifier {
    const val RUN_MIN_SPM = 145
    const val WALK_MAX_SPM = 135
    const val WALK_MIN_SPM = 60
    /** RF-1.5: por debajo del mínimo de andar; los pasos/min (media de 10 s) tardan en bajar al pararse */
    const val STOP_MAX_SPM = 60
    const val RUN_MIN_SPEED_WITH_STEPS = 3f
    const val RUN_MIN_SPEED_KMH = 8f
    const val WALK_MAX_SPEED_KMH = 7f
    const val WALK_MIN_SPEED_KMH = 2f
    const val STOP_MAX_SPEED_KMH = 1.5f

    /**
     * @param previous clase del segundo anterior (histéresis, RF-1.2/RF-1.4/RF-1.6). Si es null y el segundo cae en
     * una zona dudosa, se toma «andar» (lo más prudente: no crea tramos de correr ni paradas).
     */
    fun classify(sample: GaitSample, previous: GaitKind?): GaitKind {
        val speed = sample.speedKmh
        val spm = sample.spm ?: return bySpeed(speed, previous)
        return bySteps(speed, spm, previous)
    }

    /** A pie · Velocidad (spec 012, RF-5.2): solo la velocidad GPS, sin mirar los pasos */
    fun bySpeedOnly(sample: GaitSample, previous: GaitKind?): GaitKind = bySpeed(sample.speedKmh, previous)

    private fun bySteps(speed: Float, spm: Int, previous: GaitKind?): GaitKind {
        return when {
            speed < STOP_MAX_SPEED_KMH && spm < STOP_MAX_SPM -> GaitKind.STOPPED   // RF-1.5
            spm >= RUN_MIN_SPM && speed < RUN_MIN_SPEED_WITH_STEPS -> GaitKind.WALK // RF-1.3
            spm >= RUN_MIN_SPM -> GaitKind.RUN                                     // RF-1.2
            spm in WALK_MIN_SPM..WALK_MAX_SPM -> GaitKind.WALK
            else -> previous ?: GaitKind.WALK                                      // RF-1.6
        }
    }

    /** Solo con la velocidad GPS (RF-1.4/RF-1.5) */
    private fun bySpeed(speed: Float, previous: GaitKind?): GaitKind = when {
        speed < STOP_MAX_SPEED_KMH -> GaitKind.STOPPED
        speed >= RUN_MIN_SPEED_KMH -> GaitKind.RUN
        speed >= WALK_MIN_SPEED_KMH && speed <= WALK_MAX_SPEED_KMH -> GaitKind.WALK
        else -> previous ?: GaitKind.WALK
    }
}

/**
 * Trocea una salida en tramos de correr / andar / parado (spec 010, R2).
 *
 * - Un cambio se confirma cuando la actividad nueva ocupa al menos el 80 % de los segundos de su ventana
 *   ([GaitSensitivity.windowFor]), contada desde su primer segundo (RF-2.1).
 * - El corte es retroactivo: el tramo nuevo empieza en ese primer segundo (RF-2.2).
 * - Si el candidato no se confirma, se prueba con el siguiente segundo distinto del tramo en curso.
 * - [onSample] devuelve los tramos **en bruto** que se cierran; la unión de tramos cortos (RF-2.4) la hace
 *   [mergeShort]. [segment] hace todo el proceso en diferido.
 * - Sin Android y sin reloj: todo entra por parámetro. El llamante no pasa muestras en pausa (RF-2.5).
 * - [classifier] decide la actividad de cada segundo: a pie por defecto; en bici, uno de [BikeClassifier]
 *   (spec 011, RF-8.1: mismas reglas de corte).
 */
class GaitSegmenter(
    private val sensitivity: GaitSensitivity = GaitSensitivity.NORMAL,
    private val classifier: GaitClassify = GaitClassifier::classify
) {

    private class Classified(val sample: GaitSample, val kind: GaitKind)

    private var current: GaitKind? = null
    private var startSec = 0
    private var startM = 0f
    private var previousKind: GaitKind? = null

    /** Segundos desde el candidato a cambio (incluido); vacío si no hay candidato */
    private val tail = ArrayDeque<Classified>()

    /** Actividad del tramo en curso (null antes de la primera muestra) */
    val currentKind: GaitKind? get() = current

    /** Segundo en que empezó el tramo en curso (bruto, sin unir cortos); 0 antes de la primera muestra */
    val currentStartSec: Int get() = startSec

    /**
     * Primer segundo de un cambio aún sin confirmar (null si no hay). Como el corte es retroactivo, el tramo en
     * curso puede acabar cerrándose en ese segundo: lo que dura «seguro» llega hasta aquí, no hasta ahora.
     */
    val pendingChangeSec: Int? get() = tail.firstOrNull()?.sample?.tSec

    fun reset() {
        current = null
        startSec = 0
        startM = 0f
        previousKind = null
        tail.clear()
    }

    /** @return los tramos que se cierran con esta muestra (vacío casi siempre) */
    fun onSample(sample: GaitSample): List<GaitSegment> {
        val kind = classifier(sample, previousKind)
        previousKind = kind
        if (current == null) {
            current = kind
            startSec = sample.tSec
            startM = sample.distanceM
            return emptyList()
        }
        tail.addLast(Classified(sample, kind))
        return evaluate()
    }

    /**
     * Cierra el tramo en curso en [endSec]/[endM] (RF-2.6). Un cambio sin confirmar no corta.
     * @return el último tramo, o null si no llegó ninguna muestra
     */
    fun finish(endSec: Int, endM: Float): GaitSegment? {
        val kind = current ?: return null
        val last = GaitSegment(kind, startSec, endSec.coerceAtLeast(startSec), startM, endM.coerceAtLeast(startM))
        reset()
        return last
    }

    private fun evaluate(): List<GaitSegment> {
        val closed = mutableListOf<GaitSegment>()
        while (true) {
            while (tail.isNotEmpty() && tail.first().kind == current) tail.removeFirst()
            if (tail.isEmpty()) break
            val candidate = tail.first()
            val window = sensitivity.windowFor(candidate.kind)
            if (tail.size < window) break
            val hits = tail.take(window).count { it.kind == candidate.kind }
            if (hits * 5 >= window * 4) {
                closed += GaitSegment(current!!, startSec, candidate.sample.tSec, startM, candidate.sample.distanceM)
                current = candidate.kind
                startSec = candidate.sample.tSec
                startM = candidate.sample.distanceM
            }
            tail.removeFirst()
        }
        return closed
    }

    companion object {

        /** Proceso completo en diferido (fase A): muestras de toda la salida → tramos ya unidos */
        fun segment(
            samples: List<GaitSample>,
            sensitivity: GaitSensitivity = GaitSensitivity.NORMAL,
            classifier: GaitClassify = GaitClassifier::classify
        ): List<GaitSegment> {
            if (samples.isEmpty()) return emptyList()
            val segmenter = GaitSegmenter(sensitivity, classifier)
            val raw = mutableListOf<GaitSegment>()
            samples.forEach { raw += segmenter.onSample(it) }
            val last = samples.last()
            segmenter.finish(last.tSec, last.distanceM)?.let { raw += it }
            return mergeShort(raw, sensitivity)
        }

        /**
         * RF-2.4: un tramo más corto que su mínimo ([GaitSensitivity.minDurationFor]) se une al anterior; si va al
         * principio, al siguiente. Después se juntan los tramos seguidos de la misma actividad.
         * Si todos son cortos, queda uno solo con la actividad que más tiempo suma.
         */
        fun mergeShort(segments: List<GaitSegment>, sensitivity: GaitSensitivity): List<GaitSegment> {
            if (segments.isEmpty()) return emptyList()
            val out = mutableListOf<GaitSegment>()
            var leadStartSec: Int? = null
            var leadStartM = 0f
            for (seg in segments) {
                val short = seg.durationSec < sensitivity.minDurationFor(seg.kind)
                val last = out.lastOrNull()
                when {
                    short && last != null -> out[out.lastIndex] = last.copy(endSec = seg.endSec, endM = seg.endM)
                    short -> if (leadStartSec == null) { leadStartSec = seg.startSec; leadStartM = seg.startM }
                    last != null && last.kind == seg.kind -> out[out.lastIndex] = last.copy(endSec = seg.endSec, endM = seg.endM)
                    else -> {
                        val start = leadStartSec
                        out += if (start != null) seg.copy(startSec = start, startM = leadStartM) else seg
                        leadStartSec = null
                    }
                }
            }
            if (out.isEmpty()) {
                val kind = segments.groupBy { it.kind }.maxByOrNull { (_, s) -> s.sumOf { it.durationSec } }!!.key
                val first = segments.first()
                val lastSeg = segments.last()
                return listOf(GaitSegment(kind, first.startSec, lastSeg.endSec, first.startM, lastSeg.endM))
            }
            return out
        }
    }
}
