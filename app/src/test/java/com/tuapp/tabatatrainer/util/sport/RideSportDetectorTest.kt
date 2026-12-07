package com.tuapp.tabatatrainer.util.sport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 011, R1 y RF-2.2: deporte de la ruta (`plan.md` §1) */
class RideSportDetectorTest {

    /** Pasa una serie de segundos (null = sin dato) y devuelve el deporte tras cada uno */
    private fun RideSportDetector.feed(vararg rpm: Float?): List<RideSport> = rpm.map { onSecond(it) }

    private fun nulls(n: Int): Array<Float?> = arrayOfNulls(n)

    // --- Auto ---

    @Test
    fun auto_starts_on_foot() {
        val d = RideSportDetector(RideSportMode.AUTO)
        assertEquals(RideSport.FOOT, d.sport)
        assertFalse(d.switchedThisSecond)
        d.feed(*nulls(30))
        assertEquals(RideSport.FOOT, d.sport)
    }

    @Test
    fun auto_three_seconds_with_cadence_in_ten_switches_to_bike() {
        val d = RideSportDetector(RideSportMode.AUTO)
        val out = d.feed(60f, null, null, 0f, 55f, null, null, null, null, 70f)
        assertEquals(List(9) { RideSport.FOOT } + RideSport.BIKE, out)
        assertTrue(d.switchedThisSecond)
    }

    @Test
    fun auto_three_consecutive_seconds_switch_on_the_third() {
        val d = RideSportDetector(RideSportMode.AUTO)
        assertEquals(listOf(RideSport.FOOT, RideSport.FOOT, RideSport.BIKE), d.feed(80f, 82f, 85f))
    }

    @Test
    fun auto_two_seconds_in_ten_do_not_switch() {
        val d = RideSportDetector(RideSportMode.AUTO)
        d.feed(60f, null, null, null, null, null, null, null, null, 70f)
        assertEquals(RideSport.FOOT, d.sport)
        assertFalse(d.switchedThisSecond)
    }

    @Test
    fun auto_a_single_reading_does_not_switch() {
        val d = RideSportDetector(RideSportMode.AUTO)
        d.feed(90f, *nulls(20))
        assertEquals(RideSport.FOOT, d.sport)
    }

    @Test
    fun auto_three_readings_spread_over_more_than_ten_seconds_do_not_switch() {
        // Segundos 0, 5 y 10: la ventana de los últimos 10 s (1–10) solo tiene dos
        val d = RideSportDetector(RideSportMode.AUTO)
        d.feed(60f, null, null, null, null, 60f, null, null, null, null, 60f)
        assertEquals(RideSport.FOOT, d.sport)
        // El siguiente dato (segundo 11) sí junta tres en la ventana 2–11
        assertEquals(RideSport.BIKE, d.onSecond(60f))
    }

    @Test
    fun auto_zero_and_missing_cadence_do_not_count() {
        val d = RideSportDetector(RideSportMode.AUTO)
        d.feed(0f, null, 0f, null, 0f, 0f, null, 0f, 0f, 0f, 0f, 0f)
        assertEquals(RideSport.FOOT, d.sport)
    }

    @Test
    fun auto_stays_on_bike_until_the_end_even_without_pedalling() {
        val d = RideSportDetector(RideSportMode.AUTO)
        d.feed(70f, 70f, 70f)
        assertEquals(RideSport.BIKE, d.sport)
        val after = d.feed(0f, *nulls(600))
        assertTrue(after.all { it == RideSport.BIKE })
        assertEquals(RideSport.BIKE, d.sport)
    }

    @Test
    fun switched_flag_is_true_only_on_the_second_of_the_switch() {
        val d = RideSportDetector(RideSportMode.AUTO)
        val flags = listOf(70f, 70f, 70f, 70f, null, 70f).map { d.onSecond(it); d.switchedThisSecond }
        assertEquals(listOf(false, false, true, false, false, false), flags)
    }

    // --- Forzados ---

    @Test
    fun forced_foot_never_changes_with_cadence() {
        val d = RideSportDetector(RideSportMode.FOOT)
        assertEquals(RideSport.FOOT, d.sport)
        val out = d.feed(*Array<Float?>(30) { 85f })
        assertTrue(out.all { it == RideSport.FOOT })
        assertFalse(d.switchedThisSecond)
    }

    @Test
    fun forced_bike_is_bike_from_the_start_and_never_changes() {
        val d = RideSportDetector(RideSportMode.BIKE)
        assertEquals(RideSport.BIKE, d.sport)
        val out = d.feed(*nulls(10), 85f, 85f, 85f, *nulls(10))
        assertTrue(out.all { it == RideSport.BIKE })
        assertFalse(d.switchedThisSecond)
    }

