package com.tuapp.tabatatrainer.util.profile

/**
 * Perfil del usuario (spec 012, R1). Todos los campos son opcionales: null = sin poner. Se guarda en
 * SharedPreferences `profile` con [ProfileSettings] (D6), sin Room.
 */
data class UserProfile(
    val weightKg: Float? = null,
    val heightCm: Int? = null,
    val birthMonth: Int? = null,
    val birthYear: Int? = null,
    val hrMax: Int? = null,
    val hrR3Plus: Int? = null,
    val hrRest: Int? = null,
) {
    /**
     * Edad en años cumplidos en el mes [month] (1–12) del año [year] (RF-1.3). Sin día de nacimiento, el mes del
     * cumpleaños cuenta como cumplido. Sin mes, se toma solo el año. Null sin año o si sale negativa.
     */
    fun ageAt(month: Int, year: Int): Int? {
        val by = birthYear ?: return null
        val bm = birthMonth
        val age = year - by - if (bm != null && month < bm) 1 else 0
        return age.takeIf { it >= 0 }
    }
}
