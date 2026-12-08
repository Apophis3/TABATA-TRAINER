package com.tuapp.tabatatrainer.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tuapp.tabatatrainer.data.backup.BackupStatus
import com.tuapp.tabatatrainer.data.backup.BackupStatusText
import com.tuapp.tabatatrainer.ui.components.ActivityLapToggleViewModel
import com.tuapp.tabatatrainer.ui.components.RideSportToggleViewModel
import com.tuapp.tabatatrainer.ui.components.zoneColor
import com.tuapp.tabatatrainer.ui.devices.DevicesSheet
import com.tuapp.tabatatrainer.ui.steps.DailyStepsSettingsPanel
import com.tuapp.tabatatrainer.ui.steps.DailyStepsViewModel
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.ui.theme.TabataTrainerTheme
import com.tuapp.tabatatrainer.util.laps.AutoLapDistance
import com.tuapp.tabatatrainer.util.profile.FieldInput
import com.tuapp.tabatatrainer.util.profile.HighestRecordedHr
import com.tuapp.tabatatrainer.util.profile.HrMaxSuggestions
import com.tuapp.tabatatrainer.util.profile.HrZones
import com.tuapp.tabatatrainer.util.profile.ProfileInput
import com.tuapp.tabatatrainer.util.profile.ProfileRules
import com.tuapp.tabatatrainer.util.profile.UserProfile
import com.tuapp.tabatatrainer.util.profile.ZoneSource
import com.tuapp.tabatatrainer.util.steps.DailySteps
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Spec 022, P2: color de cada mosaico
private val ProfileAccent = TabataColors.Accent
private val ZonesAccent = Color(0xFFEF5350)
private val RideAccent = Color(0xFF4CAF50)
private val StepsAccent = Color(0xFF4CAF50)
private val DevicesAccent = Color(0xFF2196F3)
private val BackupAccent = Color(0xFF9E9E9E)

/** Spec 022: apartados que se abren en la hoja inferior (Dispositivos abre su propia hoja). */
private enum class SettingsPage { PROFILE, ZONES, RIDE, STEPS, BACKUP }