    // --- Ajuste ---

    @Test
    fun mode_default_is_auto_and_tapping_cycles_auto_foot_bike() {
        assertEquals(RideSportMode.AUTO, RideSportMode.DEFAULT)
        val seen = generateSequence(RideSportMode.AUTO) { it.next() }.take(4).toList()
        assertEquals(listOf(RideSportMode.AUTO, RideSportMode.FOOT, RideSportMode.BIKE, RideSportMode.AUTO), seen)
        assertEquals(listOf("Auto", "A pie", "Bici"), RideSportMode.values().map { it.label })
        assertEquals(listOf("A pie", "Bici"), RideSport.values().map { it.label })
    }

    @Test
    fun steps_are_shown_on_foot_and_hidden_on_bike() {
        // Spec 011, RF-3.4 / RF-6.1
        assertTrue(RideSport.FOOT.showsSteps)
        assertFalse(RideSport.BIKE.showsSteps)
    }

    @Test
    fun mode_saved_value_missing_or_unknown_is_auto() {
        assertEquals(RideSportMode.AUTO, RideSportMode.fromName(null))
        assertEquals(RideSportMode.AUTO, RideSportMode.fromName("RARO"))
        assertEquals(RideSportMode.BIKE, RideSportMode.fromName("BIKE"))
    }

    // --- Sesiones guardadas (RF-2.2, D9) ---

    @Test
    fun saved_sport_wins_over_cadence() {
        assertEquals(RideSport.BIKE, RideSport.ofLegacy("FREE_RIDE", "BIKE", null))
        assertEquals(RideSport.BIKE, RideSport.ofLegacy("FREE_RIDE", "BIKE", 0f))
        assertEquals(RideSport.FOOT, RideSport.ofLegacy("FREE_RIDE", "FOOT", 75f))
    }

    @Test
    fun old_free_ride_with_bike_cadence_is_bike() {
        assertEquals(RideSport.BIKE, RideSport.ofLegacy("FREE_RIDE", null, 62.5f))
    }

    @Test
    fun old_free_ride_without_bike_cadence_is_foot() {
        assertEquals(RideSport.FOOT, RideSport.ofLegacy("FREE_RIDE", null, null))
        assertEquals(RideSport.FOOT, RideSport.ofLegacy("FREE_RIDE", null, 0f))
    }

    @Test
    fun unknown_saved_sport_falls_back_to_the_old_rule() {
        assertEquals(RideSport.BIKE, RideSport.ofLegacy("FREE_RIDE", "RARO", 40f))
        assertEquals(RideSport.FOOT, RideSport.ofLegacy("FREE_RIDE", "RARO", null))
    }

    @Test
    fun tabata_sessions_have_no_sport() {
        assertNull(RideSport.ofLegacy("TABATA", null, 80f))
        assertNull(RideSport.ofLegacy("TABATA", null, null))
        assertNull(RideSport.ofLegacy("TABATA", "BIKE", 80f))
    }

    // --- Spec 012, RF-6.3: cambio del ajuste con la ruta en marcha (T-04) ---

    @Test
    fun set_mode_forced_changes_the_sport_now_and_stays_fixed() {
        val d = RideSportDetector(RideSportMode.AUTO)
        assertTrue(d.setMode(RideSportMode.BIKE))
        assertEquals(RideSport.BIKE, d.sport)
        assertEquals(RideSportMode.BIKE, d.mode)
        assertFalse(d.switchedThisSecond)   // no es el paso automático de Auto

        assertTrue(d.setMode(RideSportMode.FOOT))
        d.feed(70f, 70f, 70f, 70f, 70f)     // forzado: la cadencia no lo cambia
        assertEquals(RideSport.FOOT, d.sport)
        assertFalse(d.setMode(RideSportMode.FOOT))   // mismo deporte: no cambia
    }

    @Test
    fun set_mode_auto_keeps_the_sport_and_detects_again_from_zero() {
        // Bici forzada → Auto: sigue en Bici (volver a A pie: T-05, abajo)
        val bike = RideSportDetector(RideSportMode.BIKE)
        assertFalse(bike.setMode(RideSportMode.AUTO))
        assertEquals(RideSport.BIKE, bike.sport)

        // A pie en Auto con 2 s de cadencia: A pie forzado y vuelta a Auto empieza la ventana de cero
        val foot = RideSportDetector(RideSportMode.AUTO)
        foot.feed(70f, 70f)
        foot.setMode(RideSportMode.FOOT)
        assertFalse(foot.setMode(RideSportMode.AUTO))
        assertEquals(listOf(RideSport.FOOT, RideSport.FOOT, RideSport.BIKE), foot.feed(70f, 70f, 70f))
        assertTrue(foot.switchedThisSecond)
    }

