package com.tuapp.tabatatrainer.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tuapp.tabatatrainer.data.backup.BackupStatusText
import com.tuapp.tabatatrainer.ui.devices.DevicesSheet
import com.tuapp.tabatatrainer.ui.steps.DailyStepsSettingsPanel
import com.tuapp.tabatatrainer.util.profile.FieldInput
import com.tuapp.tabatatrainer.util.profile.HighestRecordedHr
import com.tuapp.tabatatrainer.util.profile.HrMaxSuggestions
import com.tuapp.tabatatrainer.util.profile.HrZone
import com.tuapp.tabatatrainer.util.profile.HrZones
import com.tuapp.tabatatrainer.util.profile.ProfileInput
import com.tuapp.tabatatrainer.util.profile.ProfileRules
import com.tuapp.tabatatrainer.util.profile.UserProfile
import com.tuapp.tabatatrainer.util.profile.ZoneSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla Ajustes (spec 012, R3): Perfil, Zonas de pulso, Ruta Libre, Dispositivos y Copias de seguridad (spec 017,
 * RF-3), en una columna con scroll
 * (máx. 600 dp de ancho, centrada). [rideRunning]: se abrió con una ruta en marcha o en pausa (D4, hoja Dispositivos).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    rideRunning: Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsState()
    val highest by viewModel.highestRecorded.collectAsState()
    var showDevices by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Section("Perfil") { ProfileSection(profile, viewModel) }
                Section("Zonas de pulso") { ZonesSection(profile, highest, viewModel) }
                Section("Ruta Libre") { RideSettingsPanel(rideRunning = rideRunning) }
                Section("Pasos del día") { DailyStepsSettingsPanel() }
                Section("Dispositivos") {
                    Text(
                        "Pulsómetros y cadenciómetros por Bluetooth y ANT+: buscar, asignar a cada hueco y olvidar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showDevices = true }) {
                        Icon(Icons.Default.Sensors, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Dispositivos")
                    }
                }
                Section("Copias de seguridad") { BackupSection(viewModel, rideRunning) }
            }
        }
    }

    if (showDevices) {
        DevicesSheet(
            screen = "Ajustes",
            liveSession = rideRunning,
            onReconnect = null,
            onDismiss = { showDevices = false }
        )
    }
}

