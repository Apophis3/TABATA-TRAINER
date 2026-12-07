package com.tuapp.tabatatrainer.data.local

import com.tuapp.tabatatrainer.data.backup.BackupCheck
import com.tuapp.tabatatrainer.data.backup.BackupCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * Spec 019, T-02 (`plan.md` §2): la migración 13→14 añade la papelera (`deletedAt`), el tramo de cada punto GPS
 * (`segment`) y el enlace del tramo nuevo de «Seguir esta salida» (`continuesSessionId`), que existen en las
 * entidades con valores que dejan las sesiones antiguas visibles y en el primer tramo. El SQL se probó además con
 * Python sobre una copia de la base del S22 (`herramientas/migration_sql_test.py`).
 */
class TrashMigrationTest {

    private data class Added(val table: String, val column: String, val type: String)

    private fun migratedColumns(): List<Added> =
        DatabaseMigrations.MIGRATION_13_14_STATEMENTS.map {
            val m = Regex("""ALTER TABLE (\w+) ADD COLUMN (\w+) (.+)""").find(it)!!
            Added(m.groupValues[1], m.groupValues[2], m.groupValues[3])
        }

    private fun field(cls: Class<*>, name: String) =
        cls.declaredFields
            .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
            .single { it.name == name }

    @Test
    fun migration_goes_from_13_to_14_and_is_registered() {
        assertEquals(13, DatabaseMigrations.MIGRATION_13_14.startVersion)
        assertEquals(14, DatabaseMigrations.MIGRATION_13_14.endVersion)
        assertTrue(DatabaseMigrations.ALL_MIGRATIONS.contains(DatabaseMigrations.MIGRATION_13_14))
        val byStart = DatabaseMigrations.ALL_MIGRATIONS.associateBy { it.startVersion }
        assertEquals(14, byStart.getValue(13).endVersion)
        assertEquals(13, byStart.getValue(12).endVersion)
    }

    @Test
    fun migration_adds_exactly_the_three_columns() {
        assertEquals(
            listOf(
                Added("workout_sessions", "deletedAt", "INTEGER"),
                Added("gps_points", "segment", "INTEGER NOT NULL DEFAULT 0"),
                Added("workout_sessions", "continuesSessionId", "TEXT")
            ),
            migratedColumns()
        )
    }

    @Test
    fun new_columns_exist_in_the_entities_with_matching_types() {
        // Long? / String? → columnas que admiten null; Int → NOT NULL (con DEFAULT 0 en la migración, como LapEntity.typeNumber)
        assertEquals(java.lang.Long::class.java, field(WorkoutSessionEntity::class.java, "deletedAt").type)
        assertEquals(String::class.java, field(WorkoutSessionEntity::class.java, "continuesSessionId").type)
        assertEquals(Int::class.javaPrimitiveType, field(GpsPointEntity::class.java, "segment").type)
    }

    @Test
    fun new_sessions_and_points_are_visible_and_in_the_first_segment() {
        val s = WorkoutSessionEntity(id = "x", warmupSeconds = 0, workSeconds = 0, restSeconds = 0, totalRounds = 0)
        assertNull(s.deletedAt)
        assertNull(s.continuesSessionId)
        val p = GpsPointEntity(
            sessionId = "x", timestamp = 0L, latitude = 0.0, longitude = 0.0, altitude = null, speed = null,
            accuracy = null, phase = "FREE_RIDE", round = 1
        )
        assertEquals(0, p.segment)
    }

    @Test
    fun visible_means_not_in_trash_and_not_an_unjoined_continuation() {
        assertEquals("deletedAt IS NULL AND continuesSessionId IS NULL", VISIBLE_SESSION)
    }

    @Test
    fun old_backups_v13_are_migrated_on_import_and_v14_join_as_they_are() {
        // Spec 017: una copia v13 (sin las columnas nuevas) se migra con las mismas migraciones de la app
        val real = DatabaseMigrations.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }.toSet()
        assertEquals(BackupCheck.MIGRATE, BackupCompat.check(13, true, appVersion = 14, migrations = real))
        assertEquals(BackupCheck.MIGRATE, BackupCompat.check(8, true, appVersion = 14, migrations = real))
        assertEquals(BackupCheck.SAME, BackupCompat.check(14, true, appVersion = 14, migrations = real))
    }
}
