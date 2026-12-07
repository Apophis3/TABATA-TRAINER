package com.tuapp.tabatatrainer.ui.steps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tuapp.tabatatrainer.data.steps.DailyStepsSnapshot
import com.tuapp.tabatatrainer.util.steps.DailySteps

internal val StepsGreen = Color(0xFF3FC060)
private val StepsTrack = Color(0xFF3A3B3E)
private val StripBackground = Color(0xFF252525)
private val StripTextSecondary = Color(0xFFAAAAAA)

/**
 * Spec 020, plan §6: franja «Pasos hoy» de Inicio: total y, uno sobre otro, caminando (móvil) y bici; sin la meta
 * (pedido del usuario, 2026-12-07). Se recarga cada vez que se vuelve a
 * la pantalla. Toque = Ajustes (sección «Pasos del día»).
 */
@Composable
fun DailyStepsStrip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val vm = hiltViewModel<DailyStepsViewModel>()
    val snapshot by vm.snapshot.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StripBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StepsRing(snapshot?.progress ?: 0f, 40.dp)
        Column(Modifier.weight(1f)) {
            Text("PASOS HOY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StepsGreen)
            Text(
                snapshot?.let { DailySteps.format(it.total) } ?: "—",
                fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
            )
        }
        // Dos niveles, uno sobre otro: pasos andando (móvil) y pasos de bici (sin la meta). Etiquetas en una
        // columna y cifras en otra, para que los números queden alineados a la derecha
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                StepsLabel("👣 Caminando")
                StepsLabel("🚴 Bici")
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.End) {
                StepsValue(snapshot?.phoneSteps)
                StepsValue(snapshot?.bikeSteps)
            }
        }
    }
}

@Composable
private fun StepsLabel(label: String) {
    Text(label, fontSize = 12.sp, lineHeight = 20.sp, color = StripTextSecondary)
}

@Composable
private fun StepsValue(steps: Long?) {
    Text(
        steps?.let { DailySteps.format(it) } ?: "—",
        fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Color.White,
        textAlign = TextAlign.End,
    )
}

/** «👣 5.000 · 🚴 5.200 · meta 6.000» */
internal fun detailLine(s: DailyStepsSnapshot): String {
    val phone = s.phoneSteps?.let { DailySteps.format(it) } ?: "—"
    return "👣 $phone · 🚴 ${DailySteps.format(s.bikeSteps)}\nmeta ${DailySteps.format(s.goal.toLong())}"
}

@Composable
internal fun StepsRing(progress: Float, size: Dp) {
    Box(Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val stroke = this.size.minDimension * 0.14f
            val inset = stroke / 2f
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(StepsTrack, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (progress > 0f) {
                drawArc(
                    StepsGreen, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}
