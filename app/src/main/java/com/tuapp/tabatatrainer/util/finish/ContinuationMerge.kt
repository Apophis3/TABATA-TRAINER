package com.tuapp.tabatatrainer.util.finish

import com.tuapp.tabatatrainer.data.local.WorkoutSessionEntity
import com.tuapp.tabatatrainer.util.laps.StrideBin
import com.tuapp.tabatatrainer.util.laps.StrideSpeedBins
import kotlin.math.roundToInt

/**
 * Spec 019, D5 / plan §5: cifras de la salida original después de unirle un tramo nuevo ([part]).
 *
 * - Suma: tiempo en movimiento, distancia, desnivel y pasos. El hueco entre tramos no suma tiempo: cuenta como pausa
 *   (el tiempo total de reloj va de `startTime` del original a `endTime` del tramo).
 * - Medias de pulso y cadencia: ponderadas por el tiempo en movimiento de cada tramo que tenga dato.
 * - Máximos: el mayor; mínimos: el menor de los que hay.
 * - Velocidad media = distancia / tiempo; zancada = distancia / pasos; pasos/min = pasos / tiempo.
 * - Zancada por velocidad (spec 009): se suman los tramos de velocidad de los dos.
 * - Deporte (spec 011): el del tramo con más tiempo; si empatan, el del original.
 *
 * Lo demás (id, inicio, ajustes de Tabata, notas, valoración) se queda como en el original.
 * Kotlin puro (sin Android).
 */
object ContinuationMerge {

    fun merge(original: WorkoutSessionEntity, part: WorkoutSessionEntity): WorkoutSessionEntity {
        val t1 = original.totalTimeSeconds.coerceAtLeast(0)
        val t2 = part.totalTimeSeconds.coerceAtLeast(0)
        val time = t1 + t2
        val distance = sumOrNull(original.totalDistanceMeters, part.totalDistanceMeters)
        val steps = sumOrNull(original.totalSteps, part.totalSteps)?.takeIf { it > 0 }

        return original.copy(
            endTime = part.endTime ?: original.endTime,
            totalTimeSeconds = time,
            completedRounds = original.completedRounds + part.completedRounds,
            avgHeartRate = weighted(original.avgHeartRate, t1, part.avgHeartRate, t2)?.roundToInt(),
            maxHeartRate = maxOrNull(original.maxHeartRate, part.maxHeartRate),
            minHeartRate = minOrNull(original.minHeartRate, part.minHeartRate),
            avgHeartRate2 = weighted(original.avgHeartRate2, t1, part.avgHeartRate2, t2)?.roundToInt(),
            maxHeartRate2 = maxOrNull(original.maxHeartRate2, part.maxHeartRate2),
            minHeartRate2 = minOrNull(original.minHeartRate2, part.minHeartRate2),
            avgCadence = weighted(original.avgCadence, t1, part.avgCadence, t2)?.toFloat(),
            maxCadence = maxOrNull(original.maxCadence, part.maxCadence),
            totalDistanceMeters = distance,
            avgSpeedKmh = if (distance != null && time > 0) distance / time * 3.6f else original.avgSpeedKmh,
            maxSpeedKmh = maxOrNull(original.maxSpeedKmh, part.maxSpeedKmh),
            elevationGain = sumOrNull(original.elevationGain, part.elevationGain),
            totalSteps = steps,
            avgStrideM = if (steps != null && distance != null && distance > 0f) distance / steps else null,
            avgStepCadence = if (steps != null && time > 0) steps * 60f / time else null,
            strideBySpeed = mergeStride(original.strideBySpeed, part.strideBySpeed),
            sport = if (t2 > t1) part.sport ?: original.sport else original.sport ?: part.sport,
            isCompleted = original.isCompleted || part.isCompleted
        )
    }

    /** Suma los tramos de velocidad de las dos zancadas guardadas; sin ninguno → null. */
    fun mergeStride(a: String?, b: String?): String? {
        val all = StrideSpeedBins.decode(a) + StrideSpeedBins.decode(b)
        if (all.isEmpty()) return null
        val merged = all.groupBy { it.lowKmh }.map { (low, bins) ->
            StrideBin(low, bins.sumOf { it.steps }, bins.sumOf { it.distanceM }, bins.sumOf { it.seconds })
        }
        return StrideSpeedBins.encode(merged)
    }

    /** Media ponderada por tiempo de los que tienen dato (> 0); sin ninguno → null. */
    private fun weighted(a: Number?, ta: Int, b: Number?, tb: Int): Double? {
        val parts = listOf(a to ta, b to tb).filter { (v, _) -> v != null && v.toDouble() > 0.0 }
        if (parts.isEmpty()) return null
        val weight = parts.sumOf { it.second }
        if (weight <= 0) return parts.map { it.first!!.toDouble() }.average()   // sin tiempo: media simple
        return parts.sumOf { (v, t) -> v!!.toDouble() * t } / weight
    }

    private fun <T : Comparable<T>> maxOrNull(a: T?, b: T?): T? = listOfNotNull(a, b).maxOrNull()

    /** El menor de los que hay; un 0 es «sin dato» y no cuenta. */
    private fun <T> minOrNull(a: T?, b: T?): T? where T : Number, T : Comparable<T> =
        listOfNotNull(a, b).filter { it.toDouble() > 0.0 }.minOrNull()

    private fun sumOrNull(a: Float?, b: Float?): Float? = if (a == null && b == null) null else (a ?: 0f) + (b ?: 0f)

    private fun sumOrNull(a: Int?, b: Int?): Int? = if (a == null && b == null) null else (a ?: 0) + (b ?: 0)
}
