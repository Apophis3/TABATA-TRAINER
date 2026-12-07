package com.tuapp.tabatatrainer.util.steps

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

/**
 * Spec 020 (plan §2): pasos del día = pasos del móvil + pasos de bici. Kotlin puro (sin Android).
 *
 * - D1: **1 vuelta de pedal = 2 pasos** (en cada vuelta bajan las dos piernas).
 * - Vueltas a partir de las rpm guardadas cada segundo: entre cada lectura y la anterior de la misma sesión,
 *   `rpm / 60 × Δt`, con Δt como mucho [MAX_GAP_MS] (un hueco largo no se rellena con la última rpm).
 */
object DailySteps {
    const val STEPS_PER_REVOLUTION = 2
    const val MAX_GAP_MS = 5_000L
    const val MINUTE_MS = 60_000L
    const val DEFAULT_GOAL = 6_000
    const val MIN_GOAL = 1_000
    const val MAX_GOAL = 100_000

    data class CadenceSample(val sessionId: String, val timestampMs: Long, val rpm: Float?)

    /** Vueltas de pedal de [samples] (pueden venir de varias sesiones y en cualquier orden) */
    fun pedalRevolutions(samples: List<CadenceSample>): Double {
        var revolutions = 0.0
        forEachSegment(samples) { _, r -> revolutions += r }
        return revolutions
    }

    /**
     * Spec 021 (plan §1): vueltas de pedal por minuto (clave = inicio del minuto, ms). Cada tramo va al minuto de la
     * lectura que lo cierra. Solo minutos con vueltas (> 0).
     */
    fun revolutionsByMinute(samples: List<CadenceSample>): Map<Long, Double> {
        val byMinute = HashMap<Long, Double>()
        forEachSegment(samples) { timestampMs, r ->
            if (r > 0.0) byMinute.merge(minuteStart(timestampMs), r, Double::plus)
        }
        return byMinute
    }

    /** Inicio del minuto de [timeMs] */
    fun minuteStart(timeMs: Long): Long = Math.floorDiv(timeMs, MINUTE_MS) * MINUTE_MS

    /** Recorre los tramos entre lecturas de cada sesión: [action] (hora de la lectura que cierra el tramo, vueltas) */
    private inline fun forEachSegment(samples: List<CadenceSample>, action: (Long, Double) -> Unit) {
        samples.groupBy { it.sessionId }.values.forEach { session ->
            val sorted = session.sortedBy { it.timestampMs }
            for (i in 1 until sorted.size) {
                val rpm = sorted[i].rpm ?: continue
                if (rpm <= 0f) continue
                val dtMs = (sorted[i].timestampMs - sorted[i - 1].timestampMs).coerceIn(0L, MAX_GAP_MS)
                action(sorted[i].timestampMs, rpm / 60.0 * dtMs / 1000.0)
            }
        }
    }

    fun bikeSteps(revolutions: Double): Long = (revolutions * STEPS_PER_REVOLUTION).roundToLong()

    fun total(phoneSteps: Long?, bikeSteps: Long): Long = (phoneSteps ?: 0L) + bikeSteps

    /** Medianoche local del día de [nowMs] */
    fun startOfDay(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    /** Parte de la meta cumplida, de 0 a 1 */
    fun progress(total: Long, goal: Int): Float =
        if (goal <= 0) 0f else (total.toFloat() / goal).coerceIn(0f, 1f)

    fun isValidGoal(goal: Int): Boolean = goal in MIN_GOAL..MAX_GOAL

    /** «10.200»: punto de miles, como Samsung Health en español */
    fun format(n: Long): String {
        val digits = kotlin.math.abs(n).toString()
        val grouped = digits.reversed().chunked(3).joinToString(".").reversed()
        return if (n < 0) "-$grouped" else grouped
    }
}
