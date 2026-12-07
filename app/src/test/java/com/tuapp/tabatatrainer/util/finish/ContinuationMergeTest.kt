package com.tuapp.tabatatrainer.util.finish

import com.tuapp.tabatatrainer.data.local.WorkoutSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 019, D5 / plan §5: cifras de la salida después de unirle un tramo nuevo */
class ContinuationMergeTest {

    private fun session(
        id: String,
        start: Long,
        end: Long?,
        seconds: Int,
        distance: Float? = null,
        avgHr: Int? = null, maxHr: Int? = null, minHr: Int? = null,
        avgCad: Float? = null, maxCad: Float? = null,
        steps: Int? = null,
        elevation: Float? = null,
        stride: String? = null,
        sport: String? = "BIKE",
        maxSpeed: Float? = null
    ) = WorkoutSessionEntity(
        id = id, startTime = start, endTime = end,
        warmupSeconds = 0, workSeconds = 0, restSeconds = 0, totalRounds = 0,
        totalTimeSeconds = seconds, totalDistanceMeters = distance,
        avgHeartRate = avgHr, maxHeartRate = maxHr, minHeartRate = minHr,
        avgCadence = avgCad, maxCadence = maxCad,
        totalSteps = steps, elevationGain = elevation, strideBySpeed = stride,
        sport = sport, maxSpeedKmh = maxSpeed, gpsEnabled = true, activityType = "FREE_RIDE", isCompleted = true
    )

    // Las dos rutas del 2026-12-07 (copia de la base del S22): la corta que se cerró sin querer y la larga
    private val short = session(
        "2471e302", 1_796_645_260_870, 1_796_645_505_828, 243, distance = 326.56427f,
        avgCad = 9.803279f, maxCad = 61f, elevation = 0f, maxSpeed = 14.4f
    )
    private val long = session(
        "af005438", 1_796_645_611_717, 1_796_650_285_712, 4649, distance = 14292.593f,
        avgHr = 114, maxHr = 168, minHr = 60, avgCad = 11.662985f, maxCad = 115f, steps = 77,
        elevation = 390.1535f, stride = "9:30:29.9:10;11:47:102.0:30", maxSpeed = 39.852f
    )

    @Test
    fun the_two_rides_of_2026_12_07_join_into_one() {
        val m = ContinuationMerge.merge(short, long)
        assertEquals("2471e302", m.id)
        assertEquals(short.startTime, m.startTime)
        assertEquals(long.endTime, m.endTime)               // el hueco 12:11–12:13 queda como pausa
        assertEquals(4892, m.totalTimeSeconds)              // 243 + 4649: el hueco no suma
        assertEquals(14619.157f, m.totalDistanceMeters!!, 0.01f)
        assertEquals(10.758f, m.avgSpeedKmh!!, 0.001f)
        assertEquals(39.852f, m.maxSpeedKmh!!, 0.001f)
        assertEquals(114, m.avgHeartRate)                   // solo la larga tenía pulso
        assertEquals(168, m.maxHeartRate)
        assertEquals(60, m.minHeartRate)
        assertEquals(11.5706f, m.avgCadence!!, 0.001f)      // ponderada por tiempo
        assertEquals(115f, m.maxCadence!!, 0.001f)
        assertEquals(390.1535f, m.elevationGain!!, 0.001f)
        assertEquals(77, m.totalSteps)
        assertEquals("BIKE", m.sport)
        assertEquals("9:30:29.9:10;11:47:102.0:30", m.strideBySpeed)
    }

    @Test
    fun heart_rate_average_is_weighted_by_time_and_zero_min_is_ignored() {
        val a = session("a", 0, 100_000, 100, avgHr = 100, maxHr = 120, minHr = 0)
        val b = session("b", 200_000, 500_000, 300, avgHr = 140, maxHr = 170, minHr = 90)
        val m = ContinuationMerge.merge(a, b)
        assertEquals(130, m.avgHeartRate)                   // (100·100 + 140·300) / 400
        assertEquals(170, m.maxHeartRate)
        assertEquals(90, m.minHeartRate)                    // el 0 es «sin dato»
    }

    @Test
    fun nothing_on_both_sides_stays_empty() {
        val a = session("a", 0, 1000, 60, sport = null)
        val b = session("b", 2000, 3000, 60, sport = null)
        val m = ContinuationMerge.merge(a, b)
        assertNull(m.totalDistanceMeters)
        assertNull(m.avgHeartRate)
        assertNull(m.avgCadence)
        assertNull(m.totalSteps)
        assertNull(m.avgStrideM)
        assertNull(m.avgStepCadence)
        assertNull(m.strideBySpeed)
        assertNull(m.elevationGain)
        assertNull(m.sport)
    }

    @Test
    fun steps_give_stride_and_steps_per_minute() {
        val a = session("a", 0, 1, 600, distance = 1000f, steps = 1500, sport = "FOOT")
        val b = session("b", 2, 3, 600, distance = 1000f, steps = 1500, sport = "FOOT")
        val m = ContinuationMerge.merge(a, b)
        assertEquals(3000, m.totalSteps)
        assertEquals(2000f / 3000f, m.avgStrideM!!, 0.0001f)
        assertEquals(150f, m.avgStepCadence!!, 0.001f)      // 3000 pasos en 20 min
    }

    @Test
    fun sport_is_the_one_of_the_longer_part() {
        val foot = session("a", 0, 1, 300, sport = "FOOT")
        val bike = session("b", 2, 3, 900, sport = "BIKE")
        assertEquals("BIKE", ContinuationMerge.merge(foot, bike).sport)
        assertEquals("BIKE", ContinuationMerge.merge(bike, foot).sport)
        assertEquals("FOOT", ContinuationMerge.merge(foot, session("c", 2, 3, 300, sport = "BIKE")).sport)   // empate
    }

    @Test
    fun stride_bins_are_added_by_speed() {
        assertEquals(
            "3:150:120.0:60;4:300:250.0:110;5:50:45.0:20",
            ContinuationMerge.mergeStride("3:100:80.0:40;4:200:170.0:80", "3:50:40.0:20;4:100:80.0:30;5:50:45.0:20")
        )
        assertEquals("4:10:8.0:5", ContinuationMerge.mergeStride(null, "4:10:8.0:5"))
        assertNull(ContinuationMerge.mergeStride(null, ""))
    }
}
