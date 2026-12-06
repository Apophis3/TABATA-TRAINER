package com.tuapp.tabatatrainer.util.laps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 012, T-02b: criterio único de vueltas (RF-5.2) y paso desde los ajustes viejos (RF-5.3) */
class LapCriterionTest {

    @Test
    fun default_is_off_and_labels_are_in_spanish() {
        assertEquals(LapCriterion.OFF, LapCriterion.DEFAULT)
        assertEquals(listOf("Apagado", "Velocidad", "Cadencia"), LapCriterion.values().map { it.label })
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
    fun migrate_nothing_on_is_off_normal() {
        assertEquals(
            LapCriterion.Migrated(LapCriterion.OFF, GaitSensitivity.NORMAL),
            LapCriterion.migrate(ActivityLapMode.OFF, BikeLapMode.OFF, GaitSensitivity.TWITCHY)
        )
    }
}
