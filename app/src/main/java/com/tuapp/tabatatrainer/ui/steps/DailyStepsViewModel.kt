package com.tuapp.tabatatrainer.ui.steps

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.data.steps.DailyStepsRepository
import com.tuapp.tabatatrainer.data.steps.DailyStepsSettings
import com.tuapp.tabatatrainer.data.steps.DailyStepsSnapshot
import com.tuapp.tabatatrainer.data.steps.HealthConnectSteps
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

/** Spec 020, plan §5 y §6: pasos de hoy para la franja de Inicio y la sección de Ajustes */
@HiltViewModel
class DailyStepsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: DailyStepsRepository,
    private val healthConnect: HealthConnectSteps,
    private val settings: DailyStepsSettings,
) : ViewModel() {

    private val _snapshot = MutableStateFlow<DailyStepsSnapshot?>(null)
    val snapshot: StateFlow<DailyStepsSnapshot?> = _snapshot.asStateFlow()

    val goal: StateFlow<Int> = settings.goal

    private val _backgroundAllowed = MutableStateFlow(false)
    val backgroundAllowed: StateFlow<Boolean> = _backgroundAllowed.asStateFlow()

    private val _widgetsPlaced = MutableStateFlow(0)
    val widgetsPlaced: StateFlow<Int> = _widgetsPlaced.asStateFlow()

    /** Relee los pasos de hoy (con la app delante Health Connect sí deja leer) y actualiza el widget */
    fun reload() {
        viewModelScope.launch {
            val (snap, background) = withContext(Dispatchers.IO) {
                repository.today() to healthConnect.hasBackgroundPermission()
            }
            _snapshot.value = snap
            _backgroundAllowed.value = background
            _widgetsPlaced.value = DailyStepsWidget.placedCount(context)
            DailyStepsWidget.refresh(context)
        }
    }

    fun setGoal(goal: Int): Boolean {
        val ok = settings.setGoal(goal)
        if (ok) reload()
        return ok
    }

    fun requestPinWidget(): Boolean = DailyStepsWidget.requestPin(context)
}
