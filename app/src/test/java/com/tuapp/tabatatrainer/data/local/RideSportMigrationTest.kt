package com.tuapp.tabatatrainer.data.local

import com.tuapp.tabatatrainer.util.sport.RideSport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * Spec 011, T-02 (RF-2.1, RF-2.2): la migración 12→13 añade `workout_sessions.sport` (texto, puede ser null), que
 * existe en la entidad, sin necesitar Android.
 */
class RideSportMigrationTest {

    private data class Added(val table: String, val column: String, val type: String)

    private fun migratedColumns(): List<Added> =
        DatabaseMigrations.MIGRATION_12_13_STATEMENTS.map {
            val m = Regex("""ALTER TABLE (\w+) ADD COLUMN (\w+) (.+)""").find(it)!!
            Added(m.groupValues[1], m.groupValues[2], m.groupValues[3])
        }

    private fun sessionField(name: String) =
        WorkoutSessionEntity::class.java.declaredFields
            .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
            .single { it.name == name }

    @Test
    fun migration_goes_from_12_to_13_and_is_registered() {
        assertEquals(12, DatabaseMigrations.MIGRATION_12_13.startVersion)
        assertEquals(13, DatabaseMigrations.MIGRATION_12_13.endVersion)
        assertTrue(DatabaseMigrations.ALL_MIGRATIONS.contains(DatabaseMigrations.MIGRATION_12_13))
    }

    @Test
    fun migration_adds_exactly_the_sport_column() {
        assertEquals(listOf(Added("workout_sessions", "sport", "TEXT")), migratedColumns())
    }

    @Test
    fun new_column_is_nullable_so_old_sessions_survive_untouched() {
        DatabaseMigrations.MIGRATION_12_13_STATEMENTS.forEach {
            assertFalse("No debe ser NOT NULL: $it", it.contains("NOT NULL"))
            assertFalse("No debe reescribir las antiguas con DEFAULT: $it", it.contains("DEFAULT"))
        }
    }

    @Test
    fun sport_exists_in_the_entity_as_text() {
        assertEquals(String::class.java, sessionField("sport").type)
    }

    @Test
    fun session_built_without_sport_keeps_it_null() {
        // Así WorkoutService (Tabata, RF-2.3) no cambia y las sesiones antiguas quedan con null (RF-2.2)
        val s = WorkoutSessionEntity(id = "x", warmupSeconds = 0, workSeconds = 0, restSeconds = 0, totalRounds = 0)
        assertNull(s.sport)
        assertNull(RideSport.ofLegacy(s.activityType, s.sport, s.avgCadence))   // Tabata: sin deporte
    }

    @Test
    fun saved_values_are_the_names_of_ride_sport() {
        // Lo que escribirá el servicio al Detener (T-03) se lee de vuelta con RideSport.fromName
        RideSport.values().forEach {
            val s = WorkoutSessionEntity(
                id = "x", warmupSeconds = 0, workSeconds = 0, restSeconds = 0, totalRounds = 0,
                activityType = RideSport.ACTIVITY_FREE_RIDE, sport = it.name
            )
            assertEquals(it, RideSport.ofLegacy(s.activityType, s.sport, s.avgCadence))
        }
        assertEquals(listOf("FOOT", "BIKE"), RideSport.values().map { it.name })
    }

    @Test
    fun migrations_chain_reaches_version_13() {
        val byStart = DatabaseMigrations.ALL_MIGRATIONS.associateBy { it.startVersion }
        assertEquals(13, byStart.getValue(12).endVersion)
        assertEquals(12, byStart.getValue(11).endVersion)
    }
}
