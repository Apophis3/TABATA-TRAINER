package com.tuapp.tabatatrainer.data.backup

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Qué copias se borran tras cada copia (spec 017, D4 y RF-2; `plan.md` §1). Kotlin puro.
 * Se quedan las [KEEP_LATEST] más nuevas y, además, la más nueva de cada uno de los [KEEP_DAYS] días anteriores a hoy
 * (hora local). El resto, a borrar.
 */
object BackupRetention {

    const val KEEP_LATEST = 10
    const val KEEP_DAYS = 7

    /** [copies] en cualquier orden; [timeOf] da la hora de cada una. Devuelve las que sobran. */
    fun <T> toDelete(
        copies: List<T>,
        timeOf: (T) -> Long,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<T> {
        val newestFirst = copies.sortedByDescending(timeOf)
        val keep = newestFirst.take(KEEP_LATEST).toMutableSet()
        val today = dateOf(nowMs, zone)
        val days = (1..KEEP_DAYS).map { today.minusDays(it.toLong()) }.toSet()
        newestFirst
            .groupBy { dateOf(timeOf(it), zone) }
            .filterKeys { it in days }
            .values
            .forEach { keep += it.first() }   // ya van de más nueva a más vieja
        return newestFirst.filterNot { it in keep }
    }

    private fun dateOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
}
