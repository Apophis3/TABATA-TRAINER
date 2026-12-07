package com.tuapp.tabatatrainer.data.backup

import com.tuapp.tabatatrainer.data.local.DatabaseMigrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 017, D5 y casos límite: ¿se puede importar la copia? (`plan.md` §1) */
class BackupCompatTest {

    /** Las migraciones de hoy: 4→7 y 8→13 (no hay 7→8) */
    private val migrations = setOf(4 to 5, 5 to 6, 6 to 7, 8 to 9, 9 to 10, 10 to 11, 11 to 12, 12 to 13)

    private fun check(version: Int?, hasSessions: Boolean = true) =
        BackupCompat.check(version, hasSessions, appVersion = 13, migrations = migrations)

    @Test
    fun same_version_merges_as_it_is() {
        assertEquals(BackupCheck.SAME, check(13))
        assertNull(BackupCheck.SAME.message)
    }

    @Test
    fun older_with_migrations_up_to_today_is_migrated() {
        assertEquals(BackupCheck.MIGRATE, check(12))
        assertEquals(BackupCheck.MIGRATE, check(8))
        assertNull(BackupCheck.MIGRATE.message)
    }

    @Test
    fun older_without_a_migration_chain_is_too_old() {
        assertEquals(BackupCheck.TOO_OLD, check(7))   // falta 7→8
        assertEquals(BackupCheck.TOO_OLD, check(5))
        assertEquals(BackupCheck.TOO_OLD, check(3))
        assertEquals("Copia demasiado antigua para importarla", BackupCheck.TOO_OLD.message)
    }

    @Test
    fun newer_than_the_app_is_not_imported() {
        assertEquals(BackupCheck.TOO_NEW, check(14))
        assertEquals("Actualiza la app para importar esta copia", BackupCheck.TOO_NEW.message)
    }

    @Test
    fun without_room_version_or_sessions_table_it_is_not_ours() {
        assertEquals(BackupCheck.NOT_OURS, check(null))
        assertEquals(BackupCheck.NOT_OURS, check(0))
        assertEquals(BackupCheck.NOT_OURS, check(13, hasSessions = false))
        assertNotNull(BackupCheck.NOT_OURS.message)
    }

    @Test
    fun migration_chain_only_goes_up_and_may_jump() {
        assertTrue(BackupCompat.canMigrate(1, 5, setOf(1 to 3, 3 to 5)))
        assertTrue(BackupCompat.canMigrate(1, 5, setOf(1 to 2, 1 to 4, 4 to 5)))
        assertFalse(BackupCompat.canMigrate(1, 5, setOf(1 to 6, 6 to 5)))
        assertFalse(BackupCompat.canMigrate(1, 5, emptySet()))
    }

    @Test
    fun app_migrations_reach_the_current_version_from_v8() {
        // Con la lista real de la app (lo que usará la T-04)
        val real = DatabaseMigrations.ALL_MIGRATIONS.map { it.startVersion to it.endVersion }.toSet()
        assertTrue(BackupCompat.canMigrate(8, 13, real))
        assertFalse(BackupCompat.canMigrate(7, 13, real))
    }
}
