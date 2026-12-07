package com.tuapp.tabatatrainer.data.local

import com.tuapp.tabatatrainer.data.backup.BackupCheck
import com.tuapp.tabatatrainer.data.backup.BackupCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * Spec 021, T-02 (`plan.md` §2): la migración 14→15 crea `step_minutes` igual que la entidad `StepMinuteEntity` y no
 * toca ninguna tabla que ya hubiera. El SQL se probó además con Python sobre una copia de la base del S22
 * (`specs/021-own-pedometer/herramientas/migration_sql_test.py`).
 */
class StepMinuteMigrationTest {

    private val statement get() = DatabaseMigrations.MIGRATION_14_15_STATEMENTS.single()

    private fun fieldsOf(cls: Class<*>) =
        cls.declaredFields.filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }

    @Test
    fun migration_goes_from_14_to_15_and_is_registered() {
        assertEquals(14, DatabaseMigrations.MIGRATION_14_15.startVersion)
        assertEquals(15, DatabaseMigrations.MIGRATION_14_15.endVersion)
        assertTrue(DatabaseMigrations.ALL_MIGRATIONS.contains(DatabaseMigrations.MIGRATION_14_15))
        val byStart = DatabaseMigrations.ALL_MIGRATIONS.associateBy { it.startVersion }
        assertEquals(15, byStart.getValue(14).endVersion)
        assertEquals(14, byStart.getValue(13).endVersion)
    }

    @Test
    fun migration_only_creates_the_step_minutes_table() {
        assertTrue(statement.startsWith("CREATE TABLE IF NOT EXISTS `step_minutes`"))
        listOf("ALTER", "DROP", "DELETE", "UPDATE", "INSERT").forEach {
            assertFalse("No debe tocar otras tablas: $it", statement.contains(it))
        }
    }

    @Test
    fun table_matches_the_entity() {
        // Como la crea Room: columnas en el orden de la entidad, Long → INTEGER NOT NULL, clave minuteStartMs
        assertEquals(
            "CREATE TABLE IF NOT EXISTS `step_minutes` (`minuteStartMs` INTEGER NOT NULL, `steps` INTEGER NOT NULL, " +
                "PRIMARY KEY(`minuteStartMs`))",
            statement
        )
        val fields = fieldsOf(StepMinuteEntity::class.java)
        assertEquals(setOf("minuteStartMs", "steps"), fields.map { it.name }.toSet())
        fields.forEach { assertEquals(Long::class.javaPrimitiveType, it.type) }
    }

    @Test
    fun a_backup_from_version_14_can_still_be_imported() {
        val migrations = DatabaseMigrations.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }.toSet()
        assertEquals(BackupCheck.MIGRATE, BackupCompat.check(14, true, 15, migrations))
        assertEquals(BackupCheck.MIGRATE, BackupCompat.check(9, true, 15, migrations))
        assertEquals(BackupCheck.SAME, BackupCompat.check(15, true, 15, migrations))
    }
}
