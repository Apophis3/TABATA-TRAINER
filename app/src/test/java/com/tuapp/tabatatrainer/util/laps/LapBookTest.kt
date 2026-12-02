package com.tuapp.tabatatrainer.util.laps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LapBookTest {

    private val t0 = 1_000_000L

    private fun book() = LapBook().also { it.reset(t0) }

    /** Corre 10 km a 5:30/km con muestras cada 1 s; en [manualAtSeconds] se pulsa una vuelta manual */
    private fun tenKmWithManuals(manualAtSeconds: List<Int>): LapBook {
        val book = book()
        val tracker = AutoLapTracker()
        val secPerKm = 330
        for (t in 1..(10 * secPerKm)) {
            val meters = t * 1000f / secPerKm
            tracker.onSample(t.toDouble(), meters).forEach { book.addAuto(it, t0 + t * 1000L) }
            if (t in manualAtSeconds) book.addManual(t, meters, t0 + t * 1000L)
        }
        return book
    }

    @Test
    fun ten_km_with_a_manual_at_3_5_km_gives_ten_untouched_autos_plus_the_manual() {
        val manualAt = (3.5f * 330).toInt()   // 1155 s ≈ 3,5 km
        val book = tenKmWithManuals(listOf(manualAt))

        val autos = book.laps.filter { it.type == LapType.AUTO }
        assertEquals(10, autos.size)
        assertEquals((1..10).toList(), autos.map { it.typeNumber })
        autos.forEach {
            assertEquals(1000f, it.distanceMeters, 0.01f)
            assertEquals(330, it.durationSeconds)
        }
        assertEquals(1, book.manualCount)
        assertEquals(1, book.laps.count { it.type == LapType.MANUAL })
    }

    @Test
    fun autos_are_identical_with_or_without_manuals() {
        val without = tenKmWithManuals(emptyList()).laps.filter { it.type == LapType.AUTO }
        val with = tenKmWithManuals(listOf(200, 500, 1155)).laps.filter { it.type == LapType.AUTO }
        assertEquals(without.map { it.startSeconds to it.endSeconds }, with.map { it.startSeconds to it.endSeconds })
        assertEquals(without.map { it.distanceMeters }, with.map { it.distanceMeters })
    }

    @Test
    fun chained_manuals_cover_contiguous_intervals() {
        val book = book()
        val a = book.addManual(20, 60f, t0 + 20_000)!!
        val b = book.addManual(45, 140f, t0 + 45_000)!!
        val c = book.addManual(70, 230f, t0 + 70_000)!!

        assertEquals(0 to 20, a.startSeconds to a.endSeconds)
        assertEquals(a.endSeconds to b.endSeconds, b.startSeconds to b.endSeconds)
        assertEquals(b.endSeconds to c.endSeconds, c.startSeconds to c.endSeconds)
        assertEquals(a.endMeters, b.startMeters, 0f)
        assertEquals(b.endMeters, c.startMeters, 0f)
        assertEquals(t0, a.startWallMs)
        assertEquals(a.endWallMs, b.startWallMs)
        // La suma de las manuales cubre todo el recorrido hasta la última pulsación
        assertEquals(230f, listOf(a, b, c).sumOf { it.distanceMeters.toDouble() }.toFloat(), 0.01f)
    }

    @Test
    fun series_have_independent_numbering_and_global_order() {
        val book = book()
        book.addAuto(AutoLapCrossing(1, 300.0), t0 + 300_000)
        book.addManual(100, 330f, t0 + 100_000)
        book.addAuto(AutoLapCrossing(2, 600.0), t0 + 600_000)
        book.addManual(700, 2100f, t0 + 700_000)

        assertEquals(listOf(1, 2, 3, 4), book.laps.map { it.order })
        assertEquals(listOf(LapType.AUTO, LapType.MANUAL, LapType.AUTO, LapType.MANUAL), book.laps.map { it.type })
        assertEquals(listOf(1, 1, 2, 2), book.laps.map { it.typeNumber })
        assertEquals(2, book.autoCount)
        assertEquals(2, book.manualCount)
    }

    @Test
    fun last_manual_keeps_real_distance_and_time() {
        val book = book()
        assertNull(book.lastManual)
        book.addManual(30, 100f, t0 + 30_000)
        book.addAuto(AutoLapCrossing(1, 240.0), t0 + 240_000)   // una AUTO en medio no cambia "última manual"
        book.addManual(90, 321f, t0 + 90_000)

        val last = book.lastManual!!
        assertEquals(2, last.typeNumber)
        assertEquals(60, last.durationSeconds)
        assertEquals(221f, last.distanceMeters, 0.001f)
    }

    @Test
    fun too_short_manual_is_rejected_and_does_not_move_the_window() {
        val book = book()
        book.addManual(30, 100f, t0 + 30_000)
        assertNull(book.addManual(34, 120f, t0 + 34_000))        // 4 s < 5 s
        assertEquals(1, book.manualCount)
        assertEquals(30, book.currentManualStartSeconds)          // la ventana no se movió
        val ok = book.addManual(35, 125f, t0 + 35_000)!!          // 5 s: ahora sí
        assertEquals(5, ok.durationSeconds)
        assertEquals(2, ok.typeNumber)
    }

    @Test
    fun explosive_series_with_zero_distance_are_accepted() {
        val book = book()
        assertTrue(book.addManual(10, 0f, t0 + 10_000) != null)
        assertTrue(book.addManual(25, 0f, t0 + 25_000) != null)
        assertEquals(2, book.manualCount)
    }

    @Test
    fun start_stop_pause_without_pressing_lap_produces_no_laps() {
        val book = book()
        // Sin pulsaciones ni km completos no hay vueltas (ni fantasma ni parcial)
        assertTrue(book.laps.isEmpty())
        assertEquals(0, book.manualCount)
        assertEquals(0, book.autoCount)
    }

    @Test
    fun reset_clears_everything() {
        val book = book()
        book.addManual(30, 100f, t0 + 30_000)
        book.addAuto(AutoLapCrossing(1, 240.0), t0 + 240_000)
        book.reset(t0 + 5_000_000)
        assertTrue(book.laps.isEmpty())
        assertEquals(0, book.currentManualStartSeconds)
        assertEquals(0f, book.currentAutoStartMeters, 0f)
        val first = book.addManual(10, 30f, t0 + 5_010_000)!!
        assertEquals(1, first.typeNumber)
        assertEquals(t0 + 5_000_000, first.startWallMs)
    }

    // --- Spec 009, R6: tramos a medias al parar ---

    @Test
    fun auto_partial_goes_from_last_km_to_the_stop() {
        val book = book()
        book.addAuto(AutoLapCrossing(1, 300.0), t0 + 300_000)
        val partial = book.addAutoPartial(420, 1400f, t0 + 420_000)!!

        assertEquals(LapType.AUTO, partial.type)
        assertEquals(2, partial.typeNumber)
        assertEquals(300 to 420, partial.startSeconds to partial.endSeconds)
        assertEquals(400f, partial.distanceMeters, 0.01f)
        assertEquals(t0 + 300_000, partial.startWallMs)
        assertEquals(t0 + 420_000, partial.endWallMs)
    }

    @Test
    fun auto_partial_without_any_full_km_covers_the_whole_ride() {
        val partial = book().addAutoPartial(200, 600f, t0 + 200_000)!!
        assertEquals(1, partial.typeNumber)
        assertEquals(0, partial.startSeconds)
        assertEquals(600f, partial.distanceMeters, 0.01f)
    }

    @Test
    fun auto_partial_too_short_is_not_saved() {
        val book = book()
        book.addAuto(AutoLapCrossing(1, 300.0), t0 + 300_000)
        assertNull(book.addAutoPartial(304, 1050f, t0 + 304_000))   // menos de 5 s
        assertNull(book.addAutoPartial(360, 1009f, t0 + 360_000))   // menos de 10 m
        assertEquals(1, book.laps.size)
    }

    @Test
    fun auto_partial_twice_does_not_duplicate() {
        val book = book()
        book.addAutoPartial(200, 600f, t0 + 200_000)
        assertNull(book.addAutoPartial(200, 600f, t0 + 200_000))
        assertEquals(1, book.laps.size)
    }

    @Test
    fun final_manual_only_exists_if_a_manual_was_marked() {
        val book = book()
        assertNull(book.addFinalManual(200, 600f, t0 + 200_000))
        assertTrue(book.laps.isEmpty())

        book.addManual(200, 600f, t0 + 200_000)
        val last = book.addFinalManual(260, 780f, t0 + 260_000)!!
        assertEquals(LapType.MANUAL, last.type)
        assertEquals(2, last.typeNumber)
        assertEquals(200 to 260, last.startSeconds to last.endSeconds)
        assertEquals(180f, last.distanceMeters, 0.01f)
    }

    @Test
    fun final_manual_too_short_or_repeated_is_not_saved() {
        val book = book()
        book.addManual(200, 600f, t0 + 200_000)
        assertNull(book.addFinalManual(204, 610f, t0 + 204_000))
        book.addFinalManual(260, 780f, t0 + 260_000)
        assertNull(book.addFinalManual(260, 780f, t0 + 260_000))
        assertEquals(2, book.manualCount)
    }

    @Test
    fun closing_both_series_keeps_them_independent() {
        val book = book()
        book.addAuto(AutoLapCrossing(1, 300.0), t0 + 300_000)
        book.addManual(350, 1150f, t0 + 350_000)
        val auto = book.addAutoPartial(420, 1400f, t0 + 420_000)!!
        val manual = book.addFinalManual(420, 1400f, t0 + 420_000)!!

        assertEquals(400f, auto.distanceMeters, 0.01f)
        assertEquals(250f, manual.distanceMeters, 0.01f)
        assertEquals(listOf(1, 2, 3, 4), book.laps.map { it.order })
    }

    // --- Spec 010, RF-6.2: serie ACTIVITY ---

    private fun activity(kind: GaitKind, startSec: Int, endSec: Int, startM: Float, endM: Float) = ActivityLap(
        kind = kind, startSec = startSec, endSec = endSec, startM = startM, endM = endM,
        startWallMs = t0 + startSec * 1000L, endWallMs = t0 + endSec * 1000L,
        avgHr = null, maxHr = null, avgBikeCadence = null, maxSpeedKmh = 0f,
        steps = null, elevationGainM = null, cadenceSource = CadenceSource.NONE
    )

    @Test
    fun activity_series_has_own_numbering_and_keeps_the_lap_times() {
        val book = book()
        book.addAuto(AutoLapCrossing(1, 300.0), t0 + 300_000)
        val walk = book.addActivity(activity(GaitKind.WALK, 0, 122, 0f, 170f))
        book.addManual(200, 600f, t0 + 200_000)
        val run = book.addActivity(activity(GaitKind.RUN, 122, 400, 170f, 1300f))

        assertEquals(listOf(1, 2, 3, 4), book.laps.map { it.order })
        assertEquals(
            listOf(LapType.AUTO, LapType.ACTIVITY, LapType.MANUAL, LapType.ACTIVITY),
            book.laps.map { it.type }
        )
        assertEquals(listOf(1, 1, 1, 2), book.laps.map { it.typeNumber })
        assertEquals(2, book.activityCount)
        assertEquals(1, book.autoCount)
        assertEquals(1, book.manualCount)

        assertEquals(0 to 122, walk.startSeconds to walk.endSeconds)
        assertEquals(170f, walk.distanceMeters, 0f)
        assertEquals(t0 + 122_000L, walk.endWallMs)
        assertEquals(walk.endSeconds, run.startSeconds)
        assertEquals(1130f, run.distanceMeters, 0.01f)
    }

    @Test
    fun activity_laps_do_not_move_auto_or_manual_windows() {
        fun ride(withActivity: Boolean): LapBook {
            val book = book()
            val tracker = AutoLapTracker()
            for (t in 1..1200) {
                val meters = t * 1000f / 330
                tracker.onSample(t.toDouble(), meters).forEach { book.addAuto(it, t0 + t * 1000L) }
                if (t == 500) book.addManual(t, meters, t0 + t * 1000L)
                if (withActivity && t % 150 == 0) book.addActivity(activity(GaitKind.RUN, t - 150, t, 0f, meters))
            }
            return book
        }
        val without = ride(false)
        val with = ride(true)

        fun LapBook.series(type: LapType) = laps.filter { it.type == type }
            .map { listOf(it.typeNumber, it.startSeconds, it.endSeconds, it.startMeters, it.endMeters, it.endWallMs) }
        assertEquals(without.series(LapType.AUTO), with.series(LapType.AUTO))
        assertEquals(without.series(LapType.MANUAL), with.series(LapType.MANUAL))
        assertEquals(without.currentAutoStartSeconds, with.currentAutoStartSeconds)
        assertEquals(without.currentManualStartSeconds, with.currentManualStartSeconds)
        assertEquals(8, with.activityCount)
        assertEquals(0, without.activityCount)
    }

    @Test
    fun reset_clears_the_activity_series_too() {
        val book = book()
        book.addActivity(activity(GaitKind.WALK, 0, 60, 0f, 80f))
        book.reset(t0)
        assertEquals(0, book.activityCount)
        assertEquals(1, book.addActivity(activity(GaitKind.STOPPED, 0, 15, 0f, 0f)).typeNumber)
    }
}
