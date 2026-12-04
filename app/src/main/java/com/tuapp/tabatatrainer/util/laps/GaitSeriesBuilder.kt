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
 *   dos puntos que lo rodean. Los segundos dentro de un hueco de más de [MAX_GAP_MS] no generan muestra, salvo que
 *   sea una parada con el GPS callado (abajo).
 * - Spec 011, R5 (RF-5.1, RF-5.2, D5): un hueco de más de [MAX_GAP_MS] es una **parada con el GPS callado** si los dos
 *   puntos que lo rodean están a ≤ [STOP_GAP_MAX_M] uno de otro **y** hay lecturas grabadas (cualquier fila de Room:
 *   pulso, cadencia o pasos) en ≥ [STOP_GAP_MIN_COVERAGE] de sus segundos. Entonces cada segundo del hueco es una
 *   muestra con velocidad 0 y la distancia del último punto. Si falla cualquiera de las dos (pausa, ruta sin sensores,
 *   GPS perdido en marcha), sin muestras, como en la 010.
 * - Pasos/min y pulso (HR1) salen de la lectura de ese mismo segundo (`timestamp / 1000`), o null si no la hay.
 *   Spec 011 (T-09): también la cadencia de bici (> 0), que solo mira [BikeClassifier.byCadence].
 * - `tSec` cuenta solo los segundos con muestra (lo más parecido al cronómetro, que no avanza en pausa).
 *
 * Kotlin puro (sin Android). Port en `specs/011-bike-mode/herramientas/stop_gap_port.py`.
 */
object GaitSeriesBuilder {

    const val MAX_GAP_MS = 10_000L
    const val MAX_JUMP_SPEED_MS = 50.0
    /** Spec 011, RF-5.1 (a): distancia máxima entre los dos puntos que rodean una parada con el GPS callado */
    const val STOP_GAP_MAX_M = 25.0
    /** Spec 011, RF-5.1 (b): parte mínima de los segundos del hueco con lectura grabada */
    const val STOP_GAP_MIN_COVERAGE = 0.8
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
                if (isStopGap(a, b, wall, bySecond)) {
                    // Parada con el GPS callado (RF-5.1): parado, en la distancia del último punto
                    while (wall <= b.timestamp) {
                        val reading = bySecond[wall / MS_PER_SEC]
                        samples += GaitSample(
                            tSec = samples.size,
                            distanceM = cumulative[i].toFloat(),
                            speedKmh = 0f,
                            spm = reading?.stepCadence?.takeIf { it > 0 },
                            hr = reading?.heartRate?.takeIf { it > 0 },
                            bikeCadence = reading.bikeCadence()
                        )
                        wall += MS_PER_SEC
                    }
                } else {
                    // Hueco: se salta hasta el primer segundo de la rejilla que cae en b o después
                    val steps = (b.timestamp - wall + MS_PER_SEC - 1) / MS_PER_SEC
                    wall += steps.coerceAtLeast(0) * MS_PER_SEC
                }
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
                    hr = reading?.heartRate?.takeIf { it > 0 },
                    bikeCadence = reading.bikeCadence()
                )
                wall += MS_PER_SEC
            }
        }
        return samples
    }

    /**
     * Spec 011, RF-10.3 (`plan.md` §8 bis): serie de una sesión sin GPS (spinning), solo con las lecturas grabadas.
     * Una muestra por segundo con lectura (si hay dos en el mismo segundo, la primera), en orden, con velocidad 0 y
     * distancia 0; `tSec` cuenta las muestras, como en [build]. Así [BikeClassifier.byCadence] da Parado sin cadencia.
     */
    fun buildFromReadings(readings: List<SensorReadingEntity>): List<GaitSample> =
        readings.sortedBy { it.timestamp }
            .distinctBy { it.timestamp / MS_PER_SEC }
            .mapIndexed { index, reading ->
                GaitSample(
                    tSec = index,
                    distanceM = 0f,
                    speedKmh = 0f,
                    spm = reading.stepCadence?.takeIf { it > 0 },
                    hr = reading.heartRate?.takeIf { it > 0 },
                    bikeCadence = reading.bikeCadence()
                )
            }

    /** Cadencia del cadenciómetro de la lectura (C1 o C2, RF-2.4), solo si es > 0 (spec 011, `plan.md` §8 bis) */
    private fun SensorReadingEntity?.bikeCadence(): Float? = this?.cadence?.takeIf { it > 0f }

    /**
     * RF-5.1: el hueco de [a] a [b] (segundos de la rejilla de [firstWall] a `b.timestamp`) es una parada si los dos
     * puntos están a ≤ [STOP_GAP_MAX_M] y hay lectura en ≥ [STOP_GAP_MIN_COVERAGE] de esos segundos
     */
    private fun isStopGap(
        a: GpsPointEntity,
        b: GpsPointEntity,
        firstWall: Long,
        bySecond: Map<Long, SensorReadingEntity>
    ): Boolean {
        if (haversineM(a.latitude, a.longitude, b.latitude, b.longitude) > STOP_GAP_MAX_M) return false
        var seconds = 0
        var withReading = 0
        var w = firstWall
        while (w <= b.timestamp) {
            seconds++
            if ((w / MS_PER_SEC) in bySecond) withReading++
            w += MS_PER_SEC
        }
        return seconds > 0 && withReading.toDouble() / seconds >= STOP_GAP_MIN_COVERAGE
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
