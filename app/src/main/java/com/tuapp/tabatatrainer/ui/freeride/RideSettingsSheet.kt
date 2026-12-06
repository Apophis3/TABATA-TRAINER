package com.tuapp.tabatatrainer.ui.freeride

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.tabatatrainer.ui.settings.RideSettingsPanel

/**
 * Hoja «Ajustes de la ruta» (spec 012, R4; plan §3): se abre con el engranaje de Ruta Libre sin parar ni pausar la
 * grabación (RF-4.3). Los mismos ajustes que la pantalla Ajustes ([RideSettingsPanel]); [rideRunning] = ruta en marcha
 * o en pausa (D4). Dispositivos y «Perfil y zonas» cierran la hoja antes de abrir lo suyo (lo hace quien la llama).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideSettingsSheet(
    rideRunning: Boolean,
    onOpenDevices: () -> Unit,
    onOpenProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Ajustes de la ruta", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            RideSettingsPanel(rideRunning = rideRunning)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetButton("Dispositivos", Icons.Default.Bluetooth, onOpenDevices, Modifier.weight(1f))
                SheetButton("Perfil y zonas", Icons.Default.Person, onOpenProfile, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SheetButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
