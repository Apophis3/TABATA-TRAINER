package com.tuapp.tabatatrainer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.data.local.SessionDao
import com.tuapp.tabatatrainer.util.profile.HighestRecordedHr
import com.tuapp.tabatatrainer.util.profile.HrMaxSuggestions
import com.tuapp.tabatatrainer.util.profile.ProfileSettings
import com.tuapp.tabatatrainer.util.profile.UserProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

/**
 * Pantalla Ajustes (spec 012, R1–R3): perfil y sugerencias de FC máx. Solo preferencias y una lectura de Room; no
 * toca servicios. Los ajustes de Ruta Libre los lleva `RideSettingsPanel` con sus propios ViewModels.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val profileSettings: ProfileSettings,
    private val sessionDao: SessionDao,
) : ViewModel() {

    val profile: StateFlow<UserProfile> = profileSettings.profile

    private val _highestRecorded = MutableStateFlow<HighestRecordedHr?>(null)
    /** «La más alta grabada» (RF-2.3); null mientras se lee o si no hay sesiones con pulso. */
    val highestRecorded: StateFlow<HighestRecordedHr?> = _highestRecorded.asStateFlow()

    private val now = Calendar.getInstance()
    val currentMonth: Int = now.get(Calendar.MONTH) + 1
    val currentYear: Int = now.get(Calendar.YEAR)

    init {
        viewModelScope.launch {
            val row = runCatching { sessionDao.getHighestRecordedHeartRate(HrMaxSuggestions.PLAUSIBLE_MAX_BPM) }
                .getOrNull()
            _highestRecorded.value = HrMaxSuggestions.highestRecorded(row?.bpm, row?.startTimeMs)
        }
    }

    fun setWeightKg(kg: Float?) = profileSettings.setWeightKg(kg)
    fun setHeightCm(cm: Int?) = profileSettings.setHeightCm(cm)
    fun setBirth(month: Int?, year: Int?) = profileSettings.setBirth(month, year)
    fun setHrMax(bpm: Int?) = profileSettings.setHrMax(bpm)
    fun setHrR3Plus(bpm: Int?) = profileSettings.setHrR3Plus(bpm)
    fun setHrRest(bpm: Int?) = profileSettings.setHrRest(bpm)
}
