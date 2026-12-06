package com.tuapp.tabatatrainer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.util.laps.ActivityLapChip
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ajustes de Ruta Libre antes de Iniciar en una sola fila (spec 011, RF-1.7): Registro bruto (spec 008, R1),
 * Vueltas por actividad (spec 010, RF-6.1) y Deporte (spec 011, RF-1.2). Tres pastillas del mismo ancho con icono,
 * nombre corto y valor. Solo preferencias: se aplican al Iniciar la ruta.
 * «Vueltas» abre la ventana «Vueltas por actividad» con lo del deporte elegido (spec 011, RF-7.5, D16).
 */
@Composable
fun RideSettingsRow(modifier: Modifier = Modifier, spacing: Dp = 6.dp) {
    val rawVm = hiltViewModel<RawLogToggleViewModel>()
    val lapsVm = hiltViewModel<ActivityLapToggleViewModel>()
    val sportVm = hiltViewModel<RideSportToggleViewModel>()
    val rawOn by rawVm.enabled.collectAsState()
    val lapsMode by lapsVm.mode.collectAsState()
    val bikeLapMode by lapsVm.bikeMode.collectAsState()
    val bikeSensitivity by lapsVm.bikeSensitivity.collectAsState()
    val footCriterion by lapsVm.footCriterion.collectAsState()
    val r3PlusHr by lapsVm.r3PlusHr.collectAsState()
    val sportMode by sportVm.mode.collectAsState()
    var lapsDialog by rememberSaveable { mutableStateOf(false) }

    if (lapsDialog) {
        ActivityLapDialog(
            sportMode = sportMode,
            footMode = lapsMode,
            bikeMode = bikeLapMode,
            bikeSensitivity = bikeSensitivity,
            footCriterion = footCriterion,
            r3PlusHr = r3PlusHr,
            onFootMode = lapsVm::setMode,
            onFootCriterion = lapsVm::setFootCriterion,
            onR3PlusHr = lapsVm::setR3PlusHr,
            onBikeMode = lapsVm::setBikeMode,
            onBikeSensitivity = lapsVm::setBikeSensitivity,
            onDismiss = { lapsDialog = false }
        )
    }

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
        SettingChip(
            icon = {
                Icon(
                    Icons.Default.Storage,
                    contentDescription = null,
                    tint = if (rawOn) TabataColors.Connected else Color.Gray,
                    modifier = Modifier.size(16.dp)
                )
            },
            caption = "Registro",
            value = if (rawOn) "Sí" else "No",
            on = rawOn,
            onClick = { rawVm.setEnabled(!rawOn) },
            modifier = Modifier.weight(1f)
        )
        SettingChip(
            icon = { EmojiIcon("🏃") },
            caption = "Vueltas",
            value = ActivityLapChip.value(sportMode, lapsMode, bikeLapMode, footCriterion),
            on = ActivityLapChip.isOn(sportMode, lapsMode, bikeLapMode),
            onClick = { lapsDialog = true },
            modifier = Modifier.weight(1f)
        )
        SettingChip(
            icon = { EmojiIcon(sportIcon(sportMode)) },
            caption = "Deporte",
            value = sportMode.label,
            on = true,
            onClick = sportVm::cycle,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Una pastilla: icono a la izquierda, nombre corto arriba y valor en negrita debajo */
@Composable
private fun SettingChip(
    icon: @Composable () -> Unit,
    caption: String,
    value: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.Black.copy(alpha = 0.3f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icon()
            Column {
                Text(
                    caption,
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    value,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (on) TabataColors.Connected else Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmojiIcon(text: String) {
    Text(text, fontSize = 14.sp, color = Color.White)
}

private fun sportIcon(mode: RideSportMode): String = when (mode) {
    RideSportMode.AUTO -> "🔄"
    RideSportMode.FOOT -> "🚶"
    RideSportMode.BIKE -> "🚴"
}
