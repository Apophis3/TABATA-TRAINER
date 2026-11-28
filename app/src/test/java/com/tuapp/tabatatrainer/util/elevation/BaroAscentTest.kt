package com.tuapp.tabatatrainer.util.elevation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class BaroAscentTest {

    private var t = 0L

    private fun pressureAt(altitudeM: Double) = 1013.25 * (1.0 - altitudeM / 44330.0).pow(5.255)

    /** Una lectura por segundo, de [from] a [to] metros en [seconds] segundos. */
    private fun BaroAscent.go(from: Double, to: Double, seconds: Int) {
        for (i in 1..seconds) {
            onPressure(t * 1000, pressureAt(from + (to - from) * i / seconds))
            t++
        }
    }

    private fun BaroAscent.flat(altitudeM: Double, seconds: Int = 15) = go(altitudeM, altitudeM, seconds)

    @Test
    fun altitude_formula_round_trips() {
        assertEquals(0.0, BaroAscent.altitudeOf(1013.25), 1e-6)
        assertEquals(250.0, BaroAscent.altitudeOf(pressureAt(250.0)), 1e-6)
    }

    @Test
    fun no_data_until_first_second_is_complete() {
        val a = BaroAscent()
        a.onPressure(0, 1000.0)
        a.onPressure(900, 1000.0)
        assertFalse(a.hasData)
        a.onPressure(1000, 1000.0)
        assertTrue(a.hasData)
        assertEquals(0.0, a.gainM, 0.0)
    }

    @Test
    fun flat_with_noise_adds_nothing() {
        val a = BaroAscent()
        for (i in 0 until 600) a.onPressure(i * 1000L, pressureAt(100.0 + if (i % 2 == 0) 1.0 else -1.0))
        assertEquals(0.0, a.gainM, 0.0)
    }

    @Test
    fun samples_of_the_same_second_are_averaged() {
        val a = BaroAscent()
        val offsets = listOf(4.0, -4.0, 0.0, 4.0, -4.0)
        for (s in 0 until 60) offsets.forEachIndexed { i, o -> a.onPressure(s * 1000L + i * 200, pressureAt(100.0 + o)) }
        assertEquals(0.0, a.gainM, 0.0)
    }

    @Test
    fun one_climb_counts_whole() {
        val a = BaroAscent()
        a.flat(100.0)
        a.go(100.0, 120.0, 100)
        a.flat(120.0)
        assertEquals(20.0, a.gainM, 0.01)
    }

    @Test
    fun climbs_under_three_meters_do_not_count() {
        val a = BaroAscent()
        a.flat(100.0)
        repeat(10) {
            a.go(100.0, 102.5, 20)
            a.flat(102.5)
            a.go(102.5, 100.0, 20)
            a.flat(100.0)
        }
        assertEquals(0.0, a.gainM, 0.0)
    }

    @Test
    fun small_dip_does_not_split_a_climb() {
        val a = BaroAscent()
        a.flat(100.0)
        a.go(100.0, 110.0, 50)
        a.flat(110.0)
        a.go(110.0, 108.0, 10)
        a.flat(108.0)
        a.go(108.0, 115.0, 35)
        a.flat(115.0)
        assertEquals(15.0, a.gainM, 0.01)
    }

    @Test
    fun two_climbs_with_a_descent_add_up() {
        val a = BaroAscent()
        a.flat(100.0)
        a.go(100.0, 110.0, 50)
        a.flat(110.0)
        a.go(110.0, 100.0, 50)
        a.flat(100.0)
        a.go(100.0, 110.0, 50)
        a.flat(110.0)
        assertEquals(20.0, a.gainM, 0.01)
    }

    @Test
    fun descent_only_adds_nothing() {
        val a = BaroAscent()
        a.flat(200.0)
        a.go(200.0, 50.0, 600)
        a.flat(50.0)
        assertEquals(0.0, a.gainM, 0.0)
    }

    @Test
    fun gain_never_goes_down() {
        val a = BaroAscent()
        var last = 0.0
        val steps = listOf(100.0 to 112.0, 112.0 to 104.0, 104.0 to 109.0, 109.0 to 90.0, 90.0 to 130.0)
        steps.forEach { (from, to) ->
            for (i in 1..40) {
                a.onPressure(t++ * 1000, pressureAt(from + (to - from) * i / 40))
                assertTrue(a.gainM >= last)
                last = a.gainM
            }
        }
        assertTrue(last > 40.0)
    }

    @Test
    fun pause_keeps_the_climb_and_ignores_what_changes_meanwhile() {
        val a = BaroAscent()
        a.flat(100.0)
        a.go(100.0, 110.0, 50)
        a.flat(110.0)
        a.interrupt()
        t += 300
        a.flat(160.0)      // 50 m más arriba al reanudar: no cuenta
        assertEquals(10.0, a.gainM, 0.01)
        a.go(160.0, 165.0, 25)
        a.flat(165.0)
        assertEquals(15.0, a.gainM, 0.01)
    }

    @Test
    fun long_gap_without_readings_does_not_mix_old_values() {
        val a = BaroAscent()
        a.flat(100.0)
        t += 60
        a.flat(110.0, 3)   // el tercer valor aún no ha cerrado su segundo
        assertEquals(10.0, a.gainM, 0.01)
    }

    @Test
    fun broken_or_late_readings_are_ignored() {
        val a = BaroAscent()
        a.flat(100.0)
        a.onPressure(t * 1000, Double.NaN)
        a.onPressure(t * 1000, 0.0)
        a.onPressure(t * 1000, 2000.0)
        a.onPressure(0, pressureAt(500.0))
        a.flat(100.0)
        assertEquals(0.0, a.gainM, 0.0)
    }

    @Test
    fun reset_starts_from_zero() {
        val a = BaroAscent()
        a.flat(100.0)
        a.go(100.0, 120.0, 100)
        a.flat(120.0)
        a.reset()
        assertEquals(0.0, a.gainM, 0.0)
        assertFalse(a.hasData)
    }
}
