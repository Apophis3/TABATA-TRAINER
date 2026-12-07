package com.tuapp.tabatatrainer.util.finish

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 019, D4 (papelera 30 días) y D5 / P7 («Seguir esta salida» 6 h) */
class TrashPolicyTest {

    private val day = TrashPolicy.DAY_MS
    private val hour = 60L * 60 * 1000
    private val now = 1_796_650_285_712L   // fin de la ruta af005438 (2026-12-07 13:31)

    @Test
    fun expires_after_thirty_days() {
        assertFalse(TrashPolicy.isExpired(now - 30 * day, now))
        assertTrue(TrashPolicy.isExpired(now - 30 * day - 1, now))
        assertEquals(now - 30 * day, TrashPolicy.expiryLimit(now))
    }

    @Test
    fun days_left_round_up() {
        assertEquals(30, TrashPolicy.daysLeft(now, now))
        assertEquals(1, TrashPolicy.daysLeft(now - 29 * day - 23 * hour, now))   // queda 1 h → «1 día»
        assertEquals(0, TrashPolicy.daysLeft(now - 30 * day, now))
        assertEquals(0, TrashPolicy.daysLeft(now - 40 * day, now))
    }

    private fun canContinue(
        type: String = TrashPolicy.FREE_RIDE,
        end: Long? = now - hour,
        deletedAt: Long? = null,
        latest: Boolean = true,
        running: Boolean = false
    ) = TrashPolicy.canContinue(type, end, deletedAt, latest, running, now)

    @Test
    fun last_free_ride_within_six_hours_can_continue() {
        assertTrue(canContinue())
        assertTrue(canContinue(end = now - 6 * hour))
        assertTrue(canContinue(end = now))
    }

    @Test
    fun not_after_six_hours_nor_without_end() {
        assertFalse(canContinue(end = now - 6 * hour - 1))
        assertFalse(canContinue(end = null))
        assertFalse(canContinue(end = now + hour))   // fin en el futuro (reloj cambiado): no
    }

    @Test
    fun not_tabata_nor_trash_nor_older_nor_while_recording() {
        assertFalse(canContinue(type = "TABATA"))
        assertFalse(canContinue(deletedAt = now))
        assertFalse(canContinue(latest = false))
        assertFalse(canContinue(running = true))
    }
}
