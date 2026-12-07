package com.tuapp.tabatatrainer.ui.components

import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.util.finish.HoldToFinish
import kotlinx.coroutines.launch

private const val TAG = "FinishControls"

/**
 * Spec 019, D1 / P1 (`plan.md` §3): botón Terminar que solo actúa **manteniendo pulsado 2 s**.
 *
 * - Mientras se mantiene, un anillo blanco se llena en 2 s; al completarse, vibración corta.
 * - Al soltar tras los 2 s → [onHoldComplete] (abre la hoja de fin).
 * - Si se suelta antes → aviso «Mantén pulsado para terminar» y no pasa nada más.
 * - Si el gesto se cancela (p. ej. el dedo desliza para cambiar de ventana) antes de los 2 s → nada, ni aviso.
 */
@Composable
fun HoldToFinishButton(
    onHoldComplete: () -> Unit,
    size: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val currentOnHoldComplete by rememberUpdatedState(onHoldComplete)
    val ring = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Terminar (mantén pulsado 2 segundos)" }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val pressedAt = SystemClock.uptimeMillis()
                    val fill = scope.launch {
                        ring.snapTo(0f)
                        ring.animateTo(
                            1f,
                            tween(durationMillis = HoldToFinish.HOLD_MS.toInt(), easing = LinearEasing)
                        )
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    val released = tryAwaitRelease()
                    fill.cancel()
                    val releasedAt = SystemClock.uptimeMillis()
                    scope.launch { ring.snapTo(0f) }
                    when (HoldToFinish.onRelease(pressedAt, releasedAt)) {
                        HoldToFinish.Release.OPEN_SHEET -> currentOnHoldComplete()
                        HoldToFinish.Release.SHOW_HINT -> if (released) {
                            Toast.makeText(context, "Mantén pulsado para terminar", Toast.LENGTH_SHORT).show()
                        }
                    }
                })
            },
        contentAlignment = Alignment.Center
    ) {
        // Círculo dibujado (no Surface ni FAB): nada por dentro debe quedarse con el toque
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(6.dp, CircleShape)
                .background(TabataColors.RestRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val progress = ring.value
            if (progress > 0f) {
                val stroke = 4.dp.toPx()
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(this.size.width - stroke, this.size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Spec 019, D2 / P2 (`plan.md` §3): hoja de fin. **Siempre la misma** (D3 anulada): Guardar es la principal,
 * Seguir grabando debajo y Descartar pequeño y aparte. La grabación sigue mientras está abierta.
 * Atrás o tocar fuera = Seguir grabando. Cada opción actúa una sola vez (un doble toque no guarda dos veces).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinishSheet(
    onSave: () -> Unit,
    onKeepRecording: () -> Unit,
    onDiscard: () -> Unit
) {
    LaunchedEffect(Unit) { Log.d(TAG, "🛑 Hoja de fin") }
    var chosen by remember { mutableStateOf(false) }
    fun once(label: String, action: () -> Unit) {
        if (chosen) return
        chosen = true
        Log.d(TAG, label)
        action()
    }

    ModalBottomSheet(
        onDismissRequest = { once("🛑 Seguir grabando", onKeepRecording) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TabataColors.CardBackground,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("¿Terminar?", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "La grabación sigue mientras decides.",
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { once("🛑 Guardar", onSave) },
                colors = ButtonDefaults.buttonColors(containerColor = TabataColors.WorkGreen, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(64.dp)
            ) {
                Text("Guardar", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { once("🛑 Seguir grabando", onKeepRecording) },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text("Seguir grabando", fontSize = 18.sp, color = Color.White)
            }
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
            TextButton(onClick = { once("🛑 Descartar", onDiscard) }) {
                Text(
                    "Descartar (va a la papelera 30 días)",
                    fontSize = 13.sp,
                    color = TabataColors.RestRed.copy(alpha = 0.85f)
                )
            }
        }
    }
}
