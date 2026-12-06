package com.tuapp.tabatatrainer.util.profile

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Perfil del usuario (spec 012, R1 y D6) en SharedPreferences `profile`, como `RawLogSettings`. Cada setter valida con
 * [ProfileRules], guarda al momento (RF-1.4) y devuelve si guardó. Null = borrar el campo.
 */
@Singleton
class ProfileSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(read())
    val profile: StateFlow<UserProfile> = _profile.asStateFlow()

    fun current(): UserProfile = _profile.value

    fun setWeightKg(kg: Float?): Boolean {
        if (kg != null && !ProfileRules.isValidWeight(kg)) return false
        val value = kg?.let(ProfileRules::roundWeight)
        prefs.edit().apply { if (value == null) remove(KEY_WEIGHT) else putFloat(KEY_WEIGHT, value) }.apply()
        _profile.value = _profile.value.copy(weightKg = value)
        return true
    }

    fun setHeightCm(cm: Int?): Boolean = saveInt(KEY_HEIGHT, cm, ProfileRules::isValidHeight) {
        copy(heightCm = it)
    }

    /** [year] null borra mes y año. [month] null = solo el año. */
    fun setBirth(month: Int?, year: Int?): Boolean {
        if (year == null) {
            prefs.edit().remove(KEY_BIRTH_MONTH).remove(KEY_BIRTH_YEAR).apply()
            _profile.value = _profile.value.copy(birthMonth = null, birthYear = null)
            return true
        }
        val now = Calendar.getInstance()
        val ok = ProfileRules.isValidBirth(month, year, now.get(Calendar.MONTH) + 1, now.get(Calendar.YEAR))
        if (!ok) return false
        prefs.edit().apply {
            putInt(KEY_BIRTH_YEAR, year)
            if (month == null) remove(KEY_BIRTH_MONTH) else putInt(KEY_BIRTH_MONTH, month)
        }.apply()
        _profile.value = _profile.value.copy(birthMonth = month, birthYear = year)
        return true
    }

    fun setHrMax(bpm: Int?): Boolean = saveInt(KEY_HR_MAX, bpm, ProfileRules::isValidHrMax) { copy(hrMax = it) }

    fun setHrR3Plus(bpm: Int?): Boolean = saveInt(KEY_HR_R3_PLUS, bpm, ProfileRules::isValidHrR3Plus) {
        copy(hrR3Plus = it)
    }

    fun setHrRest(bpm: Int?): Boolean = saveInt(KEY_HR_REST, bpm, ProfileRules::isValidHrRest) { copy(hrRest = it) }

    private inline fun saveInt(
        key: String,
        value: Int?,
        isValid: (Int) -> Boolean,
        update: UserProfile.(Int?) -> UserProfile,
    ): Boolean {
        if (value != null && !isValid(value)) return false
        prefs.edit().apply { if (value == null) remove(key) else putInt(key, value) }.apply()
        _profile.value = _profile.value.update(value)
        return true
    }

    private fun read() = UserProfile(
        weightKg = if (prefs.contains(KEY_WEIGHT)) prefs.getFloat(KEY_WEIGHT, 0f) else null,
        heightCm = prefs.intOrNull(KEY_HEIGHT),
        birthMonth = prefs.intOrNull(KEY_BIRTH_MONTH),
        birthYear = prefs.intOrNull(KEY_BIRTH_YEAR),
        hrMax = prefs.intOrNull(KEY_HR_MAX),
        hrR3Plus = prefs.intOrNull(KEY_HR_R3_PLUS),
        hrRest = prefs.intOrNull(KEY_HR_REST),
    )

    private fun SharedPreferences.intOrNull(key: String): Int? = if (contains(key)) getInt(key, 0) else null

    private companion object {
        const val PREFS = "profile"
        const val KEY_WEIGHT = "weight_kg"
        const val KEY_HEIGHT = "height_cm"
        const val KEY_BIRTH_MONTH = "birth_month"
        const val KEY_BIRTH_YEAR = "birth_year"
        const val KEY_HR_MAX = "hr_max"
        const val KEY_HR_R3_PLUS = "hr_r3_plus"
        const val KEY_HR_REST = "hr_rest"
    }
}
