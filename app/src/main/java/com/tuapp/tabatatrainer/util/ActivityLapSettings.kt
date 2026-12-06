package com.tuapp.tabatatrainer.util

import android.content.Context
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import com.tuapp.tabatatrainer.util.laps.AutoLapDistance
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.LapCriterion
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ajuste «Vueltas por actividad» (spec 010, RF-6.1). Preferencias propias (`activity_laps`), sin tocar Room, igual
 * que `RawLogSettings`. Se lee al Iniciar la ruta y, con la ruta en marcha, el servicio escucha sus `StateFlow` y aplica
 * los cambios en el tic siguiente (spec 012, R6, T-04).
 *
 * Spec 012, RF-5.2 / RF-5.3 (T-02b): un solo criterio ([LapCriterion], Auto por defecto desde la T-02d) y una sola sensibilidad
 * (Normal por defecto) para a pie y bici, en las claves `criterion` y `sensitivity`. Si aún no existen, salen de las
 * claves viejas de las specs 010 / 011 (`mode`, `bike_mode`, `bike_sensitivity`), que se quedan sin usar.
 *
 * Spec 012, RF-5.4 (T-04b): vuelta automática por distancia, una a pie y otra en bici ([AutoLapDistance]; claves
 * `foot_auto_lap` y `bike_auto_lap`; si faltan, 1 km, lo de siempre).
 */
@Singleton
class ActivityLapSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val initial: LapCriterion.Migrated = run {
        val migrated = LapCriterion.migrate(
            ActivityLapMode.fromName(prefs.getString(KEY_OLD_FOOT_MODE, null)),
            BikeLapMode.fromName(prefs.getString(KEY_OLD_BIKE_MODE, null)),
            sensitivityOf(prefs.getString(KEY_OLD_BIKE_SENSITIVITY, null)) ?: GaitSensitivity.NORMAL,
            oldBikeZones = prefs.getString(KEY_OLD_BIKE_MODE, null) == OLD_ZONES,
            oldFootZones = prefs.getString(KEY_OLD_FOOT_CRITERION, null) == OLD_ZONES
        )
        LapCriterion.Migrated(
            LapCriterion.fromName(prefs.getString(KEY_CRITERION, null)) ?: migrated.criterion,
            sensitivityOf(prefs.getString(KEY_SENSITIVITY, null)) ?: migrated.sensitivity
        )
    }

    private val _criterion = MutableStateFlow(initial.criterion)
    val criterion: StateFlow<LapCriterion> = _criterion.asStateFlow()

    private val _sensitivity = MutableStateFlow(initial.sensitivity)
    val sensitivity: StateFlow<GaitSensitivity> = _sensitivity.asStateFlow()

    fun currentCriterion(): LapCriterion = _criterion.value
    fun currentSensitivity(): GaitSensitivity = _sensitivity.value

    fun setCriterion(value: LapCriterion) {
        prefs.edit().putString(KEY_CRITERION, value.name).apply()
        _criterion.value = value
    }

    fun setSensitivity(value: GaitSensitivity) {
        prefs.edit().putString(KEY_SENSITIVITY, value.name).apply()
        _sensitivity.value = value
    }

    private val _footAutoLap = MutableStateFlow(autoLapOf(KEY_FOOT_AUTO_LAP))
    val footAutoLap: StateFlow<AutoLapDistance> = _footAutoLap.asStateFlow()

    private val _bikeAutoLap = MutableStateFlow(autoLapOf(KEY_BIKE_AUTO_LAP))
    val bikeAutoLap: StateFlow<AutoLapDistance> = _bikeAutoLap.asStateFlow()

    fun currentFootAutoLap(): AutoLapDistance = _footAutoLap.value
    fun currentBikeAutoLap(): AutoLapDistance = _bikeAutoLap.value

    fun setFootAutoLap(value: AutoLapDistance) {
        prefs.edit().putString(KEY_FOOT_AUTO_LAP, value.name).apply()
        _footAutoLap.value = value
    }

    fun setBikeAutoLap(value: AutoLapDistance) {
        prefs.edit().putString(KEY_BIKE_AUTO_LAP, value.name).apply()
        _bikeAutoLap.value = value
    }

    private fun autoLapOf(key: String): AutoLapDistance =
        AutoLapDistance.fromName(prefs.getString(key, null)) ?: AutoLapDistance.DEFAULT

    private companion object {
        const val PREFS = "activity_laps"
        const val KEY_CRITERION = "criterion"
        const val KEY_SENSITIVITY = "sensitivity"
        const val KEY_FOOT_AUTO_LAP = "foot_auto_lap"
        const val KEY_BIKE_AUTO_LAP = "bike_auto_lap"
        const val KEY_OLD_FOOT_MODE = "mode"
        const val KEY_OLD_BIKE_MODE = "bike_mode"
        const val KEY_OLD_BIKE_SENSITIVITY = "bike_sensitivity"
        /** Spec 013 (2026-12-04): criterio a pie Andar-correr / Zonas; con Zonas migra a Pulso */
        const val KEY_OLD_FOOT_CRITERION = "foot_criterion"
        const val OLD_ZONES = "ZONES"

        /** Valor guardado desconocido o ausente → null */
        fun sensitivityOf(raw: String?): GaitSensitivity? = GaitSensitivity.values().firstOrNull { it.name == raw }
    }
}
