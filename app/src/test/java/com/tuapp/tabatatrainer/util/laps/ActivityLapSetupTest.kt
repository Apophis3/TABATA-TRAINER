package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec 011, T-09 / spec 012, T-02b (RF-5.2): qué vueltas por actividad lleva la ruta ([ActivityLapSetup]) con un solo
 * criterio para a pie y bici, y la pastilla ([ActivityLapChip])
 */
class ActivityLapSetupTest {

    /** 10 km/h, sin pasos, pedaleando a 90 rpm: a pie es correr; en bici, Rodando o Intervalo según el criterio */
    private val sample = GaitSample(tSec = 5, distanceM = 14f, speedKmh = 10f, bikeCadence = 90f)

    /** 10 km/h con 100 pasos/min: por pasos es andar, solo por velocidad es correr */
    private val walkingSteps = GaitSample(tSec = 5, distanceM = 14f, speedKmh = 10f, spm = 100)

    @Test
    fun foot_speed_uses_only_gps_speed() {
        val setup = ActivityLapSetup.of(RideSport.FOOT, LapCriterion.SPEED, GaitSensitivity.NORMAL)!!
        assertEquals(RideSport.FOOT, setup.sport)
        assertEquals(GaitSensitivity.NORMAL, setup.sensitivity)
        assertEquals(GaitKind.RUN, setup.classifier(walkingSteps, null))
        assertTrue(setup.needsGps)
        assertEquals("A pie · Velocidad · Normal", setup.label)
    }

    @Test
    fun foot_cadence_uses_the_steps() {
        val setup = ActivityLapSetup.of(RideSport.FOOT, LapCriterion.CADENCE, GaitSensitivity.SOFT)!!
        assertEquals(GaitSensitivity.SOFT, setup.sensitivity)
        assertEquals(GaitKind.WALK, setup.classifier(walkingSteps, null))
        assertEquals(GaitKind.RUN, setup.classifier(sample, null))   // sin pasos: por la velocidad
        assertFalse(setup.needsGps)
        assertEquals("A pie · Cadencia · Suave", setup.label)
    }

    @Test
    fun bike_uses_the_same_criterion_and_sensitivity() {
        val speed = ActivityLapSetup.of(RideSport.BIKE, LapCriterion.SPEED, GaitSensitivity.TWITCHY)!!
        assertEquals(GaitSensitivity.TWITCHY, speed.sensitivity)
        assertEquals(GaitKind.RIDE, speed.classifier(sample, null))
        assertTrue(speed.needsGps)
        assertEquals("Bici · Velocidad · Nerviosa", speed.label)

        val cadence = ActivityLapSetup.of(RideSport.BIKE, LapCriterion.CADENCE, GaitSensitivity.SOFT)!!
        assertEquals(GaitKind.INTERVAL, cadence.classifier(sample, null))
        assertFalse(cadence.needsGps)
    }

    @Test
    fun off_gives_no_laps_on_foot_or_bike() {
        assertNull(ActivityLapSetup.of(RideSport.FOOT, LapCriterion.OFF, GaitSensitivity.NORMAL))
        assertNull(ActivityLapSetup.of(RideSport.BIKE, LapCriterion.OFF, GaitSensitivity.TWITCHY))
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
    fun chip_shows_the_criterion_and_is_on_unless_off() {
        assertEquals(
            listOf("Auto", "Apagado", "Velocidad", "Cadencia", "Pulso"),
            LapCriterion.values().map { ActivityLapChip.value(it) }
        )
        assertTrue(ActivityLapChip.isOn(LapCriterion.AUTO))
        assertFalse(ActivityLapChip.isOn(LapCriterion.OFF))
        assertTrue(ActivityLapChip.isOn(LapCriterion.SPEED))
        assertTrue(ActivityLapChip.isOn(LapCriterion.CADENCE))
        assertTrue(ActivityLapChip.isOn(LapCriterion.PULSE))
    }

    // ------------------------------------------------------------------ Pulso (spec 013 con la 012, T-02c)

    private val hrSample = GaitSample(tSec = 5, distanceM = 14f, speedKmh = 10f, spm = 160, hr = 150, bikeCadence = 90f)

    @Test
    fun pulse_uses_the_profile_zones_on_foot_and_bike_and_waits_for_the_first_pulse() {
        val zones = PulseZones(176)
        val foot = ActivityLapSetup.of(RideSport.FOOT, LapCriterion.PULSE, GaitSensitivity.SOFT, zones)!!
        assertEquals(GaitSensitivity.SOFT, foot.sensitivity)
        assertEquals(GaitKind.R2, foot.classifier(hrSample, null))
        assertTrue(foot.needsHr)
        assertFalse(foot.needsGps)
        assertEquals("A pie · Pulso · Suave (FC ref. 176)", foot.label)

        val bike = ActivityLapSetup.of(RideSport.BIKE, LapCriterion.PULSE, GaitSensitivity.TWITCHY, zones)!!
        assertEquals(GaitSensitivity.TWITCHY, bike.sensitivity)
        assertEquals(GaitKind.R2, bike.classifier(hrSample, null))
        assertTrue(bike.needsHr)
        assertFalse(bike.needsGps)

        // Velocidad y Cadencia no esperan al pulso
        assertFalse(ActivityLapSetup.of(RideSport.FOOT, LapCriterion.CADENCE, GaitSensitivity.NORMAL, zones)!!.needsHr)
    }

    // ------------------------------------------------------------------ Auto (spec 012, RF-5.2 bis, T-02d)

    @Test
    fun auto_on_foot_goes_by_speed_only() {
        val setup = ActivityLapSetup.of(RideSport.FOOT, LapCriterion.AUTO, GaitSensitivity.NORMAL, PulseZones(185))!!
        assertEquals(GaitKind.RUN, setup.classifier(walkingSteps, null))   // pasos de andar, pero 10 km/h: correr
        assertTrue(setup.needsGps)
        assertFalse(setup.needsHr)
        assertEquals("A pie · Auto: Velocidad · Normal", setup.label)
    }

    @Test
    fun auto_on_bike_goes_by_pulse_or_by_speed_without_profile_zones() {
        val pulse = ActivityLapSetup.of(RideSport.BIKE, LapCriterion.AUTO, GaitSensitivity.NORMAL, PulseZones(185))!!
        assertEquals(GaitKind.R2, pulse.classifier(hrSample, null))   // 150 lpm con 185: R2 (148–166)
        assertTrue(pulse.needsHr)
        assertFalse(pulse.needsGps)
        assertEquals("Bici · Auto: Pulso · Normal (FC ref. 185)", pulse.label)

        val speed = ActivityLapSetup.of(RideSport.BIKE, LapCriterion.AUTO, GaitSensitivity.SOFT, null)!!
        assertEquals(GaitKind.RIDE, speed.classifier(sample, null))
        assertTrue(speed.needsGps)
        assertFalse(speed.needsHr)
        assertEquals("Bici · Auto: Velocidad · Suave", speed.label)
    }

    @Test
    fun pulse_without_profile_zones_gives_no_laps() {
        assertNull(ActivityLapSetup.of(RideSport.FOOT, LapCriterion.PULSE, GaitSensitivity.NORMAL))
        assertNull(ActivityLapSetup.of(RideSport.BIKE, LapCriterion.PULSE, GaitSensitivity.NORMAL, null))
    }
}
