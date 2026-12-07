package com.tuapp.tabatatrainer.ui.steps

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tuapp.tabatatrainer.ui.theme.TabataTrainerTheme

/**
 * Spec 020, plan §7: pantalla que Health Connect enseña cuando se pregunta para qué usa la app los pasos
 * (obligatoria para que Health Connect muestre el permiso).
 */
class HealthPermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TabataTrainerTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1A1A1A))
                        .systemBarsPadding()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Pasos del día", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Tabata Trainer lee los pasos de hoy que guarda Health Connect (los de Samsung Health) " +
                            "y les suma los de la bici: 1 vuelta de pedal = 2 pasos. El total sale en Inicio y en el " +
                            "widget de la pantalla de inicio.",
                        color = Color(0xFFDDDDDD), fontSize = 16.sp,
                    )
                    Text(
                        "Solo lee los pasos. No escribe nada en Health Connect ni manda tus datos a ningún sitio.",
                        color = Color(0xFFAAAAAA), fontSize = 14.sp,
                    )
                    Button(onClick = { finish() }) { Text("Entendido") }
                }
            }
        }
    }
}
