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
import com.tuapp.tabatatrainer.util.ActivityLapSettings
import com.tuapp.tabatatrainer.util.laps.ActivityLapMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Lee y guarda el ajuste «Vueltas por actividad» (spec 010, RF-6.1). Solo preferencias: no toca servicios. */
@HiltViewModel
class ActivityLapToggleViewModel @Inject constructor(private val settings: ActivityLapSettings) : ViewModel() {
    val mode: StateFlow<ActivityLapMode> = settings.mode
    fun cycle() = settings.setMode(settings.current().next())
}

/**
 * Pastilla «Vueltas por actividad» (spec 010, RF-6.1; `plan.md` §5.4) junto a `RawLogToggle` en Ruta Libre, solo
 * antes de Iniciar. Al tocarla pasa por Apagado → Suave → Normal → Nerviosa. Se aplica al Iniciar la ruta.
 * Solo existe la versión pastilla (la de `RawLogToggle(compact = true)`).
 */
@Composable
fun ActivityLapToggle(modifier: Modifier = Modifier) {
    val vm = hiltViewModel<ActivityLapToggleViewModel>()
    val mode by vm.mode.collectAsState()
    val on = mode != ActivityLapMode.OFF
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
            Text("🏃", fontSize = 13.sp, color = if (on) Color.White else Color.White.copy(alpha = 0.6f))
            Text(
                "Vueltas por actividad",
                fontSize = 13.sp,
                color = if (on) Color.White else Color.White.copy(alpha = 0.6f)
            )
            Text(
                mode.label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (on) TabataColors.Connected else Color.Gray
            )
        }
    }
}