    // --- Spec 012, R7: Auto «abierto», de Bici vuelve a A pie (T-05) ---

    /** [n] segundos iguales: cadencia de bici [rpm] y pasos/min [spm] */
    private fun RideSportDetector.feed(n: Int, rpm: Float?, spm: Int?): List<RideSport> = List(n) { onSecond(rpm, spm) }

    private fun autoOnBike(): RideSportDetector = RideSportDetector(RideSportMode.AUTO).apply {
        feed(70f, 70f, 70f)
        assertEquals(RideSport.BIKE, sport)
    }

    @Test
    fun auto_goes_back_to_foot_after_the_window_without_cadence_and_with_steps() {
        val d = autoOnBike()
        val w = RideSportDetector.BACK_WINDOW_SEC
        val out = d.feed(w, null, 105)
        assertEquals(List(w - 1) { RideSport.BIKE } + RideSport.FOOT, out)
        assertTrue(d.switchedThisSecond)
        d.onSecond(null, 105)
        assertFalse(d.switchedThisSecond)   // solo el segundo del cambio
        assertEquals(RideSport.FOOT, d.sport)
    }

    @Test
    fun auto_needs_p_seconds_with_steps_inside_the_window() {
        val w = RideSportDetector.BACK_WINDOW_SEC
        val p = RideSportDetector.BACK_MIN_STEP_SEC
        // Ventana llena con P − 1 s de pasos: sigue en Bici; el siguiente segundo con pasos junta P y vuelve
        val d = autoOnBike()
        d.feed(w - p + 1, 0f, 0)
        d.feed(p - 1, null, 100)
        assertEquals(RideSport.BIKE, d.sport)
        assertEquals(RideSport.FOOT, d.onSecond(null, 100))
    }

    @Test
    fun auto_stopped_without_steps_stays_on_bike() {
        // Semáforo: sin pedalear y sin pasos, aunque sea mucho rato (RF-7.2)
        val d = autoOnBike()
        assertTrue(d.feed(600, 0f, 0).all { it == RideSport.BIKE })
        assertTrue(d.feed(600, null, null).all { it == RideSport.BIKE })
    }

    @Test
    fun auto_a_few_loose_steps_do_not_go_back_to_foot() {
        // Un paso suelto da unos 10 s con pasos/min > 0 (media de 10 s); dos seguidos, menos de P
        val d = autoOnBike()
        val out = d.feed(20, 0f, 0) + d.feed(10, null, 6) + d.feed(5, null, 0) + d.feed(9, null, 12) + d.feed(60, null, 0)
        assertTrue(out.all { it == RideSport.BIKE })
    }

    @Test
    fun auto_any_pedal_stroke_in_the_window_keeps_bike() {
        val d = autoOnBike()
        val w = RideSportDetector.BACK_WINDOW_SEC
        d.feed(25, null, 100)
        d.onSecond(40f, 100)   // una pedalada: la ventana vuelve a empezar a contar desde aquí
        assertTrue(d.feed(w - 1, null, 100).all { it == RideSport.BIKE })
        assertEquals(RideSport.FOOT, d.onSecond(null, 100))   // W s sin cadencia tras la pedalada
    }

    @Test
    fun auto_back_on_foot_can_switch_to_bike_again() {
        // RF-7.3: de nuevo a Bici con la regla de siempre (3 s en 10), con la ventana empezada de cero
        val d = autoOnBike()
        d.feed(RideSportDetector.BACK_WINDOW_SEC, null, 100)
        assertEquals(RideSport.FOOT, d.sport)
        assertEquals(listOf(RideSport.FOOT, RideSport.FOOT, RideSport.BIKE), d.feed(70f, 70f, 70f))
        assertTrue(d.switchedThisSecond)
        // Y otra vez a A pie
        assertEquals(RideSport.FOOT, d.feed(RideSportDetector.BACK_WINDOW_SEC, null, 100).last())
    }

    @Test
    fun forced_bike_does_not_go_back_to_foot_with_steps() {
        // RF-7.4; y al pasar a Auto la ventana empieza de cero
        val d = RideSportDetector(RideSportMode.BIKE)
        assertTrue(d.feed(120, null, 110).all { it == RideSport.BIKE })
        assertFalse(d.switchedThisSecond)
        d.setMode(RideSportMode.AUTO)
        val w = RideSportDetector.BACK_WINDOW_SEC
        assertEquals(List(w - 1) { RideSport.BIKE } + RideSport.FOOT, d.feed(w, null, 110))
    }
}
