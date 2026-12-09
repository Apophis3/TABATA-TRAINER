package com.tuapp.tabatatrainer.ui.steps

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.data.steps.DailyStepsRepository
import com.tuapp.tabatatrainer.data.steps.DailyStepsSettings
import com.tuapp.tabatatrainer.data.steps.DailyStepsSnapshot
import com.tuapp.tabatatrainer.data.steps.PedometerSettings
import com.tuapp.tabatatrainer.service.PedometerService
import com.tuapp.tabatatrainer.widget.DailyStepsWidget
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Spec 020, plan §5 y §6 (spec 021, plan §3–§4): pasos de hoy para la franja de Inicio y la sección de Ajustes */
@HiltViewModel
class DailyStepsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DailyStepsRepository,
    private val pedometer: PedometerSettings,
    private val settings: DailyStepsSettings,
) : ViewModel() {

    private val _snapshot = MutableStateFlow<DailyStepsSnapshot?>(null)
    val snapshot: StateFlow<DailyStepsSnapshot?> = _snapshot.asStateFlow()

    val goal: StateFlow<Int> = settings.goal

    /** Interruptor «Contar pasos todo el día» (P3) */
    val pedometerEnabled: StateFlow<Boolean> = pedometer.enabled

    /** Spec 023 (P7): interruptor «Contar la bici sin abrir sesión» */
    val bikeEnabled: StateFlow<Boolean> = pedometer.bikeEnabled

    private val _widgetsPlaced = MutableStateFlow(0)
    val widgetsPlaced: StateFlow<Int> = _widgetsPlaced.asStateFlow()

    /** Relee los pasos de hoy y actualiza el widget */
    fun reload() {
        viewModelScope.launch {
            val snap = withContext(Dispatchers.IO) { repository.today() }
            _snapshot.value = snap
            _widgetsPlaced.value = DailyStepsWidget.placedCount(context)
            DailyStepsWidget.refresh(context)
        }
    }

    fun setGoal(goal: Int): Boolean {
        val ok = settings.setGoal(goal)
        if (ok) reload()
        return ok
    }

    /** Enciende o apaga el podómetro (al encenderlo, el permiso de actividad física ya se ha pedido en la pantalla) */
    fun setPedometerEnabled(on: Boolean) {
        pedometer.setEnabled(on)
        if (on) PedometerService.startIfAllowed(context, "interruptor encendido") else PedometerService.stop(context)
        reload()
    }

    /**
     * Spec 023 (P7): el servicio del podómetro ve el cambio y enciende o apaga la escucha. Al encenderla se vuelve a
     * pedir el arranque para que tome el permiso de Bluetooth recién dado y el tipo `connectedDevice`.
     */
    fun setBikeEnabled(on: Boolean) {
        pedometer.setBikeEnabled(on)
        if (on) PedometerService.startIfAllowed(context, "bici sin sesión encendida")
    }

    fun requestPinWidget(): Boolean = DailyStepsWidget.requestPin(context)
}
