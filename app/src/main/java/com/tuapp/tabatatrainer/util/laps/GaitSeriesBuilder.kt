package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.data.local.GpsPointEntity
import com.tuapp.tabatatrainer.data.local.SensorReadingEntity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Spec 010, fase A (R4): convierte los puntos GPS y las lecturas guardadas en Room en una muestra por segundo
 * ([GaitSample]) para [GaitSegmenter.segment].
 *
 * - Distancia acumulada = suma de haversine entre puntos seguidos. No suma: un salto de más de
 *   [MAX_JUMP_SPEED_MS] (salto de GPS), un hueco de más de [MAX_GAP_MS] (pausa o pérdida de GPS) ni dos puntos con
 *   la misma hora.
 * - Una muestra por segundo de reloj desde el primer punto, con la distancia y la velocidad interpoladas entre los
 *   dos puntos que lo rodean. Los segundos dentro de un hueco de más de [MAX_GAP_MS] no generan muestra.
 * - Pasos/min y pulso (HR1) salen de la lectura de ese mismo segundo (`timestamp / 1000`), o null si no la hay.
 * - `tSec` cuenta solo los segundos con muestra (lo más parecido al cronómetro, que no avanza en pausa).
 *
 * Kotlin puro (sin Android).
 */
object GaitSeriesBuilder {

    const val MAX_GAP_MS = 10_000L
    const val MAX_JUMP_SPEED_MS = 50.0
    private const val EARTH_RADIUS_M = 6_371_000.0
    private const val MS_PER_SEC = 1_000L

    fun build(points: List<GpsPointEntity>, readings: List<SensorReadingEntity>): List<GaitSample> {
        val sorted = points.sortedBy { it.timestamp }
        if (sorted.size < 2) return emptyList()

        val cumulative = cumulativeDistances(sorted)
        val bySecond = readings.associateBy { it.timestamp / MS_PER_SEC }

        val samples = mutableListOf<GaitSample>()
        var wall = sorted.first().timestamp
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            val spanMs = b.timestamp - a.timestamp
            if (spanMs > MAX_GAP_MS) {
                // Hueco: se salta hasta el primer segundo de la rejilla que cae en b o después
                val steps = (b.timestamp - wall + MS_PER_SEC - 1) / MS_PER_SEC
                wall += steps.coerceAtLeast(0) * MS_PER_SEC
                continue
            }
            val segmentSpeedKmh = if (spanMs > 0) {
                ((cumulative[i + 1] - cumulative[i]) / (spanMs / 1000.0) * 3.6).toFloat()
            } else 0f
            val speedA = pointSpeedKmh(a) ?: segmentSpeedKmh
            val speedB = pointSpeedKmh(b) ?: segmentSpeedKmh
            while (wall <= b.timestamp) {
                val f = if (spanMs > 0) (wall - a.timestamp).toDouble() / spanMs else 0.0
                val reading = bySecond[wall / MS_PER_SEC]
                samples += GaitSample(
                    tSec = samples.size,
                    distanceM = (cumulative[i] + f * (cumulative[i + 1] - cumulative[i])).toFloat(),
                    speedKmh = (speedA + f * (speedB - speedA)).toFloat(),
                    spm = reading?.stepCadence?.takeIf { it > 0 },
                    hr = reading?.heartRate?.takeIf { it > 0 }
                )
                wall += MS_PER_SEC
            }
        }
        return samples
    }

    /** Distancia acumulada (m) en cada punto, sin saltos, huecos ni puntos con la misma hora */
    private fun cumulativeDistances(points: List<GpsPointEntity>): DoubleArray {
        val out = DoubleArray(points.size)
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val spanMs = b.timestamp - a.timestamp
            val d = haversineM(a.latitude, a.longitude, b.latitude, b.longitude)
            val counts = spanMs in 1..MAX_GAP_MS && d / (spanMs / 1000.0) <= MAX_JUMP_SPEED_MS
            out[i] = out[i - 1] + if (counts) d else 0.0
        }
        return out
    }

    /** Velocidad del punto en km/h, o null si no la trae */
    private fun pointSpeedKmh(p: GpsPointEntity): Float? = p.speed?.takeIf { it >= 0f }?.let { it * 3.6f }

    fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return EARTH_RADIUS_M * 2 * atan2(sqrt(h), sqrt(1 - h))
    }
}
