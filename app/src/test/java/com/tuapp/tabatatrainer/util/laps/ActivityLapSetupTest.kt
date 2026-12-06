package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import com.tuapp.tabatatrainer.util.sport.RideSportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 011, T-09: qué vueltas por actividad lleva la ruta ([ActivityLapSetup]) y la pastilla ([ActivityLapChip]) */
class ActivityLapSetupTest {

    /** 10 km/h, sin pasos, pedaleando a 90 rpm: a pie es correr; en bici, Rodando o Intervalo según el criterio */
    private val sample = GaitSample(tSec = 5, distanceM = 14f, speedKmh = 10f, bikeCadence = 90f)

    @Test
    fun foot_uses_the_foot_setting_and_classifier() {
        val setup = ActivityLapSetup.of(RideSport.FOOT, ActivityLapMode.SOFT, BikeLapMode.CADENCE, GaitSensitivity.TWITCHY)!!
        assertEquals(RideSport.FOOT, setup.sport)
        assertEquals(GaitSensitivity.SOFT, setup.sensitivity)
        assertEquals(GaitKind.RUN, setup.classifier(sample, null))
        assertFalse(setup.needsGps)
        assertNull(ActivityLapSetup.of(RideSport.FOOT, ActivityLapMode.OFF, BikeLapMode.SPEED, GaitSensitivity.NORMAL))
    }

    @Test
    fun bike_uses_its_own_criterion_and_sensitivity() {
        val speed = ActivityLapSetup.of(RideSport.BIKE, ActivityLapMode.OFF, BikeLapMode.SPEED, GaitSensitivity.TWITCHY)!!
        assertEquals(GaitSensitivity.TWITCHY, speed.sensitivity)
        assertEquals(GaitKind.RIDE, speed.classifier(sample, null))
        assertTrue(speed.needsGps)

        val cadence = ActivityLapSetup.of(RideSport.BIKE, ActivityLapMode.NORMAL, BikeLapMode.CADENCE, GaitSensitivity.SOFT)!!
        assertEquals(GaitKind.INTERVAL, cadence.classifier(sample, null))
        assertFalse(cadence.needsGps)

        assertNull(ActivityLapSetup.of(RideSport.BIKE, ActivityLapMode.NORMAL, BikeLapMode.OFF, GaitSensitivity.NORMAL))
    }

    @Test
    fun first_lap_starts_at_zero_or_where_the_last_activity_lap_ended() {
        assertEquals(ActivityLapSetup.Anchor(0, 0f, 1_000L), ActivityLapSetup.anchorOf(emptyList(), 1_000L))
        val laps = listOf(
            LapRecord(1, LapType.ACTIVITY, 1, 0, 40, 0f, 100f, 1_000L, 41_000L),
            LapRecord(2, LapType.ACTIVITY, 2, 40, 95, 100f, 180f, 41_000L, 96_000L),
            LapRecord(3, LapType.AUTO, 1, 0, 120, 0f, 1000f, 1_000L, 121_000L)
        )
        assertEquals(ActivityLapSetup.Anchor(95, 180f, 96_000L), ActivityLapSetup.anchorOf(laps, 1_000L))
        // Solo vueltas AUTO / MANUAL: empieza en 0
        assertEquals(ActivityLapSetup.Anchor(0, 0f, 1_000L), ActivityLapSetup.anchorOf(laps.takeLast(1), 1_000L))
    }

    @Test
    fun chip_value_follows_the_chosen_sport() {
        assertEquals("Normal", ActivityLapChip.value(RideSportMode.FOOT, ActivityLapMode.NORMAL, BikeLapMode.CADENCE))
        assertEquals("Apagado", ActivityLapChip.value(RideSportMode.FOOT, ActivityLapMode.OFF, BikeLapMode.CADENCE))
        assertEquals("Cadencia", ActivityLapChip.value(RideSportMode.BIKE, ActivityLapMode.NORMAL, BikeLapMode.CADENCE))
        assertEquals("Apagado", ActivityLapChip.value(RideSportMode.BIKE, ActivityLapMode.NORMAL, BikeLapMode.OFF))
        assertEquals("Pie y bici", ActivityLapChip.value(RideSportMode.AUTO, ActivityLapMode.SOFT, BikeLapMode.SPEED))
        assertEquals("Solo a pie", ActivityLapChip.value(RideSportMode.AUTO, ActivityLapMode.SOFT, BikeLapMode.OFF))
        assertEquals("Solo bici", ActivityLapChip.value(RideSportMode.AUTO, ActivityLapMode.OFF, BikeLapMode.SPEED))
        assertEquals("Apagado", ActivityLapChip.value(RideSportMode.AUTO, ActivityLapMode.OFF, BikeLapMode.OFF))
    }