/** Lo que enseña un mosaico (spec 022, P2) */
private data class TileInfo(
    val title: String,
    val icon: ImageVector,
    val accent: Color,
    val value: String,
    val detail: String,
    val detailIsError: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Pantalla Ajustes (spec 012, R3): Perfil, Zonas de pulso, Ruta Libre, Pasos del día, Dispositivos y Copias de
 * seguridad (spec 017, RF-3). Spec 022: con el aspecto de la portada, en mosaicos con el dato clave de cada apartado;
 * al tocar uno sube una hoja con su contenido de siempre. [rideRunning]: se abrió con una ruta en marcha o en pausa
 * (D4, hoja Dispositivos).
 */
@Composable
fun SettingsScreen(
    rideRunning: Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    // Spec 022: la pantalla es oscura siempre (como la portada); con el móvil en modo claro, los campos de las hojas
    // saldrían con texto oscuro sobre fondo oscuro
    TabataTrainerTheme(darkTheme = true) {
        SettingsContent(rideRunning, onBack, viewModel)
    }
}

@Composable
private fun SettingsContent(
    rideRunning: Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel
) {
    val profile by viewModel.profile.collectAsState()
    val highest by viewModel.highestRecorded.collectAsState()
    val backupStatus by viewModel.backupStatus.collectAsState()
    // Mismos ViewModels que usan los paneles de dentro: solo se leen para el dato del mosaico
    val sportVm = hiltViewModel<RideSportToggleViewModel>()
    val lapsVm = hiltViewModel<ActivityLapToggleViewModel>()
    val stepsVm = hiltViewModel<DailyStepsViewModel>()
    val sportMode by sportVm.mode.collectAsState()
    val footAutoLap by lapsVm.footAutoLap.collectAsState()
    val bikeAutoLap by lapsVm.bikeAutoLap.collectAsState()
    val stepsGoal by stepsVm.goal.collectAsState()
    val pedometerOn by stepsVm.pedometerEnabled.collectAsState()

    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var showDevices by rememberSaveable { mutableStateOf(false) }

    val age = profile.ageAt(viewModel.currentMonth, viewModel.currentYear)
    val reference = HrZones.reference(profile, viewModel.currentMonth, viewModel.currentYear)
    val backupError = backupStatus.supported && backupStatus.lastFailed
    val tiles = listOf(
        TileInfo(
            "Perfil", Icons.Default.Person, ProfileAccent,
            profileValue(profile), profileDetail(profile, age)
        ) { page = SettingsPage.PROFILE },
        TileInfo(
            "Zonas", Icons.Default.Favorite, ZonesAccent,
            reference?.let { "${it.bpm} lpm" } ?: "Sin datos",
            when (reference?.source) {
                ZoneSource.HR_MAX -> "FC máx"
                ZoneSource.AGE -> "FC máx por edad"
                null -> "Pon tu FC máx"
            }
        ) { page = SettingsPage.ZONES },
        TileInfo(
            "Ruta Libre", Icons.Default.Explore, RideAccent,
            sportMode.label, autoLapDetail(footAutoLap, bikeAutoLap)
        ) { page = SettingsPage.RIDE },
        TileInfo(
            "Pasos", Icons.AutoMirrored.Filled.DirectionsWalk, StepsAccent,
            DailySteps.format(stepsGoal.toLong()),
            if (pedometerOn) "Meta diaria · contando" else "Meta diaria · apagado"
        ) { page = SettingsPage.STEPS },
        TileInfo(
            "Dispositivos", Icons.Default.Sensors, DevicesAccent,
            "Sensores", "Bluetooth y ANT+"
        ) { showDevices = true },
        TileInfo(
            "Copias", Icons.Default.Backup, BackupAccent,
            backupValue(backupStatus, System.currentTimeMillis()),
            when {
                !backupStatus.supported -> "Android 10 o superior"
                backupError -> "Falló la última copia"
                else -> backupStatus.lastSessions?.let { "Última copia · $it sesiones" } ?: "Última copia"
            },
            detailIsError = backupError
        ) { page = SettingsPage.BACKUP }
    )

    Scaffold(
        containerColor = TabataColors.SurfaceDark,
        contentColor = Color.White,
        topBar = { SettingsHeader(onBack) }
    ) { padding ->
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            // Spec 022, P3: 2 columnas en el móvil en vertical, 3 en tableta o en horizontal
            val columns = if (maxWidth >= 600.dp) 3 else 2
            Column(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                tiles.chunked(columns).forEach { row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { tile ->
                            SettingsTile(tile, Modifier.weight(1f).fillMaxHeight())
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    when (page) {
        SettingsPage.PROFILE -> SettingsSheet("Perfil", ProfileAccent, { page = null }) {
            ProfileSection(profile, viewModel)
        }
        SettingsPage.ZONES -> SettingsSheet("Zonas de pulso", ZonesAccent, { page = null }) {
            ZonesSection(profile, highest, viewModel)
        }
        SettingsPage.RIDE -> SettingsSheet("Ruta Libre", RideAccent, { page = null }) {
            RideSettingsPanel(rideRunning = rideRunning)
        }
        SettingsPage.STEPS -> SettingsSheet("Pasos del día", StepsAccent, { page = null }) {
            DailyStepsSettingsPanel()
        }
        SettingsPage.BACKUP -> SettingsSheet("Copias de seguridad", BackupAccent, { page = null }) {
            BackupSection(viewModel, rideRunning)
        }
        null -> Unit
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

// ---------- Textos de los mosaicos (spec 022, P2): solo dan forma a lo que ya hay ----------

private fun profileValue(profile: UserProfile): String =
    profile.weightKg?.let { "${ProfileInput.formatWeight(it)} kg" } ?: "Sin datos"

private fun profileDetail(profile: UserProfile, age: Int?): String =
    listOfNotNull(profile.heightCm?.let { "$it cm" }, age?.let { "$it años" })
        .joinToString(" · ")
        .ifEmpty { "Peso, altura y edad" }

private fun autoLapDetail(foot: AutoLapDistance, bike: AutoLapDistance): String {
    fun text(d: AutoLapDistance) = if (d.km == null) "sin vuelta" else d.label
    return when {
        foot == bike && foot.km == null -> "Sin vuelta automática"
        foot == bike -> "Vuelta cada ${foot.label}"
        else -> "A pie ${text(foot)} · bici ${text(bike)}"
    }
}

private fun backupValue(status: BackupStatus, nowMs: Long): String = when {
    !status.supported -> "No disponible"
    status.lastOkMs == null -> "Ninguna"
    else -> BackupStatusText.shortMoment(status.lastOkMs, nowMs).replaceFirstChar { it.uppercase() }
}

// ---------- Cabecera, mosaico y hoja (spec 022, plan §2) ----------

/** Como la portada: rótulo naranja espaciado y el nombre de la pantalla grande */
@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Color.White)
        }
        Spacer(Modifier.width(4.dp))
        Column {
            Text(
                "TABATA TRAINER",
                color = TabataColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )
            Text("Ajustes", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsTile(tile: TileInfo, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(TabataColors.Tile)
            .clickable(onClickLabel = "Abrir", role = Role.Button, onClick = tile.onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(tile.accent)
        )
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(tile.accent.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(tile.icon, contentDescription = null, tint = tile.accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tile.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tile.value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tile.detail,
                fontSize = 12.sp,
                color = if (tile.detailIsError) TabataColors.Danger else TabataColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Spec 022, P4: hoja inferior con el contenido de siempre del apartado; con scroll y sitio para el teclado. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    title: String,
    accent: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TabataColors.Sheet,
        contentColor = Color.White
    ) {
        // Spec 022, P6: dentro de la hoja, lo que Material pinta con «primary» (interruptores, borde y cursor del
        // campo al escribir, texto de los botones) va en naranja, y los textos de ayuda en el gris de la portada
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme.copy(
                primary = TabataColors.Accent,
                onPrimary = Color.White,
                onSurfaceVariant = TabataColors.TextSecondary,
                outline = SheetOutline,
                outlineVariant = SheetOutline
            )
        ) {
            SheetBody(title, accent, content)
        }
    }
}

private val SheetOutline = Color(0xFF5A5A5A)

@Composable
private fun SheetBody(title: String, accent: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(accent, CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.height(2.dp))
        content()
    }
}

/**
 * Spec 017, RF-3: última copia, carpeta, «Hacer copia ahora» e «Importar copia…» (D5, T-04).
 * Spec 022, P8: recuadro de estado con icono de color arriba, la copia ahora en naranja relleno e importar con borde
 * naranja; textos los de siempre.
 */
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

    BackupStateCard(status, now)
    BackupStatusText.lastError(status, now)?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = TabataColors.Danger)
    }
    Text(
        "Tras cada sesión se guarda una copia de todo el historial en el móvil. No se borra al desinstalar la app.",
        style = MaterialTheme.typography.bodySmall,
        color = TabataColors.TextSecondary
    )
    val canCopy = status.supported && !running && !importing
    Button(
        onClick = { vm.backupNow() },
        enabled = canCopy,
        colors = ButtonDefaults.buttonColors(containerColor = TabataColors.Accent, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (running) "Copiando…" else "Hacer copia ahora", fontWeight = FontWeight.Bold)
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

    Spacer(Modifier.height(6.dp))
    Text(
        "Recuperar una copia",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = TabataColors.Accent
    )
    Text(
        if (rideRunning) BackupStatusText.IMPORT_BLOCKED else BackupStatusText.IMPORT_HELP,
        style = MaterialTheme.typography.bodySmall,
        color = TabataColors.TextSecondary
    )
    val canImport = !rideRunning && !importing && !running
    OutlinedButton(
        onClick = { pickCopy.launch(arrayOf("*/*")) },
        enabled = canImport,
        border = BorderStroke(1.dp, if (canImport) TabataColors.Accent else SheetOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (importing) "Importando…" else "Importar copia…")
    }
    importMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

    Row(verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Default.Folder,
            contentDescription = null,
            tint = TabataColors.TextSecondary,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(BackupStatusText.FOLDER, style = MaterialTheme.typography.bodySmall, color = TabataColors.TextSecondary)
    }
}

/** Spec 022, P8: verde = última copia bien, rojo = falló, gris = ninguna o no disponible */
@Composable
private fun BackupStateCard(status: BackupStatus, nowMs: Long) {
    val failed = status.supported && status.lastFailed
    val (color, icon) = when {
        !status.supported -> TabataColors.Disconnected to Icons.Default.CloudOff
        failed -> TabataColors.Danger to Icons.Default.Error
        status.lastOkMs == null -> TabataColors.Disconnected to Icons.Default.CloudQueue
        else -> TabataColors.Connected to Icons.Default.CloudDone
    }
    val detail = when {
        !status.supported -> "Necesita Android 10 o superior"
        failed -> "La última falló"
        else -> status.lastSessions?.let { if (it == 1) "1 sesión" else "$it sesiones" }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(TabataColors.Tile)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(48.dp)
                .background(color.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Última copia", fontSize = 12.sp, color = TabataColors.TextSecondary)
            Text(
                backupValue(status, nowMs),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            detail?.let {
                Text(it, fontSize = 12.sp, color = if (failed) TabataColors.Danger else TabataColors.TextSecondary)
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
