package com.tuapp.tabatatrainer.util

import android.content.Context
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ajuste «Vueltas por actividad» (spec 010, RF-6.1). Apagado por defecto. Preferencias propias (`activity_laps`),
 * sin tocar Room, igual que `RawLogSettings`. Solo se mira al Iniciar la ruta: cambiarlo a mitad no la afecta.
 */
@Singleton
class ActivityLapSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(ActivityLapMode.fromName(prefs.getString(KEY_MODE, null)))
    val mode: StateFlow<ActivityLapMode> = _mode.asStateFlow()

    fun current(): ActivityLapMode = _mode.value

    fun setMode(value: ActivityLapMode) {
        prefs.edit().putString(KEY_MODE, value.name).apply()
        _mode.value = value
    }

    private companion object {
        const val PREFS = "activity_laps"
        const val KEY_MODE = "mode"
    }
}
