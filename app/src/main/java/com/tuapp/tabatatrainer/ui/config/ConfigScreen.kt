package com.tuapp.tabatatrainer.ui.config

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.res.Configuration
import android.os.IBinder
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tuapp.tabatatrainer.data.local.WorkoutPhase
import com.tuapp.tabatatrainer.sensor.*
import com.tuapp.tabatatrainer.service.WorkoutService
import com.tuapp.tabatatrainer.ui.components.*
import com.tuapp.tabatatrainer.ui.devices.DevicesSheet
import androidx.compose.runtime.saveable.rememberSaveable
import com.tuapp.tabatatrainer.ui.theme.TabataColors
import com.tuapp.tabatatrainer.ui.theme.TabataSizes
import com.tuapp.tabatatrainer.util.CustomConfigPreferences

// ============================================================================
// DATOS DEL ENTRENAMIENTO EN CURSO
// ============================================================================

data class ActiveWorkoutInfo(
    val isActive: Boolean = false,
    val phase: WorkoutPhase = WorkoutPhase.IDLE,
    val currentRound: Int = 0,
    val totalRounds: Int = 0,
    val remainingSeconds: Int = 0,
    val totalElapsedSeconds: Int = 0,
    val gpsEnabled: Boolean = false
)

// ============================================================================
// PANTALLA PRINCIPAL DE CONFIGURACIÓN
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigScreen(
    onStartWorkout: (warmup: Int, work: Int, rest: Int, rounds: Int, gpsEnabled: Boolean) -> Unit,
    onNavigateToHistory: () -> Unit,
    onResumeWorkout: ((warmup: Int, work: Int, rest: Int, rounds: Int, gpsEnabled: Boolean) -> Unit)? = null,
    // Spec 024, P1: engranaje de la barra de arriba; live = hay un Tabata activo en segundo plano (P4)
    onOpenSettings: (live: Boolean) -> Unit = {},
    viewModel: ConfigViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    // Usar screenWidthDp para detectar orientación de forma más confiable
    // ya que configChanges maneja los cambios sin recrear la Activity
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    // Estados de configuración. Spec 024 (plan §2): rememberSaveable para que lo elegido siga al volver de Ajustes o
    // del Historial (la pantalla sale de la composición, pero su entrada en la pila guarda el estado)
    var warmupTime by rememberSaveable { mutableIntStateOf(10) }
    var workTime by rememberSaveable { mutableIntStateOf(20) }
    var restTime by rememberSaveable { mutableIntStateOf(10) }
    var rounds by rememberSaveable { mutableIntStateOf(8) }
    var selectedPreset by rememberSaveable { mutableStateOf<String?>("Tabata") }
    var customConfigLoaded by rememberSaveable { mutableStateOf(false) }

    // Cargar configuración CUSTOM guardada al iniciar (solo la primera vez: al volver no pisa lo elegido)
    LaunchedEffect(Unit) {
        if (customConfigLoaded) return@LaunchedEffect
        customConfigLoaded = true
        CustomConfigPreferences.loadCustomConfig(context)?.let { customConfig ->
            warmupTime = customConfig.warmup
            workTime = customConfig.work
            restTime = customConfig.rest
            rounds = customConfig.rounds
        }
    }

    val bleStatus by viewModel.bleStatus.collectAsState()
    val sensorSlots by viewModel.slots.collectAsState()

    // Hoja "Dispositivos" (spec 007, T-06): se abre al tocar la barra de sensores
    var showDevices by rememberSaveable { mutableStateOf(false) }

    // Detección de entrenamiento en curso
    var activeWorkout by remember { mutableStateOf(ActiveWorkoutInfo()) }
    var service by remember { mutableStateOf<WorkoutService?>(null) }
    var isBound by remember { mutableStateOf(false) }

    val connection = remember {
        object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                val localBinder = binder as WorkoutService.LocalBinder
                service = localBinder.getService()
                isBound = true
            }
            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
                isBound = false
            }
        }
    }

    DisposableEffect(Unit) {
        val intent = Intent(context, WorkoutService::class.java)
        try {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (e: Exception) { }

        onDispose {
            if (isBound) {
                context.unbindService(connection)
            }
        }
    }

    LaunchedEffect(service) {
        service?.let { svc ->
            svc.workoutState.collect { state ->
                activeWorkout = ActiveWorkoutInfo(
                    isActive = state.isRunning || state.isPaused,
                    phase = state.phase,
                    currentRound = state.currentRound,
                    totalRounds = state.totalRounds,
                    remainingSeconds = state.remainingSeconds,
                    totalElapsedSeconds = state.totalElapsedSeconds,
                    gpsEnabled = svc.sensorState.value.isGpsEnabled
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.startScanning()
    }

    // Cálculo de tiempo total
    val totalSeconds = warmupTime + (rounds * workTime) + ((rounds - 1) * restTime)

    // Callback para aplicar preset
    val applyPreset: (WorkoutPreset) -> Unit = { preset ->
        selectedPreset = preset.name
        if (preset.name != "Custom") {
            warmupTime = preset.warmup
            workTime = preset.work
            restTime = preset.rest
            rounds = preset.rounds
        } else {
            // Si se selecciona Custom, cargar la configuración guardada
            CustomConfigPreferences.loadCustomConfig(context)?.let { customConfig ->
                warmupTime = customConfig.warmup
                workTime = customConfig.work
                restTime = customConfig.rest
                rounds = customConfig.rounds
            }
        }
    }

    // Detectar cambio manual (desseleccionar preset)
    val onManualChange: () -> Unit = {
        if (selectedPreset != "Custom") {
            selectedPreset = "Custom"
        }
    }

    val canStartWorkout = !activeWorkout.isActive ||
            activeWorkout.phase == WorkoutPhase.IDLE ||
            activeWorkout.phase == WorkoutPhase.FINISHED

    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "TABATA TRAINER",
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                },
                // Flecha atrás: hace lo mismo que el gesto/botón «atrás» del móvil (vuelve al inicio sin tocar NavGraph)
                navigationIcon = {
                    IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TabataColors.CoolGray,
                    titleContentColor = TabataColors.VibrantOrange
                ),
                actions = {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            Icons.Default.History,
                            "Historial",
                            tint = TabataColors.VibrantOrange
                        )
                    }
                    IconButton(onClick = { onOpenSettings(!canStartWorkout) }) {
                        Icon(
                            Icons.Default.Settings,
                            "Ajustes",
                            tint = TabataColors.VibrantOrange
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (isLandscape) {
            // ============================================================
            // LAYOUT HORIZONTAL (2 columnas)
            // ============================================================
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(TabataSizes.PaddingMedium),
                horizontalArrangement = Arrangement.spacedBy(TabataSizes.PaddingMedium)
            ) {
                // Columna izquierda: Configuración
                Column(
                    modifier = Modifier
                        .weight(0.6f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Banner de entrenamiento en curso
                    ActiveWorkoutBannerAnimated(
                        activeWorkout = activeWorkout,
                        onResume = {
                            // Obtener configuración del servicio activo y navegar
                            service?.getCurrentConfig()?.let { config ->
                                onResumeWorkout?.invoke(
                                    config.warmupSeconds,
                                    config.workSeconds,
                                    config.restSeconds,
                                    config.rounds,
                                    config.gpsEnabled
                                )
                            }
                        }
                    )

                    // Presets
                    PresetButtonRow(
                        selectedPreset = selectedPreset,
                        onPresetSelected = applyPreset
                    )

                    // Sliders compactos
                    CompactTimeSlider(
                        title = "Calentamiento",
                        value = warmupTime,
                        onValueChange = { warmupTime = it; onManualChange() },
                        valueRange = 0..1200,
                        icon = Icons.Default.Timer,
                        color = TabataColors.WarmupOrange
                    )
                    CompactTimeSlider(
                        title = "Trabajo",
                        value = workTime,
                        onValueChange = { workTime = it; onManualChange() },
                        valueRange = 5..1200,
                        icon = Icons.Default.FitnessCenter,
                        color = TabataColors.WorkGreen
                    )
                    CompactTimeSlider(
                        title = "Descanso",
                        value = restTime,
                        onValueChange = { restTime = it; onManualChange() },
                        valueRange = 5..1200,
                        icon = Icons.Default.Pause,
                        color = TabataColors.RestRed
                    )
                    CompactTimeSlider(
                        title = "Rondas",
                        value = rounds,
                        onValueChange = { rounds = it; onManualChange() },
                        valueRange = 1..50,
                        icon = Icons.Default.Repeat,
                        color = TabataColors.RoundsBlue,
                        unit = ""
                    )

                    // Registro en bruto para pruebas (spec 008, R1): mismo ajuste que en Ruta Libre
                    RawLogToggle()
                }

                // Columna derecha: Resumen y acción
                Column(
                    modifier = Modifier
                        .weight(0.4f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Sensores compactos
                        CompactSensorRowWithGps(
                            bleStatus = bleStatus,
                            slots = sensorSlots,
                            onRefresh = { viewModel.startScanning() },
                            onOpenDevices = { showDevices = true },
                            onGpsToggle = { viewModel.setGpsEnabled(it) }
                        )

                        // Tiempo total
                        TotalTimeCard(totalSeconds = totalSeconds)
                    }

                    // Botón iniciar
                    PrimaryActionButton(
                        text = "INICIAR",
                        onClick = {
                            viewModel.stopScanning()
                            // Guardar configuración si está en modo Custom
                            if (selectedPreset == "Custom") {
                                CustomConfigPreferences.saveCustomConfig(
                                    context,
                                    warmupTime,
                                    workTime,
                                    restTime,
                                    rounds
                                )
                            }
                            onStartWorkout(warmupTime, workTime, restTime, rounds, bleStatus.gpsEnabled)
                        },
                        enabled = canStartWorkout,
                        modifier = Modifier.padding(bottom = TabataSizes.PaddingSmall)
                    )
                }
            }
        } else {
            // ============================================================
            // LAYOUT VERTICAL (1 columna)
            // ============================================================
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(TabataSizes.PaddingMedium),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Banner de entrenamiento en curso
                ActiveWorkoutBannerAnimated(
                    activeWorkout = activeWorkout,
                    onResume = {
                        // Obtener configuración del servicio activo y navegar
                        service?.getCurrentConfig()?.let { config ->
                            onResumeWorkout?.invoke(
                                config.warmupSeconds,
                                config.workSeconds,
                                config.restSeconds,
                                config.rounds,
                                config.gpsEnabled
                            )
                        }
                    }
                )

                // Sensores compactos con GPS
                CompactSensorRowWithGps(
                    bleStatus = bleStatus,
                    slots = sensorSlots,
                    onRefresh = { viewModel.startScanning() },
                    onOpenDevices = { showDevices = true },
                    onGpsToggle = { viewModel.setGpsEnabled(it) }
                )

                // Tiempo total
                TotalTimeCard(totalSeconds = totalSeconds)

                // Presets
                PresetButtonRow(
                    selectedPreset = selectedPreset,
                    onPresetSelected = applyPreset
                )

                // Sliders compactos
                CompactTimeSlider(
                    title = "Calentamiento",
                    value = warmupTime,
                    onValueChange = { warmupTime = it; onManualChange() },
                    valueRange = 0..1200,
                    icon = Icons.Default.Timer,
                    color = TabataColors.WarmupOrange
                )
                CompactTimeSlider(
                    title = "Trabajo",
                    value = workTime,
                    onValueChange = { workTime = it; onManualChange() },
                    valueRange = 5..1200,
                    icon = Icons.Default.FitnessCenter,
                    color = TabataColors.WorkGreen
                )
                CompactTimeSlider(
                    title = "Descanso",
                    value = restTime,
                    onValueChange = { restTime = it; onManualChange() },
                    valueRange = 5..1200,
                    icon = Icons.Default.Pause,
                    color = TabataColors.RestRed
                )
                CompactTimeSlider(
                    title = "Rondas",
                    value = rounds,
                    onValueChange = { rounds = it; onManualChange() },
                    valueRange = 1..50,
                    icon = Icons.Default.Repeat,
                    color = TabataColors.RoundsBlue,
                    unit = ""
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Botón iniciar
                PrimaryActionButton(
                    text = "INICIAR ENTRENAMIENTO",
                    onClick = {
                        viewModel.stopScanning()
                        // Guardar configuración si está en modo Custom
                        if (selectedPreset == "Custom") {
                            CustomConfigPreferences.saveCustomConfig(
                                context,
                                warmupTime,
                                workTime,
                                restTime,
                                rounds
                            )
                        }
                        onStartWorkout(warmupTime, workTime, restTime, rounds, bleStatus.gpsEnabled)
                    },
                    enabled = canStartWorkout
                )

                // Registro en bruto para pruebas (spec 008, R1): mismo ajuste que en Ruta Libre
                RawLogToggle()

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showDevices) {
        DevicesSheet(
            screen = "Config",
            liveSession = !canStartWorkout,
            onReconnect = { viewModel.startScanning() },
            onDismiss = { showDevices = false }
        )
    }
}

// ============================================================================
// COMPONENTES ESPECÍFICOS DE CONFIGSCREEN
// ============================================================================

/**
 * Card de tiempo total con diseño prominente
 */
@Composable
private fun TotalTimeCard(totalSeconds: Int) {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(TabataSizes.CardCornerRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Tiempo Total",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )
            Text(
                String.format("%02d:%02d", minutes, seconds),
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/**
 * Fila de sensores compacta con toggle de GPS integrado
 */
@Composable
private fun CompactSensorRowWithGps(
    bleStatus: BleScanStatus,
    slots: List<SlotStatus>,
    onRefresh: () -> Unit,
    onOpenDevices: () -> Unit,
    onGpsToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = TabataColors.CardBackground
        ),
        shape = RoundedCornerShape(TabataSizes.CardCornerRadius)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Barra de sensores común (spec 007, T-06): HR1 HR2 / C1 C2 con valor, señal y batería. Tocarla abre
            // "Dispositivos"; la flecha reconecta como siempre
            SensorBar(
                slots = slots,
                gps = null,
                style = SensorBarStyle.CARD,
                onOpenDevices = onOpenDevices,
                onReconnect = onRefresh,
                containerColor = Color.Transparent,
                accent = TabataColors.VibrantOrange
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = Color.White.copy(alpha = 0.1f)
            )

            // Toggle GPS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (bleStatus.gpsEnabled) TabataColors.Connected else TabataColors.Disconnected,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            "GPS / Track",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color.White
                        )
                        Text(
                            when {
                                !bleStatus.gpsAvailable -> "No disponible"
                                bleStatus.gpsEnabled -> "Grabará ruta"
                                else -> "Desactivado"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (bleStatus.gpsEnabled) TabataColors.Connected else Color.Gray
                        )
                    }
                }

                Switch(
                    checked = bleStatus.gpsEnabled,
                    onCheckedChange = onGpsToggle,
                    enabled = bleStatus.gpsAvailable,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = TabataColors.Connected,
                        checkedTrackColor = TabataColors.Connected.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.height(24.dp)
                )
            }

            // Mensaje de GPS no disponible
            if (!bleStatus.gpsAvailable) {
                Text(
                    "⚠️ Activa GPS y concede permisos",
                    style = MaterialTheme.typography.bodySmall,
                    color = TabataColors.WarmupOrange,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/**
 * Banner animado de entrenamiento en curso
 */
@Composable
private fun ActiveWorkoutBannerAnimated(
    activeWorkout: ActiveWorkoutInfo,
    onResume: () -> Unit
) {
    AnimatedVisibility(
        visible = activeWorkout.isActive &&
                activeWorkout.phase != WorkoutPhase.IDLE &&
                activeWorkout.phase != WorkoutPhase.FINISHED,
        enter = slideInVertically() + fadeIn(),
        exit = slideOutVertically() + fadeOut()
    ) {
        ActiveWorkoutBanner(
            workoutInfo = activeWorkout,
            onResume = onResume
        )
    }
}

/**
 * Banner de entrenamiento en curso
 */
@Composable
private fun ActiveWorkoutBanner(
    workoutInfo: ActiveWorkoutInfo,
    onResume: () -> Unit
) {
    val backgroundColor = when (workoutInfo.phase) {
        WorkoutPhase.WARMUP -> listOf(TabataColors.WarmupOrange, TabataColors.WarmupOrange.copy(alpha = 0.8f))
        WorkoutPhase.WORK -> listOf(TabataColors.WorkGreen, TabataColors.WorkGreen.copy(alpha = 0.8f))
        WorkoutPhase.REST -> listOf(TabataColors.RestRed, TabataColors.RestRed.copy(alpha = 0.8f))
        else -> listOf(TabataColors.CoolGray, TabataColors.CoolGray.copy(alpha = 0.8f))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onResume() },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(TabataSizes.CardCornerRadius)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(backgroundColor))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "⚡ EN CURSO",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            workoutInfo.phase.displayName,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "R${workoutInfo.currentRound}/${workoutInfo.totalRounds}",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 14.sp
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Timer
                    val mins = workoutInfo.remainingSeconds / 60
                    val secs = workoutInfo.remainingSeconds % 60
                    Text(
                        if (mins > 0) String.format("%d:%02d", mins, secs) else String.format("%02d", secs),
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Botón volver
                    FilledTonalButton(
                        onClick = onResume,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.White.copy(alpha = 0.9f)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = backgroundColor[0],
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "IR",
                            color = backgroundColor[0],
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}