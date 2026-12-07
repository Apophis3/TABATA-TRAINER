package com.tuapp.tabatatrainer.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Spec 017, D3: nombre de las copias (`plan.md` §1) */
class BackupNameTest {

    private val utc = ZoneOffset.UTC
    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0): Long =
        LocalDateTime.of(y, mo, d, h, mi, s).toInstant(utc).toEpochMilli()

    @Test
    fun format_uses_local_time_to_the_minute_and_schema_version() {
        assertEquals("tabata_20261207_1642_v13.db", BackupName.format(ms(2026, 12, 7, 16, 42, 30), 13, utc))
        assertEquals("tabata_20260105_0903_v9.db", BackupName.format(ms(2026, 1, 5, 9, 3), 9, utc))
    }

    @Test
    fun parse_reads_back_time_and_version() {
        val name = BackupName.format(ms(2026, 12, 7, 16, 42, 30), 13, utc)
        assertEquals(BackupName(ms(2026, 12, 7, 16, 42), 13), BackupName.parse(name, utc))
    }

    @Test
    fun parse_accepts_the_suffix_android_adds_to_repeated_names() {
        assertEquals(BackupName(ms(2026, 12, 7, 16, 42), 13), BackupName.parse("tabata_20261207_1642_v13 (1).db", utc))
        assertEquals(BackupName(ms(2026, 12, 7, 16, 42), 13), BackupName.parse("tabata_20261207_1642_v13 (12).db", utc))
    }

    @Test
    fun parse_rejects_other_files() {
        listOf(
            "tabata_trainer_db",
            "foto.jpg",
            "tabata_20261207_1642_v13.db.tmp",
            "tabata_20261207_1642.db",
            "tabata_20261307_1642_v13.db",   // mes 13
            "tabata_20261207_2561_v13.db",   // hora 25
            "copia tabata_20261207_1642_v13.db"
        ).forEach { assertNull(it, BackupName.parse(it, utc)) }
    }

    @Test
    fun folder_is_documents_tabata_trainer_copias() {
        assertEquals("Documents/TabataTrainer/Copias/", BackupName.FOLDER)
    }
}
