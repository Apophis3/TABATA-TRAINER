package com.tuapp.tabatatrainer.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * Spec 010, T-02 (R5 y fase B): la migración 11→12 añade `sensor_readings.stepCadence` (entero, puede ser null)
 * y `lap_records.label` (texto, puede ser null), que existen en las entidades, sin necesitar Android.
 */
class ActivityLapMigrationTest {

    private data class Added(val table: String, val column: String, val type: String)

    private fun migratedColumns(): List<Added> =
        DatabaseMigrations.MIGRATION_11_12_STATEMENTS.map {
            val m = Regex("""ALTER TABLE (\w+) ADD COLUMN (\w+) (.+)""").find(it)!!
            Added(m.groupValues[1], m.groupValues[2], m.groupValues[3])
        }

    private fun fieldOf(entity: Class<*>, name: String) =
        entity.declaredFields
            .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
            .single { it.name == name }

    @Test
    fun migration_goes_from_11_to_12_and_is_registered() {
        assertEquals(11, DatabaseMigrations.MIGRATION_11_12.startVersion)
        assertEquals(12, DatabaseMigrations.MIGRATION_11_12.endVersion)
        assertTrue(DatabaseMigrations.ALL_MIGRATIONS.contains(DatabaseMigrations.MIGRATION_11_12))
    }

    @Test
    fun migration_adds_exactly_step_cadence_and_label() {
        assertEquals(
            listOf(
                Added("sensor_readings", "stepCadence", "INTEGER"),
                Added("lap_records", "label", "TEXT")
            ),
            migratedColumns()
        )
    }

    @Test
    fun new_columns_are_nullable_so_old_rows_survive() {
        DatabaseMigrations.MIGRATION_11_12_STATEMENTS.forEach {
            assertFalse("No debe ser NOT NULL: $it", it.contains("NOT NULL"))
        }
    }

    @Test
    fun new_columns_exist_in_the_entities_with_the_right_type() {
        // Int? se compila como java.lang.Integer (objeto, puede ser null)
        assertEquals(Int::class.javaObjectType, fieldOf(SensorReadingEntity::class.java, "stepCadence").type)
        assertEquals(String::class.java, fieldOf(LapEntity::class.java, "label").type)
    }

    @Test
    fun readings_and_laps_built_without_the_new_fields_keep_them_null() {
        // Así WorkoutService (Tabata) no cambia y las filas antiguas quedan vacías (RF-5.3)
        val r = SensorReadingEntity(
            sessionId = "s", timestamp = 0L, heartRate = 120, heartRate2 = null,
            cadence = null, phase = "WORK", round = 1
        )
        assertNull(r.stepCadence)
        val lap = LapEntity(
            sessionId = "s", lapNumber = 1, startTimestamp = 0L, endTimestamp = 1_000L,
            startDistanceMeters = 0f, endDistanceMeters = 100f, avgSpeedKmh = 6f, maxSpeedKmh = 7f,
            avgHeartRate = null, maxHeartRate = null, avgCadence = null, elevationGain = null
        )
        assertNull(lap.label)
    }

    @Test
    fun migrations_chain_reaches_version_12() {
        val byStart = DatabaseMigrations.ALL_MIGRATIONS.associateBy { it.startVersion }
        assertEquals(12, byStart.getValue(11).endVersion)
        assertEquals(11, byStart.getValue(10).endVersion)
    }
}
