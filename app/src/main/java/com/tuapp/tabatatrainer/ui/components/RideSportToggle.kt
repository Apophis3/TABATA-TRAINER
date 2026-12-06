package com.tuapp.tabatatrainer.ui.components

import androidx.lifecycle.ViewModel
import com.tuapp.tabatatrainer.util.RideSportSettings
import com.tuapp.tabatatrainer.util.sport.RideSportMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Lee y guarda el ajuste «Deporte» (spec 011, RF-1.2). Solo preferencias: no toca servicios.
 * Lo pinta `RideSettingsRow` (RF-1.7): Auto → A pie → Bici.
 */
@HiltViewModel
class RideSportToggleViewModel @Inject constructor(private val settings: RideSportSettings) : ViewModel() {
    val mode: StateFlow<RideSportMode> = settings.mode
    fun cycle() = settings.setMode(settings.current().next())

    /** Selector segmentado de Ajustes (spec 012, R5). */
    fun setMode(value: RideSportMode) = settings.setMode(value)
}
