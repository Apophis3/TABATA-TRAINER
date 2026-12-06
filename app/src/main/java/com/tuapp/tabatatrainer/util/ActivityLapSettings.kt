package com.tuapp.tabatatrainer.util

import android.content.Context
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.FootLapCriterion
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ajuste «Vueltas por actividad» (spec 010, RF-6.1). Apagado por defecto. Preferencias propias (`activity_laps`),
 * sin tocar Room, igual que `RawLogSettings`. Solo se mira al Iniciar la ruta: cambiarlo a mitad no la afecta.
 *
 * Spec 011, RF-7.1 (T-09): el de bici va aparte, con su criterio ([BikeLapMode], Apagado por defecto) y su
 * sensibilidad (Normal por defecto), en claves propias de las mismas preferencias.
 */
@Singleton
class ActivityLapSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(ActivityLapMode.fromName(prefs.getString(KEY_MODE, null)))
    val mode: StateFlow<ActivityLapMode> = _mode.asStateFlow()

    private val _bikeMode = MutableStateFlow(BikeLapMode.fromName(prefs.getString(KEY_BIKE_MODE, null)))
    val bikeMode: StateFlow<BikeLapMode> = _bikeMode.asStateFlow()

    private val _bikeSensitivity = MutableStateFlow(sensitivityOf(prefs.getString(KEY_BIKE_SENSITIVITY, null)))
    val bikeSensitivity: StateFlow<GaitSensitivity> = _bikeSensitivity.asStateFlow()

    // Spec 013, RF-3.1: criterio a pie (Andar-correr o Zonas), clave nueva: lo guardado antes sigue igual
    private val _footCriterion = MutableStateFlow(FootLapCriterion.fromName(prefs.getString(KEY_FOOT_CRITERION, null)))
    val footCriterion: StateFlow<FootLapCriterion> = _footCriterion.asStateFlow()

    fun currentFootCriterion(): FootLapCriterion = _footCriterion.value

    fun setFootCriterion(value: FootLapCriterion) {
        prefs.edit().putString(KEY_FOOT_CRITERION, value.name).apply()
        _footCriterion.value = value
    }

    fun current(): ActivityLapMode = _mode.value
    fun currentBikeMode(): BikeLapMode = _bikeMode.value
    fun currentBikeSensitivity(): GaitSensitivity = _bikeSensitivity.value

    fun setMode(value: ActivityLapMode) {
        prefs.edit().putString(KEY_MODE, value.name).apply()
        _mode.value = value
    }

    fun setBikeMode(value: BikeLapMode) {
        prefs.edit().putString(KEY_BIKE_MODE, value.name).apply()
        _bikeMode.value = value
    }

    fun setBikeSensitivity(value: GaitSensitivity) {
        prefs.edit().putString(KEY_BIKE_SENSITIVITY, value.name).apply()
        _bikeSensitivity.value = value
    }

    private companion object {
        const val PREFS = "activity_laps"
        const val KEY_MODE = "mode"
        const val KEY_BIKE_MODE = "bike_mode"
        const val KEY_BIKE_SENSITIVITY = "bike_sensitivity"
        const val KEY_FOOT_CRITERION = "foot_criterion"

        /** Valor guardado desconocido o ausente → Normal */
        fun sensitivityOf(raw: String?): GaitSensitivity =
            GaitSensitivity.values().firstOrNull { it.name == raw } ?: GaitSensitivity.NORMAL
    }
}
