package com.tuapp.tabatatrainer.ui.components

import androidx.lifecycle.ViewModel
import com.tuapp.tabatatrainer.util.ActivityLapSettings
import com.tuapp.tabatatrainer.util.HeartRateSettings
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.FootLapCriterion
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Lee y guarda el ajuste «Vueltas por actividad» (spec 010, RF-6.1), el de a pie y el de bici (spec 011, RF-7.1).
 * Spec 013: también el criterio a pie y la FC de R3+ (zonas).
 * Solo preferencias: no toca servicios. Lo pinta `RideSettingsRow`, que abre `ActivityLapDialog` (RF-7.5, D16).
 */
@HiltViewModel
class ActivityLapToggleViewModel @Inject constructor(
    private val settings: ActivityLapSettings,
    private val heartRate: HeartRateSettings
) : ViewModel() {
    val mode: StateFlow<ActivityLapMode> = settings.mode
    val bikeMode: StateFlow<BikeLapMode> = settings.bikeMode
    val bikeSensitivity: StateFlow<GaitSensitivity> = settings.bikeSensitivity

    // Spec 013: criterio a pie y FC de R3+ (para Zonas)
    val footCriterion: StateFlow<FootLapCriterion> = settings.footCriterion
    val r3PlusHr: StateFlow<Int?> = heartRate.r3PlusHr

    fun setFootCriterion(value: FootLapCriterion) = settings.setFootCriterion(value)
    fun setR3PlusHr(value: Int?) = heartRate.setR3PlusHr(value)

    fun setMode(value: ActivityLapMode) = settings.setMode(value)
    fun setBikeMode(value: BikeLapMode) = settings.setBikeMode(value)
    fun setBikeSensitivity(value: GaitSensitivity) = settings.setBikeSensitivity(value)
}
