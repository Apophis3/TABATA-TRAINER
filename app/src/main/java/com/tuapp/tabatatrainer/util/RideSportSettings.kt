package com.tuapp.tabatatrainer.util

import android.content.Context
import com.tuapp.tabatatrainer.util.sport.RideSportMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ajuste «Deporte» de Ruta Libre (spec 011, RF-1.2): Auto por defecto. Preferencias propias (`ride_sport`), sin tocar
 * Room, igual que `ActivityLapSettings`. Se lee al Iniciar; con la ruta en marcha el servicio escucha [mode] y aplica el
 * cambio en el tic siguiente (spec 012, RF-6.3, T-04).
 */
@Singleton
class RideSportSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(RideSportMode.fromName(prefs.getString(KEY_MODE, null)))
    val mode: StateFlow<RideSportMode> = _mode.asStateFlow()

    fun current(): RideSportMode = _mode.value

    fun setMode(value: RideSportMode) {
        prefs.edit().putString(KEY_MODE, value.name).apply()
        _mode.value = value
    }

    private companion object {
        const val PREFS = "ride_sport"
        const val KEY_MODE = "mode"
    }
}
