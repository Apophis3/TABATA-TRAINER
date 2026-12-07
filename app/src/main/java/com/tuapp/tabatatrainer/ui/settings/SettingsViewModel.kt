package com.tuapp.tabatatrainer.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.data.backup.BackupManager
import com.tuapp.tabatatrainer.data.backup.BackupStatus
import com.tuapp.tabatatrainer.data.backup.BackupStatusText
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
 * Spec 017 (T-03 y T-04): estado de las copias, «Hacer copia ahora» e «Importar copia…».
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val profileSettings: ProfileSettings,
    private val sessionDao: SessionDao,
    private val backupManager: BackupManager,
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

    // ---------- Copias de seguridad (spec 017, RF-3) ----------

    val backupStatus: StateFlow<BackupStatus> = backupManager.status

    private val _backupRunning = MutableStateFlow(false)
    val backupRunning: StateFlow<Boolean> = _backupRunning.asStateFlow()

    private val _backupMessage = MutableStateFlow<String?>(null)
    /** Resultado del último «Hacer copia ahora» en esta pantalla */
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    fun backupNow() {
        if (_backupRunning.value) return
        _backupRunning.value = true
        _backupMessage.value = null
        viewModelScope.launch {
            try {
                _backupMessage.value = BackupStatusText.result(backupManager.backupNow("botón de Ajustes"))
            } finally {
                _backupRunning.value = false
            }
        }
    }

    private val _importRunning = MutableStateFlow(false)
    val importRunning: StateFlow<Boolean> = _importRunning.asStateFlow()

    private val _importMessage = MutableStateFlow<String?>(null)
    /** Resultado del último «Importar copia…» en esta pantalla */
    val importMessage: StateFlow<String?> = _importMessage.asStateFlow()

    /** Spec 017, D5 / RF-4: [uri] = el archivo elegido en el selector del sistema */
    fun importFrom(uri: Uri) {
        if (_importRunning.value) return
        _importRunning.value = true
        _importMessage.value = null
        viewModelScope.launch {
            try {
                _importMessage.value = BackupStatusText.importResult(backupManager.importFrom(uri))
            } finally {
                _importRunning.value = false
            }
        }
    }
}
