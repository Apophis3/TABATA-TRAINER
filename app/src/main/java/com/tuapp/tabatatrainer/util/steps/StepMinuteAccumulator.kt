package com.tuapp.tabatatrainer.util.steps

/** Pasos dados en un minuto (clave = inicio del minuto, ms) */
data class StepMinute(val minuteStartMs: Long, val steps: Long)

/**
 * Spec 021 (plan §1): convierte las lecturas del contador de pasos del móvil (`TYPE_STEP_COUNTER`, acumulado desde
 * que se encendió) en pasos por minuto. Kotlin puro.
 *
 * - La primera lectura solo fija la base (no suma).
 * - Cada lectura suma la diferencia con la anterior al minuto de la lectura.
 * - Si el móvil se ha reiniciado (cambia [Base.bootCount] o el contador baja), el contador empezó de 0: la lectura
 *   entera son pasos nuevos.
 *
 * [base] se guarda fuera (SharedPreferences) para seguir tras un cierre del proceso.
 */
class StepMinuteAccumulator(base: Base? = null) {

    /** Última lectura: valor del contador y número de arranque del móvil (`Settings.Global.BOOT_COUNT`) */
    data class Base(val counter: Long, val bootCount: Int)

    var base: Base? = base
        private set

    /** Pasos nuevos de esta lectura y su minuto; null si no hay (primera lectura o sin cambio) */
    fun onReading(counter: Long, timeMs: Long, bootCount: Int): StepMinute? {
        val previous = base
        base = Base(counter, bootCount)
        if (previous == null || counter < 0) return null
        val rebooted = bootCount != previous.bootCount || counter < previous.counter
        val steps = if (rebooted) counter else counter - previous.counter
        return if (steps > 0) StepMinute(DailySteps.minuteStart(timeMs), steps) else null
    }
}
