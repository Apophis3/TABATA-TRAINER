package com.tuapp.tabatatrainer.ui.components

import androidx.lifecycle.ViewModel
import com.tuapp.tabatatrainer.util.ActivityLapSettings
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Lee y guarda el ajuste «Vueltas por actividad» (spec 010, RF-6.1). Solo preferencias: no toca servicios.
 * Lo pinta `RideSettingsRow` (spec 011, RF-1.7): Apagado → Suave → Normal → Nerviosa.
 */
@HiltViewModel
class ActivityLapToggleViewModel @Inject constructor(private val settings: ActivityLapSettings) : ViewModel() {
    val mode: StateFlow<ActivityLapMode> = settings.mode
    fun cycle() = settings.setMode(settings.current().next())
}
