package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import com.tuapp.tabatatrainer.util.sport.RideSportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 012, RF-6.1 a RF-6.3 (T-04): cuándo un cambio en marcha cierra el tramo y cambia el tracker */
class ActivityLapReconfigTest {

    private fun set(
        criterion: LapCriterion,
        sensitivity: GaitSensitivity = GaitSensitivity.NORMAL,
        mode: RideSportMode = RideSportMode.AUTO
    ) = RideLiveSettings(mode, criterion, sensitivity)

    private val foot = RideSport.FOOT
    private val bike = RideSport.BIKE

    @Test
    fun criterion_or_sensitivity_change_restarts() {
        assertTrue(ActivityLapReconfig.restarts(foot, set(LapCriterion.SPEED), foot, set(LapCriterion.CADENCE), true))
        assertTrue(
            ActivityLapReconfig.restarts(
                foot, set(LapCriterion.SPEED), foot, set(LapCriterion.SPEED, GaitSensitivity.TWITCHY), true
            )
        )
        // A Apagado: se cierra el tramo (RF-6.1)
        assertTrue(ActivityLapReconfig.restarts(bike, set(LapCriterion.PULSE), bike, set(LapCriterion.OFF), true))
    }

    @Test
    fun same_effective_criterion_does_not_restart() {
        // Auto en bici ya es Pulso; Auto a pie ya es Velocidad
        assertFalse(ActivityLapReconfig.restarts(bike, set(LapCriterion.AUTO), bike, set(LapCriterion.PULSE), true))
        assertFalse(ActivityLapReconfig.restarts(foot, set(LapCriterion.AUTO), foot, set(LapCriterion.SPEED), true))
        // Sin zonas, Pulso no funciona: pasar de Apagado a Pulso no cambia nada
        assertFalse(ActivityLapReconfig.restarts(foot, set(LapCriterion.OFF), foot, set(LapCriterion.PULSE), false))
        // Sensibilidad con las vueltas apagadas
        assertFalse(
            ActivityLapReconfig.restarts(
                foot, set(LapCriterion.OFF), foot, set(LapCriterion.OFF, GaitSensitivity.SOFT), true
            )
        )
        // Solo el Deporte (Auto → A pie yendo a pie): mismo deporte, mismas vueltas
        assertFalse(
            ActivityLapReconfig.restarts(
                foot, set(LapCriterion.SPEED), foot, set(LapCriterion.SPEED, mode = RideSportMode.FOOT), true
            )
        )
    }

    @Test
    fun sport_change_always_restarts() {
        assertTrue(
            ActivityLapReconfig.restarts(
                foot, set(LapCriterion.CADENCE), bike, set(LapCriterion.CADENCE, mode = RideSportMode.BIKE), true
            )
        )
    }

    @Test
    fun effective_criterion() {
        assertEquals(LapCriterion.PULSE, ActivityLapReconfig.effective(LapCriterion.AUTO, bike, hasZones = true))
        assertEquals(LapCriterion.SPEED, ActivityLapReconfig.effective(LapCriterion.AUTO, bike, hasZones = false))
        assertEquals(LapCriterion.OFF, ActivityLapReconfig.effective(LapCriterion.PULSE, foot, hasZones = false))
        assertEquals(LapCriterion.CADENCE, ActivityLapReconfig.effective(LapCriterion.CADENCE, bike, hasZones = false))
    }
}
