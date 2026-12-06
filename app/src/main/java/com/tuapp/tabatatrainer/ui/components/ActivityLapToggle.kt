package com.tuapp.tabatatrainer.ui.components

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.util.ActivityLapSettings
import com.tuapp.tabatatrainer.util.laps.AutoLapDistance
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.LapCriterion
import com.tuapp.tabatatrainer.util.laps.PulseZones
import com.tuapp.tabatatrainer.util.profile.ProfileSettings
import com.tuapp.tabatatrainer.util.profile.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import javax.inject.Inject

/**
 * Lee y guarda el ajuste «Vueltas» (spec 012, RF-5.2): un criterio y una sensibilidad para a pie y bici; y la
 * «Vuelta automática» por distancia, una a pie y otra en bici (RF-5.4).
 * [zones]: las zonas del Perfil para el criterio Pulso (spec 013); null = sin FC máx ni fecha de nacimiento.
 * Solo preferencias: no toca servicios. Lo pintan `RideSettingsRow` (con `ActivityLapDialog`) y `RideSettingsPanel`.
 */
@HiltViewModel
class ActivityLapToggleViewModel @Inject constructor(
    private val settings: ActivityLapSettings,
    profileSettings: ProfileSettings
) : ViewModel() {
    val criterion: StateFlow<LapCriterion> = settings.criterion
    val sensitivity: StateFlow<GaitSensitivity> = settings.sensitivity
    val footAutoLap: StateFlow<AutoLapDistance> = settings.footAutoLap
    val bikeAutoLap: StateFlow<AutoLapDistance> = settings.bikeAutoLap

    val zones: StateFlow<PulseZones?> = profileSettings.profile
        .map(::zonesOf)
        .stateIn(viewModelScope, SharingStarted.Eagerly, zonesOf(profileSettings.current()))

    fun setCriterion(value: LapCriterion) = settings.setCriterion(value)
    fun setSensitivity(value: GaitSensitivity) = settings.setSensitivity(value)
    fun setFootAutoLap(value: AutoLapDistance) = settings.setFootAutoLap(value)
    fun setBikeAutoLap(value: AutoLapDistance) = settings.setBikeAutoLap(value)

    private fun zonesOf(profile: UserProfile): PulseZones? {
        val now = Calendar.getInstance()
        return PulseZones.of(profile, now.get(Calendar.MONTH) + 1, now.get(Calendar.YEAR))
    }
}
