package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.data.local.GpsPointEntity
import com.tuapp.tabatatrainer.data.local.SensorReadingEntity
import com.tuapp.tabatatrainer.util.laps.GaitKind.RUN
import com.tuapp.tabatatrainer.util.laps.GaitKind.STOPPED
import com.tuapp.tabatatrainer.util.laps.GaitKind.WALK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/** Spec 010, T-03: series por segundo desde Room ([GaitSeriesBuilder]) y resumen de tramos ([GaitSummary]) */
class GaitSeriesBuilderTest {

    private companion object {
        /** Hora del primer punto, a mitad de segundo para comprobar el emparejado por `timestamp / 1000` */
        const val BASE = 1_700_000_000_500L
        const val DELTA = 0.05f
        /** Metros por grado de latitud con el radio de la haversine: así un punto a «m» metros está a m / M_PER_DEG */
        val M_PER_DEG = 6_371_000.0 * PI / 180
    }

    /** Punto sobre un meridiano, a [meters] del origen, [ms] después de [BASE] */
    private fun pt(ms: Long, meters: Double, speedMs: Float? = null) = GpsPointEntity(
        sessionId = "s", timestamp = BASE + ms, latitude = meters / M_PER_DEG, longitude = 0.0,
        altitude = null, speed = speedMs, accuracy = 5f, phase = "FREE_RIDE", round = 1
    )

    /** Lectura del segundo [sec] (200 ms después de la muestra, dentro del mismo segundo de reloj) */
    private fun rd(sec: Int, spm: Int?, hr: Int? = null) = SensorReadingEntity(
        sessionId = "s", timestamp = BASE + sec * 1000L + 200, heartRate = hr, heartRate2 = null,
        cadence = null, phase = "FREE_RIDE", round = 1, stepCadence = spm
    )

    /** Un punto por segundo, de [fromSec] a [toSec], a velocidad constante desde [fromM] */
    private fun steady(fromSec: Int, toSec: Int, fromM: Double, speedMs: Float) =
        (fromSec..toSec).map { pt(it * 1000L, fromM + (it - fromSec) * speedMs, speedMs) }

    // ---------------------------------------------------------------- serie

    @Test
    fun fewer_than_two_points_give_no_samples() {
        assertTrue(GaitSeriesBuilder.build(emptyList(), emptyList()).isEmpty())
        assertTrue(GaitSeriesBuilder.build(listOf(pt(0, 0.0, 3f)), emptyList()).isEmpty())
    }

    @Test
    fun haversine_matches_one_degree_of_latitude() {
        assertEquals(111_194.9, GaitSeriesBuilder.haversineM(0.0, 0.0, 1.0, 0.0), 0.1)
    }

    @Test
    fun one_point_per_second_gives_one_sample_per_second() {
        val s = GaitSeriesBuilder.build(steady(0, 10, 0.0, 3f), emptyList())
        assertEquals(11, s.size)
        assertEquals((0..10).toList(), s.map { it.tSec })
        assertEquals(30f, s.last().distanceM, DELTA)
        s.forEach { assertEquals(10.8f, it.speedKmh, DELTA) }
    }

    @Test
    fun points_every_two_seconds_are_interpolated() {
        val points = listOf(pt(0, 0.0, 2f), pt(2_000, 6.0, 4f), pt(4_000, 12.0, 2f))
        val s = GaitSeriesBuilder.build(points, emptyList())
        assertEquals((0..4).toList(), s.map { it.tSec })
        assertEquals(3f, s[1].distanceM, DELTA)
        assertEquals(9f, s[3].distanceM, DELTA)
        assertEquals(3f * 3.6f, s[1].speedKmh, DELTA)   // mitad entre 2 y 4 m/s
    }

    @Test
    fun point_without_speed_uses_the_speed_between_points() {
        val points = listOf(pt(0, 0.0), pt(1_000, 2.5), pt(2_000, 5.0))
        val s = GaitSeriesBuilder.build(points, emptyList())
        s.forEach { assertEquals(9f, it.speedKmh, DELTA) }
    }

    @Test
    fun unsorted_points_are_sorted_by_time() {
        val sorted = steady(0, 5, 0.0, 3f)
        assertEquals(
            GaitSeriesBuilder.build(sorted, emptyList()),
            GaitSeriesBuilder.build(sorted.shuffled(kotlin.random.Random(7)), emptyList())
        )
    }

    @Test
    fun gap_longer_than_ten_seconds_gives_no_samples_and_no_distance() {
        // 0–5 s andando, hueco de 25 s (pausa) en el que se mueve 500 m, 30–35 s otra vez
        val points = steady(0, 5, 0.0, 3f) + steady(30, 35, 515.0, 3f)
        val s = GaitSeriesBuilder.build(points, emptyList())
        assertEquals(12, s.size)
        assertEquals((0..11).toList(), s.map { it.tSec })   // el cronómetro no avanza en el hueco
        assertEquals(15f, s[5].distanceM, DELTA)
        assertEquals(15f, s[6].distanceM, DELTA)             // los 500 m del hueco no suman
        assertEquals(30f, s.last().distanceM, DELTA)
    }

    @Test
    fun gap_of_exactly_ten_seconds_is_kept_and_interpolated() {
        val s = GaitSeriesBuilder.build(listOf(pt(0, 0.0, 3f), pt(10_000, 30.0, 3f)), emptyList())
        assertEquals(11, s.size)
        assertEquals(15f, s[5].distanceM, DELTA)
        assertEquals(30f, s.last().distanceM, DELTA)
    }

