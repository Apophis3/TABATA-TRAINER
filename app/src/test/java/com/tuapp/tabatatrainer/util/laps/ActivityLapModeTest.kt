package com.tuapp.tabatatrainer.util.laps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 010, RF-6.1: ajuste «Vueltas por actividad» (`plan.md` §5.4) */
class ActivityLapModeTest {

    @Test
    fun default_is_off_and_off_has_no_sensitivity() {
        assertEquals(ActivityLapMode.OFF, ActivityLapMode.DEFAULT)
        assertNull(ActivityLapMode.OFF.sensitivity)
    }

    @Test
    fun tapping_cycles_off_soft_normal_twitchy_and_back_to_off() {
        val seen = generateSequence(ActivityLapMode.OFF) { it.next() }.take(5).toList()
        assertEquals(
            listOf(ActivityLapMode.OFF, ActivityLapMode.SOFT, ActivityLapMode.NORMAL, ActivityLapMode.TWITCHY, ActivityLapMode.OFF),
            seen
        )
    }

    @Test
    fun each_level_maps_to_its_sensitivity_and_its_name() {
        assertEquals(GaitSensitivity.SOFT, ActivityLapMode.SOFT.sensitivity)
        assertEquals(GaitSensitivity.NORMAL, ActivityLapMode.NORMAL.sensitivity)
        assertEquals(GaitSensitivity.TWITCHY, ActivityLapMode.TWITCHY.sensitivity)
        assertEquals(listOf("Apagado", "Suave", "Normal", "Nerviosa"), ActivityLapMode.values().map { it.label })
    }

    @Test
    fun saved_value_missing_or_unknown_is_off() {
        assertEquals(ActivityLapMode.OFF, ActivityLapMode.fromName(null))
        assertEquals(ActivityLapMode.OFF, ActivityLapMode.fromName("RARO"))
        assertEquals(ActivityLapMode.TWITCHY, ActivityLapMode.fromName("TWITCHY"))
    }
}
