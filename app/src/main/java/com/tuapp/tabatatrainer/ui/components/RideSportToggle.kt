package com.tuapp.tabatatrainer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.util.RideSportSettings
import com.tuapp.tabatatrainer.util.sport.RideSportMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Lee y guarda el ajuste «Deporte» (spec 011, RF-1.2). Solo preferencias: no toca servicios. */
@HiltViewModel
class RideSportToggleViewModel @Inject constructor(private val settings: RideSportSettings) : ViewModel() {
    val mode: StateFlow<RideSportMode> = settings.mode
    fun cycle() = settings.setMode(settings.current().next())
}

/**
 * Pastilla «Deporte» (spec 011, RF-1.2; `plan.md` §3) debajo de `ActivityLapToggle` en Ruta Libre, solo antes de
 * Iniciar. Al tocarla pasa por Auto → A pie → Bici. Se aplica al Iniciar la ruta.
 */
@Composable
fun RideSportToggle(modifier: Modifier = Modifier) {
    val vm = hiltViewModel<RideSportToggleViewModel>()
    val mode by vm.mode.collectAsState()
    Surface(
        color = Color.Black.copy(alpha = 0.3f),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.clickable { vm.cycle() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(iconOf(mode), fontSize = 13.sp, color = Color.White)
            Text("Deporte", fontSize = 13.sp, color = Color.White)
            Text(mode.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TabataColors.Connected)
        }
    }
}

private fun iconOf(mode: RideSportMode): String = when (mode) {
    RideSportMode.AUTO -> "🔄"
    RideSportMode.FOOT -> "🚶"
    RideSportMode.BIKE -> "🚴"
}
