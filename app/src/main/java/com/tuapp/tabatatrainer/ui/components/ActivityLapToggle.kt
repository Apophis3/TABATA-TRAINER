package com.tuapp.tabatatrainer.ui.components

import androidx.lifecycle.ViewModel
import com.tuapp.tabatatrainer.util.ActivityLapSettings
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.LapCriterion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Lee y guarda el ajuste «Vueltas» (spec 012, RF-5.2): un criterio y una sensibilidad para a pie y bici.
 * Solo preferencias: no toca servicios. Lo pintan `RideSettingsRow` (con `ActivityLapDialog`) y `RideSettingsPanel`.
 */
@HiltViewModel
class ActivityLapToggleViewModel @Inject constructor(private val settings: ActivityLapSettings) : ViewModel() {
    val criterion: StateFlow<LapCriterion> = settings.criterion
    val sensitivity: StateFlow<GaitSensitivity> = settings.sensitivity

    fun setCriterion(value: LapCriterion) = settings.setCriterion(value)
    fun setSensitivity(value: GaitSensitivity) = settings.setSensitivity(value)
}