    @Test
    fun gps_jump_does_not_add_distance() {
        // El punto del segundo 2 salta 1 km: ni la ida ni la vuelta del salto suman
        val points = listOf(pt(0, 0.0, 3f), pt(1_000, 3.0, 3f), pt(2_000, 1006.0, 3f), pt(3_000, 9.0, 3f), pt(4_000, 12.0, 3f))
        val s = GaitSeriesBuilder.build(points, emptyList())
        assertEquals(5, s.size)
        assertEquals(6f, s.last().distanceM, DELTA)
        assertTrue(s.all { it.distanceM < 10f })
    }

    @Test
    fun points_with_the_same_time_do_not_add_distance() {
        val points = listOf(pt(0, 0.0, 3f), pt(1_000, 3.0, 3f), pt(1_000, 40.0, 3f), pt(2_000, 43.0, 3f))
        val s = GaitSeriesBuilder.build(points, emptyList())
        assertEquals(3, s.size)
        assertEquals(6f, s.last().distanceM, DELTA)
    }

    @Test
    fun steps_and_heart_rate_come_from_the_reading_of_the_same_second() {
        val readings = listOf(rd(0, 150, 140), rd(1, 152, 141), rd(3, 0, 0), rd(4, null, 145))
        val s = GaitSeriesBuilder.build(steady(0, 4, 0.0, 3f), readings)
        assertEquals(listOf(150, 152, null, null, null), s.map { it.spm })  // 2 sin lectura, 3 con 0, 4 sin pasos
        assertEquals(listOf(140, 141, null, null, 145), s.map { it.hr })
    }

    @Test
    fun reading_of_another_second_is_not_used() {
        // 600 ms después de la muestra (que cae a mitad de segundo) ya es el segundo de reloj siguiente
        val late = rd(0, 150).copy(timestamp = BASE + 600)
        val s = GaitSeriesBuilder.build(steady(0, 1, 0.0, 3f), listOf(late))
        assertNull(s[0].spm)
        assertEquals(150, s[1].spm)
    }

    // ---------------------------------------------------------------- resumen

    @Test
    fun walk_then_run_from_room_gives_two_segments_with_their_averages() {
        val points = steady(0, 60, 0.0, 1.4f) + steady(61, 120, 87.0, 3f)
        val readings = (0..120).map { if (it < 60) rd(it, 110, 100) else rd(it, 160, 150) }
        val summary = GaitSummary.build(GaitSeriesBuilder.build(points, readings), GaitSensitivity.NORMAL)!!

        assertTrue(summary.hasSteps)
        val (walk, run) = summary.segments
        assertEquals(WALK, walk.segment.kind)
        assertEquals(0, walk.segment.startSec)
        assertEquals(60, walk.segment.endSec)                 // corte retroactivo en el primer segundo de correr
        assertEquals(84f, walk.segment.endM, DELTA)
        assertEquals(110, walk.avgSpm)
        assertEquals(100, walk.avgHr)

        assertEquals(RUN, run.segment.kind)
        assertEquals(120, run.segment.endSec)
        assertEquals(264f, run.segment.endM, DELTA)
        assertEquals(160, run.avgSpm)
        assertEquals(150, run.avgHr)
        assertEquals(2, summary.segments.size)
    }

    @Test
    fun session_without_steps_is_segmented_by_speed_only() {
        // Sesión antigua: lecturas con pulso pero sin pasos/min
        val points = steady(0, 60, 0.0, 1.4f) + steady(61, 120, 87.0, 3f)
        val readings = (0..120).map { rd(it, null, 120) }
        val samples = GaitSeriesBuilder.build(points, readings)
        assertTrue(samples.all { it.spm == null })

        val summary = GaitSummary.build(samples, GaitSensitivity.NORMAL)!!
        assertFalse(summary.hasSteps)                         // aviso RF-4.5
        assertEquals(listOf(WALK, RUN), summary.segments.map { it.segment.kind })
        summary.segments.forEach { assertNull(it.avgSpm) }
        summary.segments.forEach { assertEquals(120, it.avgHr) }
    }

    @Test
    fun totals_follow_run_walk_stop_order_and_skip_missing_kinds() {
        val samples = mutableListOf<GaitSample>()
        var d = 0f
        fun add(seconds: Int, speedKmh: Float, spm: Int?) = repeat(seconds) {
            samples += GaitSample(samples.size, d, speedKmh, spm)
            d += speedKmh / 3.6f
        }
        add(60, 5f, 110)
        add(30, 0f, null)
        add(60, 5f, 110)

        val summary = GaitSummary.build(samples, GaitSensitivity.NORMAL)!!
        assertEquals(listOf(WALK, STOPPED, WALK), summary.segments.map { it.segment.kind })
        assertNull(summary.segments[1].avgSpm)
        assertNull(summary.segments[1].avgHr)

        val totals = summary.totals
        assertEquals(listOf(WALK, STOPPED), totals.map { it.kind })
        assertEquals(2, totals[0].count)
        assertEquals(119, totals[0].durationSec)              // 60 + 59 (el último acaba en el segundo 149)
        assertEquals(1, totals[1].count)
        assertEquals(30, totals[1].durationSec)
        assertEquals(0f, totals[1].distanceM, DELTA)
    }

    @Test
    fun no_samples_give_no_summary() {
        assertNull(GaitSummary.build(emptyList(), GaitSensitivity.NORMAL))
    }
}
