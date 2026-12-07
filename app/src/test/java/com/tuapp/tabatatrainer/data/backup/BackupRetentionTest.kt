package com.tuapp.tabatatrainer.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Spec 017, D4 y RF-2: qué copias se borran (`plan.md` §1) */
class BackupRetentionTest {

    private val utc = ZoneOffset.UTC
    private val today = LocalDateTime.of(2026, 12, 7, 0, 0)
    private val now = at(0, 12, 0)   // 2026-12-07 12:00

    /** [daysBack] días antes de hoy, a las [h]:[mi] */
    private fun at(daysBack: Int, h: Int, mi: Int): Long =
        today.minusDays(daysBack.toLong()).withHour(h).withMinute(mi).toInstant(utc).toEpochMilli()

    private fun toDelete(copies: List<Long>): List<Long> = BackupRetention.toDelete(copies, { it }, now, utc)

    @Test
    fun nothing_to_delete_with_ten_or_fewer() {
        assertTrue(toDelete(emptyList()).isEmpty())
        assertTrue(toDelete(List(10) { at(0, 11, it) }).isEmpty())
    }

    @Test
    fun keeps_the_ten_newest_of_today() {
        val copies = List(15) { at(0, 10, it) }            // 10:00 … 10:14
        assertEquals(copies.take(5), toDelete(copies.shuffled()).sorted())   // las 5 más viejas
    }

    @Test
    fun also_keeps_the_newest_of_each_of_the_seven_previous_days() {
        val ofToday = List(12) { at(0, 9, it) }
        // Tres copias (8:00, 9:00, 10:00) en cada uno de los 9 días anteriores
        val previous = (1..9).flatMap { back -> listOf(8, 9, 10).map { h -> at(back, h, 0) } }
        val all = ofToday + previous
        val deleted = toDelete(all)
        val kept = all - deleted.toSet()

        val expected = ofToday.takeLast(10) + (1..7).map { back -> at(back, 10, 0) }
        assertEquals(expected.sorted(), kept.sorted())
        assertEquals(all.size - expected.size, deleted.size)   // 2 de hoy + 2 × 7 días + 3 × 2 días más viejos
    }

    @Test
    fun old_copies_stay_while_they_are_among_the_ten_newest() {
        val old = List(3) { at(30, 8, it) }   // hace un mes
        assertTrue(toDelete(old).isEmpty())
    }

    @Test
    fun copies_older_than_seven_days_go_once_there_are_ten_newer() {
        val recent = List(10) { at(0, 8, it) }
        val old = listOf(at(8, 8, 0))
        assertEquals(old, toDelete(recent + old))
    }
}
