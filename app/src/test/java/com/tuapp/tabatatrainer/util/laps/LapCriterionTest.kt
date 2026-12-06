package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 012, T-02b: criterio único de vueltas (RF-5.2) y paso desde los ajustes viejos (RF-5.3) */
class LapCriterionTest {

    @Test
    fun default_is_auto_and_labels_are_in_spanish() {
        assertEquals(LapCriterion.AUTO, LapCriterion.DEFAULT)
        assertEquals(
            listOf("Auto", "Apagado", "Velocidad", "Cadencia", "Pulso"), LapCriterion.values().map { it.label }
        )
    }

    @Test
    fun auto_resolves_to_speed_on_foot_and_pulse_on_bike_with_zones() {
        // Spec 012, RF-5.2 bis
        assertEquals(LapCriterion.SPEED, LapCriterion.AUTO.resolve(RideSport.FOOT, hasZones = true))
        assertEquals(LapCriterion.PULSE, LapCriterion.AUTO.resolve(RideSport.BIKE, hasZones = true))
        assertEquals(LapCriterion.SPEED, LapCriterion.AUTO.resolve(RideSport.BIKE, hasZones = false))
        // Los demás no cambian con el deporte
        assertEquals(LapCriterion.CADENCE, LapCriterion.CADENCE.resolve(RideSport.BIKE, hasZones = true))
        assertEquals(LapCriterion.OFF, LapCriterion.OFF.resolve(RideSport.FOOT, hasZones = true))
        assertEquals(LapCriterion.PULSE, LapCriterion.PULSE.resolve(RideSport.FOOT, hasZones = false))
        assertEquals(LapCriterion.AUTO, LapCriterion.fromName("AUTO"))
    }

    @Test
    fun from_name_unknown_or_missing_is_null() {
        assertNull(LapCriterion.fromName(null))
        assertNull(LapCriterion.fromName("RARO"))
        assertEquals(LapCriterion.CADENCE, LapCriterion.fromName("CADENCE"))
    }

    @Test
    fun migrate_bike_on_wins_with_its_sensitivity() {
        assertEquals(
            LapCriterion.Migrated(LapCriterion.SPEED, GaitSensitivity.TWITCHY),
            LapCriterion.migrate(ActivityLapMode.SOFT, BikeLapMode.SPEED, GaitSensitivity.TWITCHY)
        )
        assertEquals(
            LapCriterion.Migrated(LapCriterion.CADENCE, GaitSensitivity.SOFT),
            LapCriterion.migrate(ActivityLapMode.OFF, BikeLapMode.CADENCE, GaitSensitivity.SOFT)
        )
    }

    @Test
    fun migrate_only_foot_on_becomes_cadence_with_its_sensitivity() {
        assertEquals(
            LapCriterion.Migrated(LapCriterion.CADENCE, GaitSensitivity.TWITCHY),
            LapCriterion.migrate(ActivityLapMode.TWITCHY, BikeLapMode.OFF, GaitSensitivity.SOFT)
        )
    }

    @Test
    fun migrate_nothing_on_is_auto_normal() {
        assertEquals(
            LapCriterion.Migrated(LapCriterion.AUTO, GaitSensitivity.NORMAL),
            LapCriterion.migrate(ActivityLapMode.OFF, BikeLapMode.OFF, GaitSensitivity.TWITCHY)
        )
    }

    @Test
    fun migrate_zones_of_2026_12_04_become_pulse() {
        // Bici por Zonas: Pulso con la sensibilidad de bici
        assertEquals(
            LapCriterion.Migrated(LapCriterion.PULSE, GaitSensitivity.TWITCHY),
            LapCriterion.migrate(ActivityLapMode.SOFT, BikeLapMode.OFF, GaitSensitivity.TWITCHY, oldBikeZones = true)
        )
        // A pie encendido con criterio Zonas: Pulso con la sensibilidad de a pie
        assertEquals(
            LapCriterion.Migrated(LapCriterion.PULSE, GaitSensitivity.SOFT),
            LapCriterion.migrate(ActivityLapMode.SOFT, BikeLapMode.OFF, GaitSensitivity.NORMAL, oldFootZones = true)
        )
        // A pie apagado: Zonas no lo enciende (queda el de por defecto, Auto)
        assertEquals(
            LapCriterion.Migrated(LapCriterion.AUTO, GaitSensitivity.NORMAL),
            LapCriterion.migrate(ActivityLapMode.OFF, BikeLapMode.OFF, GaitSensitivity.SOFT, oldFootZones = true)
        )
        assertEquals(LapCriterion.PULSE, LapCriterion.fromName("PULSE"))
    }
}
