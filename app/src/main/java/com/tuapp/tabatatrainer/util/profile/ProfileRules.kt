package com.tuapp.tabatatrainer.util.profile

import kotlin.math.roundToInt

/** Rangos válidos del perfil (spec 012, RF-1.1) y aviso de RF-1.3. Kotlin puro. */
object ProfileRules {
    const val WEIGHT_MIN_KG = 30f
    const val WEIGHT_MAX_KG = 200f
    val HEIGHT_CM = 120..220
    const val BIRTH_YEAR_MIN = 1930
    val HR_MAX = 120..230
    val HR_R3_PLUS = 120..230
    val HR_REST = 30..100

    const val WEIGHT_RANGE_TEXT = "Entre 30 y 200 kg"
    const val HEIGHT_RANGE_TEXT = "Entre 120 y 220 cm"
    const val HR_MAX_RANGE_TEXT = "Entre 120 y 230 lpm"
    const val HR_R3_PLUS_RANGE_TEXT = "Entre 120 y 230 lpm"
    const val HR_REST_RANGE_TEXT = "Entre 30 y 100 lpm"
    const val R3_PLUS_ABOVE_MAX_TEXT = "La FC de R3+ no puede pasar de tu FC máx"

    fun birthRangeText(currentYear: Int) = "Año entre $BIRTH_YEAR_MIN y $currentYear"

    /** Peso con un decimal (RF-1.1): 72,46 → 72,5. */
    fun roundWeight(kg: Float): Float = (kg * 10f).roundToInt() / 10f

    fun isValidWeight(kg: Float): Boolean = roundWeight(kg) in WEIGHT_MIN_KG..WEIGHT_MAX_KG
    fun isValidHeight(cm: Int): Boolean = cm in HEIGHT_CM
    fun isValidHrMax(bpm: Int): Boolean = bpm in HR_MAX
    fun isValidHrR3Plus(bpm: Int): Boolean = bpm in HR_R3_PLUS
    fun isValidHrRest(bpm: Int): Boolean = bpm in HR_REST

    /** Mes (1–12, opcional) y año entre 1930 y el actual, sin pasar del mes actual. */
    fun isValidBirth(month: Int?, year: Int, currentMonth: Int, currentYear: Int): Boolean {
        if (year < BIRTH_YEAR_MIN || year > currentYear) return false
        if (month == null) return true
        if (month !in 1..12) return false
        return year < currentYear || month <= currentMonth
    }

    /** RF-1.3: FC de R3+ mayor que la FC máx (se guarda igual; solo es un aviso). */
    fun r3PlusAboveMax(profile: UserProfile): Boolean {
        val r3 = profile.hrR3Plus ?: return false
        val max = profile.hrMax ?: return false
        return r3 > max
    }
}
