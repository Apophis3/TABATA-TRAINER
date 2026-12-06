package com.tuapp.tabatatrainer.util.profile

import kotlin.math.roundToInt

/** La más alta grabada (RF-2.3): pulso y fecha de inicio de su sesión. Solo informativa. */
data class HighestRecordedHr(val bpm: Int, val dateMs: Long)

/** Sugerencias de FC máx para orientar (spec 012, RF-2.3). No se aplican solas. */
object HrMaxSuggestions {
    /** Tope para descartar picos imposibles de la banda al buscar la más alta grabada. */
    const val PLAUSIBLE_MAX_BPM = 250

    /** Fórmula de Tanaka: 208 − 0,7 × edad, redondeada. Null con una edad fuera de 5–110 años. */
    fun byAge(age: Int): Int? =
        if (age in 5..110) (208 - 0.7 * age).roundToInt() else null

    /** La más alta grabada, o null si no hay sesiones con pulso (su línea no sale). */
    fun highestRecorded(bpm: Int?, dateMs: Long?): HighestRecordedHr? {
        if (bpm == null || dateMs == null || bpm <= 0 || bpm > PLAUSIBLE_MAX_BPM) return null
        return HighestRecordedHr(bpm, dateMs)
    }
}
