package com.tuapp.tabatatrainer.util.laps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLapTrackerTest {

    /** Corre [km] kilómetros a [secPerKm] con muestras GPS cada [sampleSeconds] s y recoge los cruces */
    private fun run(tracker: AutoLapTracker, km: Int, secPerKm: Int, sampleSeconds: Int): List<AutoLapCrossing> {
        val out = mutableListOf<AutoLapCrossing>()
        val total = km * secPerKm
        var t = sampleSeconds
        while (t <= total) {
            out += tracker.onSample(t.toDouble(), t * 1000f / secPerKm)
            t += sampleSeconds
        }
        return out
    }

    @Test
    fun five_km_gives_five_exact_autolaps() {
        val crossings = run(AutoLapTracker(), km = 5, secPerKm = 330, sampleSeconds = 1)
        assertEquals(listOf(1, 2, 3, 4, 5), crossings.map { it.km })
        crossings.forEach { assertEquals(it.km * 1000f, it.distanceMeters, 0f) }
        // cada km tarda exactamente 330 s aunque las muestras no caigan justo en el cruce
        crossings.forEachIndexed { i, c -> assertEquals(330.0 * (i + 1), c.timeSeconds, 0.01) }
    }

    @Test
    fun crossing_time_is_interpolated_between_samples() {
        val tracker = AutoLapTracker()
        tracker.onSample(0.0, 0f)
        tracker.onSample(300.0, 900f)
        // 900 m a t=300 y 1100 m a t=310: el cruce de 1000 m cae a mitad = 305 s
        val crossings = tracker.onSample(310.0, 1100f)
        assertEquals(1, crossings.size)
        assertEquals(305.0, crossings[0].timeSeconds, 0.001)
    }

    @Test
    fun gps_gap_that_jumps_2_4_km_creates_two_autolaps() {
        val tracker = AutoLapTracker()
        tracker.onSample(0.0, 0f)
        val crossings = tracker.onSample(720.0, 2400f)
        assertEquals(listOf(1, 2), crossings.map { it.km })
        assertEquals(300.0, crossings[0].timeSeconds, 0.001)
        assertEquals(600.0, crossings[1].timeSeconds, 0.001)
    }

    @Test
    fun no_partial_lap_when_stopping_before_the_next_km() {
        val tracker = AutoLapTracker()
        // 4,6 km a 5:30/km: solo existen los autolaps 1..4, nunca un "km 5" parcial
        val crossings = mutableListOf<AutoLapCrossing>()
        var t = 1
        while (t * 1000f / 330f <= 4600f) {
            crossings += tracker.onSample(t.toDouble(), t * 1000f / 330f)
            t++
        }
        assertEquals(listOf(1, 2, 3, 4), crossings.map { it.km })
        assertTrue(tracker.onSample(t.toDouble(), 4999f).isEmpty())
    }

    @Test
    fun each_km_is_crossed_only_once() {
        val tracker = AutoLapTracker()
        tracker.onSample(0.0, 0f)
        assertEquals(1, tracker.onSample(330.0, 1000f).size)
        assertTrue(tracker.onSample(331.0, 1003f).isEmpty())
        assertTrue(tracker.onSample(332.0, 1001f).isEmpty())   // retroceso por ruido
        assertTrue(tracker.onSample(333.0, 1004f).isEmpty())   // no vuelve a cruzar el mismo km
    }

    @Test
    fun exact_1000_counts_as_crossing() {
        val tracker = AutoLapTracker()
        val crossings = tracker.onSample(300.0, 1000f)
        assertEquals(1, crossings.size)
        assertEquals(300.0, crossings[0].timeSeconds, 0.001)
    }

    @Test
    fun standing_still_does_not_cross_and_keeps_interpolation_correct() {
        val tracker = AutoLapTracker()
        tracker.onSample(0.0, 0f)
        tracker.onSample(300.0, 900f)
        assertTrue(tracker.onSample(400.0, 900f).isEmpty())    // 100 s parado
        // 900 m a t=400, 1100 m a t=410 → cruce a 405 s
        assertEquals(405.0, tracker.onSample(410.0, 1100f)[0].timeSeconds, 0.001)
    }

    @Test
    fun reset_starts_from_zero() {
        val tracker = AutoLapTracker()
        tracker.onSample(300.0, 1500f)
        tracker.reset()
        val crossings = tracker.onSample(330.0, 1000f)
        assertEquals(listOf(1), crossings.map { it.km })
    }

    // --- Spec 012, RF-5.4 (T-04b): vuelta automática de 1, 2 o 5 km, o apagada ---

    @Test
    fun two_km_interval_crosses_at_2_and_4() {
        val crossings = run(AutoLapTracker(2), km = 5, secPerKm = 300, sampleSeconds = 1)
        assertEquals(listOf(2, 4), crossings.map { it.km })
        assertEquals(600.0, crossings[0].timeSeconds, 0.01)
        assertEquals(1200.0, crossings[1].timeSeconds, 0.01)
        assertEquals(4000f, crossings[1].distanceMeters, 0f)
    }

    @Test
    fun five_km_interval_crosses_at_5_and_10() {
        val crossings = run(AutoLapTracker(5), km = 11, secPerKm = 240, sampleSeconds = 3)
        assertEquals(listOf(5, 10), crossings.map { it.km })
    }

    @Test
    fun off_gives_no_crossings() {
        val tracker = AutoLapTracker(null)
        assertTrue(run(tracker, km = 3, secPerKm = 300, sampleSeconds = 1).isEmpty())
        assertEquals(null, tracker.intervalKm)
    }

    @Test
    fun change_midway_counts_from_the_last_lap() {
        val tracker = AutoLapTracker()
        tracker.onSample(0.0, 0f)
        assertEquals(listOf(1), tracker.onSample(300.0, 1000f).map { it.km })
        tracker.onSample(450.0, 1500f)
        tracker.setInterval(2)
        // la siguiente se cuenta desde el km 1 (última vuelta): en el km 3, no en el 2 ni en el 3,5
        assertEquals(3, tracker.nextKm)
        assertTrue(tracker.onSample(600.0, 2000f).isEmpty())
        val crossings = tracker.onSample(900.0, 3000f)
        assertEquals(listOf(3), crossings.map { it.km })
        assertEquals(900.0, crossings[0].timeSeconds, 0.001)
    }

    @Test
    fun mark_already_passed_skips_ahead_without_a_burst_of_laps() {
        val tracker = AutoLapTracker()
        tracker.onSample(0.0, 0f)
        tracker.onSample(900.0, 3000f)           // vueltas 1, 2 y 3
        tracker.setInterval(null)                 // apagada
        assertTrue(tracker.onSample(1950.0, 6500f).isEmpty())
        tracker.setInterval(1)                    // encendida en el km 6,5: el 4, 5 y 6 ya quedaron atrás
        assertEquals(3, tracker.lastLapKm)
        assertEquals(7, tracker.nextKm)
        assertTrue(tracker.onSample(2070.0, 6900f).isEmpty())
        // 6900 m a t=2070 y 7100 m a t=2130: el cruce de 7000 m cae a mitad = 2100 s
        val crossings = tracker.onSample(2130.0, 7100f)
        assertEquals(listOf(7), crossings.map { it.km })
        assertEquals(2100.0, crossings[0].timeSeconds, 0.001)
    }

    @Test
    fun turning_on_after_starting_off_interpolates_with_the_samples_seen_while_off() {
        val tracker = AutoLapTracker(null)
        tracker.onSample(0.0, 0f)
        tracker.onSample(300.0, 900f)
        tracker.setInterval(1)
        assertEquals(1, tracker.nextKm)
        assertEquals(305.0, tracker.onSample(310.0, 1100f).single().timeSeconds, 0.001)
    }

    @Test
    fun reset_takes_the_new_interval() {
        val tracker = AutoLapTracker(2)
        tracker.onSample(600.0, 2100f)
        tracker.reset(5)
        assertEquals(5, tracker.intervalKm)
        assertEquals(0, tracker.lastLapKm)
        assertTrue(tracker.onSample(900.0, 4900f).isEmpty())
        assertEquals(listOf(5), tracker.onSample(930.0, 5000f).map { it.km })
    }

    @Test(expected = IllegalArgumentException::class)
    fun zero_interval_is_rejected() {
        AutoLapTracker().setInterval(0)
    }
}
