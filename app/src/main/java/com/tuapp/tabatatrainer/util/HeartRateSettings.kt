package com.tuapp.tabatatrainer.util

import android.content.Context
import com.tuapp.tabatatrainer.util.laps.HrZones
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * FC de R3+ del usuario (spec 013, RF-1.1, RF-1.4): preferencias propias (`heart_rate`), sin tocar Room, como
 * `ActivityLapSettings`. Sin valor por defecto (null): sin ella el criterio Zonas queda apagado (RF-3.3).
 * La ruta la lee solo al Iniciar.
 */
@Singleton
class HeartRateSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _r3PlusHr = MutableStateFlow(prefs.getInt(KEY_R3_PLUS_HR, 0).takeIf { HrZones.isValid(it) })
    val r3PlusHr: StateFlow<Int?> = _r3PlusHr.asStateFlow()

    /** Las zonas con la FC de R3+ guardada; null si no hay */
    fun currentZones(): HrZones? = _r3PlusHr.value?.let { HrZones(it) }

    /** Solo guarda valores válidos (120–230); null la borra */
    fun setR3PlusHr(value: Int?) {
        if (value == null) {
            prefs.edit().remove(KEY_R3_PLUS_HR).apply()
            _r3PlusHr.value = null
        } else if (HrZones.isValid(value)) {
            prefs.edit().putInt(KEY_R3_PLUS_HR, value).apply()
            _r3PlusHr.value = value
        }
    }

    private companion object {
        const val PREFS = "heart_rate"
        const val KEY_R3_PLUS_HR = "r3_plus_hr"
    }
}
