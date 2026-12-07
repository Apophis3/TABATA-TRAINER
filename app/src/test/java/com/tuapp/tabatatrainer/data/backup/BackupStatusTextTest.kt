package com.tuapp.tabatatrainer.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Spec 017, D2 y D5: textos de Ajustes y aviso de Home (`plan.md` §3) */
class BackupStatusTextTest {

    private val utc = ZoneOffset.UTC
    private fun at(day: Int, h: Int, mi: Int): Long =
        LocalDateTime.of(2026, 12, day, h, mi).toInstant(utc).toEpochMilli()

    private val now = at(7, 18, 0)

    private fun last(status: BackupStatus) = BackupStatusText.lastCopy(status, now, utc)

    @Test
    fun last_copy_today_yesterday_or_date() {
        assertEquals("Última copia: hoy 16:42 (27 sesiones)", last(BackupStatus(at(7, 16, 42), "x.db", 27)))
        assertEquals("Última copia: ayer 09:05 (1 sesión)", last(BackupStatus(at(6, 9, 5), "x.db", 1)))
        assertEquals("Última copia: 05/12 18:30", last(BackupStatus(at(5, 18, 30), "x.db", null)))
    }

    @Test
    fun no_copies_yet_or_old_android() {
        assertEquals("Aún no hay copias", last(BackupStatus()))
        assertEquals(BackupStatusText.UNSUPPORTED, last(BackupStatus(lastOkMs = at(7, 10, 0), supported = false)))
    }

    @Test
    fun failure_shows_only_if_newer_than_the_last_good_copy() {
        val failedAfter = BackupStatus(lastOkMs = at(7, 10, 0), lastErrorMs = at(7, 11, 0), lastError = "disco lleno")
        assertTrue(failedAfter.lastFailed)
        assertEquals("La última copia falló (hoy 11:00): disco lleno",
            BackupStatusText.lastError(failedAfter, now, utc))

        val okAfter = failedAfter.copy(lastOkMs = at(7, 12, 0))
        assertFalse(okAfter.lastFailed)
        assertNull(BackupStatusText.lastError(okAfter, now, utc))

        val neverOk = BackupStatus(lastErrorMs = at(6, 20, 0), lastError = "x")
        assertTrue(neverOk.lastFailed)
        assertNull(BackupStatusText.lastError(BackupStatus(), now, utc))
    }

    @Test
    fun result_of_backup_now() {
        assertEquals("Copia hecha: tabata_20261207_1145_v13.db (33 sesiones)",
            BackupStatusText.result(BackupResult.Done("tabata_20261207_1145_v13.db", 33, 2_236_416)))
        assertEquals("No se pudo hacer la copia: sin espacio", BackupStatusText.result(BackupResult.Failed("sin espacio")))
        assertEquals(BackupStatusText.UNSUPPORTED, BackupStatusText.result(BackupResult.Unsupported))
    }

    @Test
    fun result_of_import() {
        assertEquals("Importadas 0 sesiones (33 ya estaban)",
            BackupStatusText.importResult(ImportResult.Done(0, 33, 0)))
        assertEquals("Importada 1 sesión (26 ya estaban)",
            BackupStatusText.importResult(ImportResult.Done(1, 26, 0)))
        assertEquals("Importadas 5 sesiones (0 ya estaban, 2 sensores)",
            BackupStatusText.importResult(ImportResult.Done(5, 0, 2)))
        assertEquals("Actualiza la app para importar esta copia",
            BackupStatusText.importResult(ImportResult.Refused(BackupCheck.TOO_NEW)))
        assertEquals("No se pudo importar la copia: sin permiso",
            BackupStatusText.importResult(ImportResult.Failed("sin permiso")))
    }
}