    @Test
    fun chip_is_on_only_with_something_on_for_the_chosen_sport() {
        assertTrue(ActivityLapChip.isOn(RideSportMode.FOOT, ActivityLapMode.NORMAL, BikeLapMode.OFF))
        assertFalse(ActivityLapChip.isOn(RideSportMode.FOOT, ActivityLapMode.OFF, BikeLapMode.SPEED))
        assertTrue(ActivityLapChip.isOn(RideSportMode.BIKE, ActivityLapMode.OFF, BikeLapMode.SPEED))
        assertFalse(ActivityLapChip.isOn(RideSportMode.BIKE, ActivityLapMode.NORMAL, BikeLapMode.OFF))
        assertTrue(ActivityLapChip.isOn(RideSportMode.AUTO, ActivityLapMode.OFF, BikeLapMode.CADENCE))
        assertFalse(ActivityLapChip.isOn(RideSportMode.AUTO, ActivityLapMode.OFF, BikeLapMode.OFF))
    }

    @Test
    fun dialog_shows_the_sections_of_the_chosen_sport() {
        assertTrue(ActivityLapChip.showsFoot(RideSportMode.FOOT) && !ActivityLapChip.showsBike(RideSportMode.FOOT))
        assertTrue(!ActivityLapChip.showsFoot(RideSportMode.BIKE) && ActivityLapChip.showsBike(RideSportMode.BIKE))
        assertTrue(ActivityLapChip.showsFoot(RideSportMode.AUTO) && ActivityLapChip.showsBike(RideSportMode.AUTO))
    }

    // ------------------------------------------------------------------ zonas (spec 013, RF-3.1 a RF-3.3)

    private val hrSample = GaitSample(tSec = 5, distanceM = 14f, speedKmh = 10f, spm = 160, hr = 150, bikeCadence = 90f)

    @Test
    fun zones_need_the_r3_plus_hr_and_wait_for_the_first_pulse() {
        val zones = HrZones(176)
        val foot = ActivityLapSetup.of(
            RideSport.FOOT, ActivityLapMode.SOFT, BikeLapMode.OFF, GaitSensitivity.NORMAL, FootLapCriterion.ZONES, zones
        )!!
        assertEquals(GaitSensitivity.SOFT, foot.sensitivity)
        assertEquals(GaitKind.R2, foot.classifier(hrSample, null))
        assertTrue(foot.needsHr)
        assertFalse(foot.needsGps)

        val bike = ActivityLapSetup.of(
            RideSport.BIKE, ActivityLapMode.OFF, BikeLapMode.ZONES, GaitSensitivity.TWITCHY, FootLapCriterion.GAIT, zones
        )!!
        assertEquals(GaitSensitivity.TWITCHY, bike.sensitivity)
        assertEquals(GaitKind.R2, bike.classifier(hrSample, null))
        assertTrue(bike.needsHr)
        assertFalse(bike.needsGps)

        // Sin FC de R3+: apagadas (RF-3.3)
        assertNull(ActivityLapSetup.of(RideSport.BIKE, ActivityLapMode.OFF, BikeLapMode.ZONES, GaitSensitivity.NORMAL))
        assertNull(ActivityLapSetup.of(
            RideSport.FOOT, ActivityLapMode.NORMAL, BikeLapMode.OFF, GaitSensitivity.NORMAL, FootLapCriterion.ZONES, null
        ))
        // A pie apagado sigue apagado aunque el criterio sea Zonas
        assertNull(ActivityLapSetup.of(
            RideSport.FOOT, ActivityLapMode.OFF, BikeLapMode.OFF, GaitSensitivity.NORMAL, FootLapCriterion.ZONES, zones
        ))
        // Andar-correr no espera al pulso
        assertFalse(ActivityLapSetup.of(RideSport.FOOT, ActivityLapMode.NORMAL, BikeLapMode.OFF, GaitSensitivity.NORMAL)!!.needsHr)
    }

    @Test
    fun chip_says_zones_when_the_chosen_sport_uses_them() {
        val z = FootLapCriterion.ZONES
        assertEquals("Zonas", ActivityLapChip.value(RideSportMode.FOOT, ActivityLapMode.NORMAL, BikeLapMode.OFF, z))
        assertEquals("Apagado", ActivityLapChip.value(RideSportMode.FOOT, ActivityLapMode.OFF, BikeLapMode.OFF, z))
        assertEquals("Zonas", ActivityLapChip.value(RideSportMode.BIKE, ActivityLapMode.OFF, BikeLapMode.ZONES))
        assertEquals("Zonas", ActivityLapChip.value(RideSportMode.AUTO, ActivityLapMode.NORMAL, BikeLapMode.ZONES, z))
        assertEquals("Pie y bici", ActivityLapChip.value(RideSportMode.AUTO, ActivityLapMode.NORMAL, BikeLapMode.ZONES))
        assertEquals(FootLapCriterion.GAIT, FootLapCriterion.fromName(null))
        assertEquals(FootLapCriterion.ZONES, FootLapCriterion.fromName("ZONES"))
    }
}