/** Spec 017, RF-3: última copia, carpeta, «Hacer copia ahora» e «Importar copia…» (D5, T-04) */
@Composable
private fun BackupSection(vm: SettingsViewModel, rideRunning: Boolean) {
    val status by vm.backupStatus.collectAsState()
    val running by vm.backupRunning.collectAsState()
    val message by vm.backupMessage.collectAsState()
    val importing by vm.importRunning.collectAsState()
    val importMessage by vm.importMessage.collectAsState()
    // Selector de archivos del sistema: tras reinstalar con otra firma, la app solo puede leer sus copias viejas así
    val pickCopy = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { vm.importFrom(it) }
    }
    val now = System.currentTimeMillis()
    Text(
        "Tras cada sesión se guarda una copia de todo el historial en el móvil. No se borra al desinstalar la app.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(BackupStatusText.lastCopy(status, now), style = MaterialTheme.typography.bodyMedium)
    BackupStatusText.lastError(status, now)?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    Text(
        BackupStatusText.FOLDER,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    OutlinedButton(onClick = { vm.backupNow() }, enabled = status.supported && !running && !importing) {
        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (running) "Copiando…" else "Hacer copia ahora")
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    Text(
        if (rideRunning) BackupStatusText.IMPORT_BLOCKED else BackupStatusText.IMPORT_HELP,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    OutlinedButton(
        onClick = { pickCopy.launch(arrayOf("*/*")) },
        enabled = !rideRunning && !importing && !running
    ) {
        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (importing) "Importando…" else "Importar copia…")
    }
    importMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/** Apartado plegable: empieza plegado; tocar la cabecera lo abre o lo cierra. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Plegar" else "Desplegar"
            )
        }
        if (expanded) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                content()
            }
        }
    }
}

// ---------- Perfil (R1) ----------

@Composable
private fun ProfileSection(profile: UserProfile, vm: SettingsViewModel) {
    NumberField(
        label = "Peso (kg)",
        stored = ProfileInput.formatWeight(profile.weightKg),
        decimal = true,
        rangeText = ProfileRules.WEIGHT_RANGE_TEXT,
        onCommit = { text ->
            when (val v = ProfileInput.parseDecimal(text)) {
                FieldInput.Empty -> vm.setWeightKg(null)
                FieldInput.Invalid -> false
                is FieldInput.Value -> vm.setWeightKg(v.value)
            }
        }
    )
    IntField("Altura (cm)", profile.heightCm, ProfileRules.HEIGHT_RANGE_TEXT, vm::setHeightCm)
    BirthFields(profile, vm)
    IntField(
        "FC máx (lpm)", profile.hrMax, ProfileRules.HR_MAX_RANGE_TEXT, vm::setHrMax,
        help = "La más alta que has visto de verdad. De ella salen tus zonas."
    )
    IntField(
        "FC en reposo (lpm)", profile.hrRest, ProfileRules.HR_REST_RANGE_TEXT, vm::setHrRest,
        help = "Al despertar, tumbado."
    )
}

@Composable
private fun BirthFields(profile: UserProfile, vm: SettingsViewModel) {
    var monthText by rememberSaveable(profile.birthMonth) { mutableStateOf(ProfileInput.formatInt(profile.birthMonth)) }
    var yearText by rememberSaveable(profile.birthYear) { mutableStateOf(ProfileInput.formatInt(profile.birthYear)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    fun commit() {
        val month = ProfileInput.parseInt(monthText)
        val year = ProfileInput.parseInt(yearText)
        val rangeText = ProfileRules.birthRangeText(vm.currentYear) + " y mes del 1 al 12"
        error = when {
            month == FieldInput.Invalid || year == FieldInput.Invalid -> rangeText
            // Mes escrito y año aún vacío (p. ej. al pasar del mes al año): no se guarda ni se marca error
            year == FieldInput.Empty && month is FieldInput.Value -> null
            year == FieldInput.Empty -> if (vm.setBirth(null, null)) null else rangeText
            else -> {
                val m = (month as? FieldInput.Value<Int>)?.value
                val y = (year as FieldInput.Value<Int>).value
                if (m == profile.birthMonth && y == profile.birthYear) null
                else if (vm.setBirth(m, y)) null else rangeText
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RawNumberField(
            label = "Mes de nacimiento",
            text = monthText,
            onText = { monthText = it; error = null },
            onCommit = ::commit,
            isError = error != null,
            modifier = Modifier.weight(1f)
        )
        RawNumberField(
            label = "Año",
            text = yearText,
            onText = { yearText = it; error = null },
            onCommit = ::commit,
            isError = error != null,
            modifier = Modifier.weight(1f)
        )
    }
    val age = profile.ageAt(vm.currentMonth, vm.currentYear)
    when {
        error != null -> FieldNote(error!!, isError = true)
        age != null -> FieldNote("Edad: $age años")
    }
}

@Composable
private fun IntField(
    label: String,
    stored: Int?,
    rangeText: String,
    save: (Int?) -> Boolean,
    help: String? = null
) {
    NumberField(
        label = label,
        stored = ProfileInput.formatInt(stored),
        decimal = false,
        rangeText = rangeText,
        help = help,
        onCommit = { text ->
            when (val v = ProfileInput.parseInt(text)) {
                FieldInput.Empty -> save(null)
                FieldInput.Invalid -> false
                is FieldInput.Value -> save(v.value)
            }
        }
    )
}

/**
 * Campo numérico que guarda al salir de él, con «Hecho» o al cerrar la pantalla (RF-1.4). Si no se puede guardar,
 * se queda lo escrito y sale el rango en rojo (RF-1.1). Cuando el dato guardado cambia (p. ej. «Usar como FC máx»),
 * el texto se pone al día.
 */
@Composable
private fun NumberField(
    label: String,
    stored: String,
    decimal: Boolean,
    rangeText: String,
    onCommit: (String) -> Boolean,
    help: String? = null
) {
    var text by rememberSaveable(stored) { mutableStateOf(stored) }
    var error by rememberSaveable(stored) { mutableStateOf(false) }

    fun commit() {
        if (text.trim() == stored) { error = false; return }
        error = !onCommit(text)
    }

    RawNumberField(
        label = label,
        text = text,
        onText = { text = it; error = false },
        onCommit = ::commit,
        isError = error,
        decimal = decimal,
        modifier = Modifier.fillMaxWidth()
    )
    when {
        error -> FieldNote(rangeText, isError = true)
        help != null -> FieldNote(help)
    }
}

@Composable
private fun RawNumberField(
    label: String,
    text: String,
    onText: (String) -> Unit,
    onCommit: () -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
    decimal: Boolean = false
) {
    val focusManager = LocalFocusManager.current
    var focused by rememberSaveable { mutableStateOf(false) }
    val latestCommit by rememberUpdatedState(onCommit)
    val latestFocused by rememberUpdatedState(focused)
    // Al salir de la pantalla con el campo abierto, se guarda igual
    DisposableEffect(Unit) { onDispose { if (latestFocused) latestCommit() } }

    OutlinedTextField(
        value = text,
        onValueChange = onText,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
        modifier = modifier.onFocusChanged { state ->
            if (focused && !state.isFocused) onCommit()
            focused = state.isFocused
        }
    )
}

@Composable
private fun FieldNote(text: String, isError: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// ---------- Zonas de pulso (R2) ----------

@Composable
private fun ZonesSection(profile: UserProfile, highest: HighestRecordedHr?, vm: SettingsViewModel) {
    val reference = HrZones.reference(profile, vm.currentMonth, vm.currentYear)
    if (reference == null) {
        FieldNote("Pon tu FC máx o tu fecha de nacimiento en Perfil para ver tus zonas.")
    } else {
        val ref = reference.bpm
        FieldNote(
            when (reference.source) {
                ZoneSource.HR_MAX -> "Calculadas con tu FC máx ($ref lpm), por % de Pallarés."
                ZoneSource.AGE -> "Calculadas con tu FC máx por edad (≈ $ref lpm). Pon tu FC máx real en Perfil para afinarlas."
            }
        )
        HrZones.of(ref, profile.hrRest).forEach { range ->
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(12.dp)
                        .background(zoneColor(range.zone), CircleShape)
                )
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(
                            "${range.zone.label} · ${range.zone.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(range.rangeText(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    FieldNote("Se siente: ${range.zone.feel}")
                    FieldNote("Para qué: ${range.zone.purpose}")
                }
            }
        }
    }

    // Sugerencias para orientar (RF-2.3): no se aplican solas
    val age = profile.ageAt(vm.currentMonth, vm.currentYear)
    val byAge = age?.let(HrMaxSuggestions::byAge)
    if (byAge != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "FC máx por edad (Tanaka): ≈ $byAge lpm",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { vm.setHrMax(byAge) }, enabled = profile.hrMax != byAge) {
                Text("Usar como FC máx")
            }
        }
    }
    if (highest != null) {
        val date = SimpleDateFormat("d MMM yyyy", Locale("es", "ES")).format(Date(highest.dateMs))
        Text("La más alta grabada: ${highest.bpm} lpm ($date)", style = MaterialTheme.typography.bodyMedium)
    }
}

private fun zoneColor(zone: HrZone): Color = when (zone) {
    HrZone.REST -> Color(0xFF78909C)   // spec 012, D7 bis
    HrZone.R0 -> Color(0xFF9E9E9E)
    HrZone.R1 -> Color(0xFF42A5F5)
    HrZone.R2 -> Color(0xFF66BB6A)
    HrZone.R3 -> Color(0xFFFFCA28)
    HrZone.R3_PLUS -> Color(0xFFFFA726)
    HrZone.R4 -> Color(0xFFEF5350)
}
