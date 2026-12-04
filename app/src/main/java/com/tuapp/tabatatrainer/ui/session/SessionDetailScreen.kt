package com.tuapp.tabatatrainer.ui.session

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.data.local.*
import com.tuapp.tabatatrainer.rawlog.RawLogExporter
import com.tuapp.tabatatrainer.util.ExportUtils
import com.tuapp.tabatatrainer.util.laps.BikeCardFormatter
import com.tuapp.tabatatrainer.util.laps.BikeLapMode
import com.tuapp.tabatatrainer.util.laps.GaitCardFormatter
import com.tuapp.tabatatrainer.util.laps.GaitSample
import com.tuapp.tabatatrainer.util.laps.GaitSensitivity
import com.tuapp.tabatatrainer.util.laps.GaitSeriesBuilder
import com.tuapp.tabatatrainer.util.laps.GaitSummary
import com.tuapp.tabatatrainer.util.laps.HeartRateCardPolicy
import com.tuapp.tabatatrainer.util.laps.ManualLapSummary
import com.tuapp.tabatatrainer.util.laps.SessionDeletion
import com.tuapp.tabatatrainer.util.laps.SessionLapSummaryModel
import com.tuapp.tabatatrainer.util.laps.StrideBin
import com.tuapp.tabatatrainer.util.laps.StrideSpeedBins
import com.tuapp.tabatatrainer.util.sport.RideSport
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/** Carpeta del registro en bruto de la sesión (spec 008, R13): ruta completa y tamaño en bytes. */
data class RawLogInfo(val path: String, val sizeBytes: Long)

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    private val sessionDao: SessionDao,
    private val sensorReadingDao: SensorReadingDao,
    private val gpsDao: GpsDao,
    private val rawLogExporter: RawLogExporter,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _session = MutableStateFlow<WorkoutSessionEntity?>(null)
    val session: StateFlow<WorkoutSessionEntity?> = _session.asStateFlow()

    private val _readings = MutableStateFlow<List<SensorReadingEntity>>(emptyList())
    val readings: StateFlow<List<SensorReadingEntity>> = _readings.asStateFlow()

    private val _gpsPoints = MutableStateFlow<List<GpsPointEntity>>(emptyList())
    val gpsPoints: StateFlow<List<GpsPointEntity>> = _gpsPoints.asStateFlow()

    private val _laps = MutableStateFlow<List<LapEntity>>(emptyList())
    val laps: StateFlow<List<LapEntity>> = _laps.asStateFlow()

    /**
     * Spec 010, fase A (R4): una muestra por segundo de la sesión (puntos GPS + lecturas), calculada una sola vez
     * al abrirla. `null` si no es Ruta Libre o tiene menos de 2 puntos GPS (RF-4.1): entonces no hay tarjeta.
     */
    private val _gaitSamples = MutableStateFlow<List<GaitSample>?>(null)

    /** Nivel del selector de la tarjeta; empieza en Normal y no se guarda (RF-4.2) */
    private val _gaitSensitivity = MutableStateFlow(GaitSensitivity.NORMAL)
    val gaitSensitivity: StateFlow<GaitSensitivity> = _gaitSensitivity.asStateFlow()

    /** Tramos con la sensibilidad elegida; se recalculan al cambiarla, sin guardarse (RF-4.2, RF-4.6) */
    val gaitSummary: StateFlow<GaitSummary?> = combine(_gaitSamples, _gaitSensitivity) { samples, sensitivity ->
        samples?.let { GaitSummary.build(it, sensitivity) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setGaitSensitivity(sensitivity: GaitSensitivity) {
        _gaitSensitivity.value = sensitivity
    }

    /**
     * Spec 011, R4: deporte de la sesión (guardado o, en rutas antiguas, por su cadencia; RF-2.2). `null` en Tabata,
     * que se pinta como hoy.
     */
    private val _sport = MutableStateFlow<RideSport?>(null)
    val sport: StateFlow<RideSport?> = _sport.asStateFlow()

    /**
     * Spec 011, R10: tarjeta «Tramos en bici». [bikeHasGps] = false si la serie sale solo de las lecturas (spinning,
     * RF-10.3). El criterio empieza en Velocidad y no se guarda (RF-10.1); la sensibilidad es la de la tarjeta.
     */
    private val _bikeHasGps = MutableStateFlow(true)
    val bikeHasGps: StateFlow<Boolean> = _bikeHasGps.asStateFlow()

    private val _bikeCriterion = MutableStateFlow(BikeCardFormatter.DEFAULT_CRITERION)
    val bikeCriterion: StateFlow<BikeLapMode> = _bikeCriterion.asStateFlow()

    fun setBikeCriterion(criterion: BikeLapMode) {
        if (criterion.classifier != null) _bikeCriterion.value = criterion
    }

    /** Tramos en bici con el criterio y la sensibilidad elegidos; null si la sesión no es en bici o no hay serie */
    val bikeSummary: StateFlow<GaitSummary?> =
        combine(_gaitSamples, _gaitSensitivity, _bikeCriterion, _sport) { samples, sensitivity, criterion, sport ->
            val classifier = criterion.classifier
            if (sport != RideSport.BIKE || samples == null || classifier == null) null
            else GaitSummary.build(samples, sensitivity, classifier)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** `null` si la sesión no tiene carpeta de registro en bruto: entonces no se muestra nada (R13). */
    private val _rawLog = MutableStateFlow<RawLogInfo?>(null)
    val rawLog: StateFlow<RawLogInfo?> = _rawLog.asStateFlow()

    fun loadSession(sessionId: String) {
        viewModelScope.launch {
            _session.value = sessionDao.getSessionById(sessionId)
            _sport.value = _session.value?.let { RideSport.ofLegacy(it.activityType, it.sport, it.avgCadence) }
            _readings.value = sensorReadingDao.getReadingsForSessionSync(sessionId)
            _gpsPoints.value = gpsDao.getPointsForSessionSync(sessionId)
            _laps.value = gpsDao.getLapsForSessionSync(sessionId)
            val points = _gpsPoints.value
            val readings = _readings.value
            val isRide = _session.value?.activityType == RideSport.ACTIVITY_FREE_RIDE
            // Spec 011, RF-10.3: en bici sin GPS (spinning) la serie sale solo de las lecturas
            val fromReadings = isRide && points.size < 2 && _sport.value == RideSport.BIKE
            _bikeHasGps.value = !fromReadings
            _gaitSamples.value = when {
                isRide && points.size >= 2 ->
                    withContext(Dispatchers.Default) { GaitSeriesBuilder.build(points, readings) }.takeIf { it.isNotEmpty() }
                fromReadings ->
                    withContext(Dispatchers.Default) { GaitSeriesBuilder.buildFromReadings(readings) }.takeIf { it.isNotEmpty() }
                else -> null
            }
            _rawLog.value = withContext(Dispatchers.IO) {
                rawLogExporter.sessionDir(sessionId)
                    ?.takeIf { it.isDirectory }
                    ?.let { RawLogInfo(it.absolutePath, rawLogExporter.sizeBytes(sessionId)) }
            }
        }
    }

    /**
     * Zip de la carpeta en la caché (`rawlog_<id>.zip`), borrando antes los viejos (R13). `null` si no hay
     * carpeta o falla.
     */
    suspend fun buildRawLogZip(): File? {
        val id = _session.value?.id ?: return null
        return withContext(Dispatchers.IO) { rawLogExporter.exportZip(id, appContext.cacheDir) }
    }

    fun deleteSession(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _session.value?.let { session ->
                SessionDeletion.deleteWithChildren(
                    deleteLaps = { gpsDao.deleteLapsForSession(session.id) },
                    deleteGpsPoints = { gpsDao.deletePointsForSession(session.id) },
                    deleteSensorReadings = { sensorReadingDao.deleteReadingsForSession(session.id) },
                    deleteRawLog = { withContext(Dispatchers.IO) { rawLogExporter.delete(session.id) } },
                    deleteSession = { sessionDao.deleteSession(session) }
                )
                onDeleted()
            }
        }
    }

    fun updateNotes(notes: String) {
        viewModelScope.launch {
            _session.value?.let { session ->
                val updated = session.copy(notes = notes)
                sessionDao.updateSession(updated)
                _session.value = updated
            }
        }
    }

    fun updateRating(rating: Int) {
        viewModelScope.launch {
            _session.value?.let { session ->
                val updated = session.copy(rating = rating)
                sessionDao.updateSession(updated)
                _session.value = updated
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    sessionId: String,
    onBack: () -> Unit,
    viewModel: SessionDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val applicationContext = context.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val session by viewModel.session.collectAsState()
    val readings by viewModel.readings.collectAsState()
    val gpsPoints by viewModel.gpsPoints.collectAsState()
    val laps by viewModel.laps.collectAsState()
    val rawLog by viewModel.rawLog.collectAsState()
    val gaitSummary by viewModel.gaitSummary.collectAsState()
    val gaitSensitivity by viewModel.gaitSensitivity.collectAsState()
    val sport by viewModel.sport.collectAsState()
    val bikeSummary by viewModel.bikeSummary.collectAsState()
    val bikeCriterion by viewModel.bikeCriterion.collectAsState()
    val bikeHasGps by viewModel.bikeHasGps.collectAsState()
    // Spec 011, RF-4.1 / RF-6.1: en bici sin pasos ni zancada; Tabata (sin deporte) y a pie, como hoy
    val showSteps = sport?.showsSteps ?: true

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showNotesDialog by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var isZippingRawLog by remember { mutableStateOf(false) }

    LaunchedEffect(sessionId) {
        viewModel.loadSession(sessionId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalle de Sesión") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showNotesDialog = true }) {
                        Icon(Icons.Default.Edit, "Editar notas")
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, "Eliminar")
                    }
                }
            )
        }
    ) { padding ->
        session?.let { sess ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Cabecera con fecha y duración
                SessionHeader(session = sess, sport = sport)

                Spacer(modifier = Modifier.height(16.dp))

                // Métricas principales (HR + Cadencia)
                MetricsGrid(session = sess, readings = readings, showSteps = showSteps)

                // Métricas GPS (si hay datos)
                val distance = sess.totalDistanceMeters
                if (sess.gpsEnabled && distance != null && distance > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    GpsMetricsGrid(session = sess)
                }

                // Spec 009, R4: zancada según la velocidad (solo tramos con pasos suficientes)
                val strideBins = remember(sess.strideBySpeed) {
                    StrideSpeedBins.visible(StrideSpeedBins.decode(sess.strideBySpeed))
                }
                if (showSteps && strideBins.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    StrideBySpeedCard(strideBins)
                }

                // Spec 010, R4: tramos andando / corriendo (solo Ruta Libre con al menos 2 puntos GPS).
                // Spec 011, RF-4.2: en bici no sale; en su lugar, «Tramos en bici» (R10)
                gaitSummary?.takeIf { sport != RideSport.BIKE }?.let { summary ->
                    Spacer(modifier = Modifier.height(16.dp))
                    GaitSegmentsCard(
                        summary = summary,
                        sensitivity = gaitSensitivity,
                        onSensitivityChange = viewModel::setGaitSensitivity
                    )
                }
                bikeSummary?.takeIf { sport == RideSport.BIKE }?.let { summary ->
                    Spacer(modifier = Modifier.height(16.dp))
                    BikeSegmentsCard(
                        summary = summary,
                        hasGps = bikeHasGps,
                        criterion = bikeCriterion,
                        onCriterionChange = viewModel::setBikeCriterion,
                        sensitivity = gaitSensitivity,
                        onSensitivityChange = viewModel::setGaitSensitivity
                    )
                }

                // Resumen por vuelta manual (solo si hubo)
                // Spec 011, RF-4.4: en bici velocidad media y cadencia en rpm
                val manualSummaries = remember(laps, sport) {
                    SessionLapSummaryModel.from(laps, sport = sport ?: RideSport.FOOT)
                }
                if (manualSummaries.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    ManualLapsSummaryCard(manualSummaries)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Gráfico de HR
                if (readings.isNotEmpty()) {
                    HeartRateChart(
                        session = sess,
                        readings = readings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Configuración del entrenamiento
                WorkoutConfigCard(session = sess)

                Spacer(modifier = Modifier.height(16.dp))

                // === BOTONES DE EXPORTACIÓN ===
                ExportCard(
                    session = sess,
                    readings = readings,
                    gpsPoints = gpsPoints,
                    isExporting = isExporting,
                    onExportExcel = {
                        // Ejecutar en coroutine para evitar bloqueos y manejar errores mejor
                        coroutineScope.launch {
                            try {
                                isExporting = true
                                val file = ExportUtils.exportToExcel(applicationContext, sess, readings, gpsPoints, laps)
                                isExporting = false
                                if (file != null) {
                                    // Usar context de actividad para el share (necesita UI)
                                    ExportUtils.shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                } else {
                                    Toast.makeText(context, "Error al exportar Excel", Toast.LENGTH_SHORT).show()
                                }
                            } catch (e: Exception) {
                                isExporting = false
                                Log.e("SessionDetail", "Error exportando Excel: ${e.message}", e)
                                Toast.makeText(context, "Error al exportar: ${e.localizedMessage ?: e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onExportGpx = {
                        if (gpsPoints.isNotEmpty()) {
                            // Ejecutar en coroutine para evitar bloqueos y manejar errores mejor
                            coroutineScope.launch {
                                try {
                                    isExporting = true
                                    val file = ExportUtils.exportToGpx(applicationContext, sess, gpsPoints)
                                    isExporting = false
                                    if (file != null) {
                                        // Usar context de actividad para el share (necesita UI)
                                        ExportUtils.shareFile(context, file, "application/gpx+xml")
                                    } else {
                                        Toast.makeText(context, "Error al exportar GPX", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (e: Exception) {
                                    isExporting = false
                                    Log.e("SessionDetail", "Error exportando GPX: ${e.message}", e)
                                    Toast.makeText(context, "Error al exportar: ${e.localizedMessage ?: e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        } else {
                            Toast.makeText(context, "No hay datos GPS para exportar", Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                // Registro en bruto (spec 008, R13): solo si la sesión tiene carpeta
                rawLog?.let { info ->
                    Spacer(modifier = Modifier.height(16.dp))
                    RawLogCard(
                        info = info,
                        isZipping = isZippingRawLog,
                        onShare = {
                            coroutineScope.launch {
                                isZippingRawLog = true
                                val zip = viewModel.buildRawLogZip()
                                isZippingRawLog = false
                                if (zip != null) {
                                    ExportUtils.shareFile(context, zip, "application/zip")
                                } else {
                                    Toast.makeText(context, "Error al crear el zip", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Rating
                RatingCard(
                    currentRating = sess.rating,
                    onRatingChange = { viewModel.updateRating(it) }
                )
                
                // Notas
                sess.notes?.let { notes ->
                    if (notes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        NotesCard(notes = notes)
                    }
                }
            }
        } ?: run {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }

    // Diálogo de eliminar
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("¿Eliminar sesión?") },
            text = { Text("Esta acción no se puede deshacer. Se eliminarán todos los datos incluyendo GPS.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSession { onBack() }
                        showDeleteDialog = false
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Diálogo de notas
    if (showNotesDialog) {
        var notesText by remember { mutableStateOf(session?.notes ?: "") }

        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            title = { Text("Notas") },
            text = {
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Añade notas sobre el entrenamiento...") },
                    minLines = 3
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateNotes(notesText)
                        showNotesDialog = false
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotesDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SessionHeader(session: WorkoutSessionEntity, sport: RideSport?) {
    val dateFormat = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("es"))
    val timeFormat = SimpleDateFormat("HH:mm", Locale("es"))

    val durationMinutes = session.endTime?.let { end ->
        ((end - session.startTime) / 1000 / 60).toInt()
    } ?: 0

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = dateFormat.format(Date(session.startTime)).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inicio: ${timeFormat.format(Date(session.startTime))}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )

                Text(
                    text = "Duración: $durationMinutes min",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Estado completado
                if (session.isCompleted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${session.completedRounds}/${session.totalRounds} rondas",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }
                
                // Indicador GPS
                if (session.gpsEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFF2196F3),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "GPS",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF2196F3)
                        )
                    }
                }

                // Deporte de la ruta (spec 011, RF-4.5, D13); Tabata (null) no lo enseña
                sport?.let { rideSport ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (rideSport == RideSport.BIKE) {
                                Icons.AutoMirrored.Filled.DirectionsBike
                            } else {
                                Icons.AutoMirrored.Filled.DirectionsWalk
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = rideSport.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricsGrid(
    session: WorkoutSessionEntity,
    readings: List<SensorReadingEntity>,
    showSteps: Boolean = true
) {
    // Calcular métricas solo desde el primer dato válido de cada sensor
    val hr1ValidReadings = readings.mapNotNull { it.heartRate?.takeIf { it > 0 } }
    val hr2ValidReadings = readings.mapNotNull { it.heartRate2?.takeIf { it > 0 } }
    val cadenceValidReadings = readings.mapNotNull { it.cadence?.takeIf { it > 0f } }
    
    // Calcular promedios y máximos desde los datos válidos.
    // Si la sesión no tiene lecturas por segundo (p.ej. rutas antiguas), usar los valores guardados en la sesión.
    val avgHr1 = if (hr1ValidReadings.isNotEmpty()) hr1ValidReadings.average().toInt() else session.avgHeartRate
    val maxHr1 = if (hr1ValidReadings.isNotEmpty()) hr1ValidReadings.max() else session.maxHeartRate
    val avgHr2 = if (hr2ValidReadings.isNotEmpty()) hr2ValidReadings.average().toInt() else session.avgHeartRate2
    val maxHr2 = if (hr2ValidReadings.isNotEmpty()) hr2ValidReadings.max() else session.maxHeartRate2
    val avgCadence = if (cadenceValidReadings.isNotEmpty()) cadenceValidReadings.average().toFloat() else session.avgCadence
    
    // Primera fila: HR1, HR1 Máx, Cadencia
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricCard(
            icon = Icons.Default.Favorite,
            label = "HR1",
            value = avgHr1?.toString() ?: "--",
            unit = "bpm",
            color = Color(0xFFE91E63),
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            icon = Icons.AutoMirrored.Filled.TrendingUp,
            label = "HR1 Máx",
            value = maxHr1?.toString() ?: "--",
            unit = "bpm",
            color = Color(0xFFE91E63),
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            icon = Icons.AutoMirrored.Filled.DirectionsBike,
            label = "Cadencia",
            value = avgCadence?.let { String.format("%.0f", it) } ?: "--",
            unit = "rpm",
            color = Color(0xFF9C27B0),
            modifier = Modifier.weight(1f)
        )
    }

    // Segunda fila: HR2, HR2 Máx. Solo si hubo segunda persona (spec 007, R7.3)
    if (HeartRateCardPolicy.hasHr2(hr2ValidReadings, session.avgHeartRate2, session.maxHeartRate2)) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                icon = Icons.Default.Favorite,
                label = "HR2",
                value = avgHr2?.toString() ?: "--",
                unit = "bpm",
                color = Color(0xFF00BCD4),
                modifier = Modifier.weight(1f)
            )

            MetricCard(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                label = "HR2 Máx",
                value = maxHr2?.toString() ?: "--",
                unit = "bpm",
                color = Color(0xFF00BCD4),
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Tercera fila: podómetro (pasos, zancada media = distancia GPS / pasos, pasos/min). En bici no sale (RF-4.1)
    session.totalSteps?.takeIf { showSteps }?.let { steps ->
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricCard(
                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                label = "Pasos",
                value = steps.toString(),
                unit = "",
                color = Color(0xFF8BC34A),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                label = "Zancada",
                value = session.avgStrideM?.let { String.format("%.2f", it) } ?: "--",
                unit = "m",
                color = Color(0xFF8BC34A),
                modifier = Modifier.weight(1f)
            )
            MetricCard(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                label = "Pasos/min",
                value = session.avgStepCadence?.let { String.format("%.0f", it) } ?: "--",
                unit = "ppm",
                color = Color(0xFF8BC34A),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GpsMetricsGrid(session: WorkoutSessionEntity) {
    val distance = session.totalDistanceMeters
    val avgSpeed = session.avgSpeedKmh
    val maxSpeed = session.maxSpeedKmh
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricCard(
            icon = Icons.Default.Route,
            label = "Distancia",
            value = distance?.let { String.format("%.2f", it / 1000f) } ?: "--",
            unit = "km",
            color = Color(0xFF4CAF50),
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            icon = Icons.Default.Speed,
            label = "Vel. Media",
            value = avgSpeed?.let { String.format("%.1f", it) } ?: "--",
            unit = "km/h",
            color = Color(0xFFFF9800),
            modifier = Modifier.weight(1f)
        )

        MetricCard(
            icon = Icons.Default.RocketLaunch,
            label = "Vel. Máx",
            value = maxSpeed?.let { String.format("%.1f", it) } ?: "--",
            unit = "km/h",
            color = Color(0xFFFF5722),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ExportCard(
    session: WorkoutSessionEntity,
    readings: List<SensorReadingEntity>,
    gpsPoints: List<GpsPointEntity>,
    isExporting: Boolean,
    onExportExcel: () -> Unit,
    onExportGpx: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Exportar",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Botón Excel (habilitado si hay lecturas O si es FreeRide con GPS)
                Button(
                    onClick = onExportExcel,
                    enabled = !isExporting && (readings.isNotEmpty() || (session.activityType == "FREE_RIDE" && gpsPoints.isNotEmpty())),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.TableChart, null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Excel")
                    }
                }

                // Botón GPX (solo si hay GPS)
                Button(
                    onClick = onExportGpx,
                    enabled = !isExporting && gpsPoints.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2196F3)
                    )
                ) {
                    Icon(Icons.Default.Map, null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GPX")
                }
            }

            if (gpsPoints.isEmpty() && session.gpsEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No hay datos GPS grabados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RawLogCard(
    info: RawLogInfo,
    isZipping: Boolean,
    onShare: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Registro bruto",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = info.path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tamaño: ${RawLogExporter.formatSize(info.sizeBytes)}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onShare,
                enabled = !isZipping,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isZipping) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Compartir registro bruto")
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = color.copy(alpha = 0.1f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = color
                )
                Text(
                    text = " $unit",
                    fontSize = 12.sp,
                    color = color.copy(alpha = 0.7f)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeartRateChart(
    session: WorkoutSessionEntity,
    readings: List<SensorReadingEntity>,
    modifier: Modifier = Modifier
) {
    val sessionStartTime = session.startTime
    val sessionEndTime = session.endTime ?: (readings.maxOfOrNull { it.timestamp } ?: sessionStartTime)
    val totalTimeRange = (sessionEndTime - sessionStartTime).coerceAtLeast(1000L)
    
    // Crear lista completa de todos los readings con valores (0 si no hay dato)
    val allReadingsWithTime = readings.map { reading ->
        Triple(
            reading.timestamp,
            reading.heartRate?.takeIf { it > 0 } ?: 0,
            reading.heartRate2?.takeIf { it > 0 } ?: 0
        )
    }
    
    // Encontrar el primer timestamp válido para cada sensor
    val hr1FirstValidTime = readings.firstOrNull { it.heartRate != null && it.heartRate > 0 }?.timestamp
    val hr2FirstValidTime = readings.firstOrNull { it.heartRate2 != null && it.heartRate2 > 0 }?.timestamp
    
    // Encontrar el rango de valores HR (solo de valores válidos > 0)
    val allHr1Values = readings.mapNotNull { it.heartRate?.takeIf { it > 0 } }
    val allHr2Values = readings.mapNotNull { it.heartRate2?.takeIf { it > 0 } }
    val allHrValues = (allHr1Values + allHr2Values)
    val maxHr = if (allHrValues.isNotEmpty()) allHrValues.max() else 180
    val minHr = if (allHrValues.isNotEmpty()) allHrValues.min() else 60
    val hrRange = (maxHr - minHr).coerceAtLeast(20)

    if (allReadingsWithTime.isEmpty()) return

    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Frecuencia Cardíaca",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))

                // Dibujar HR1 - desde inicio de sesión, 0 hasta primer dato válido
                val path1 = Path()
                val bridge1 = Path()   // reconexiones tras pérdida de señal (punteado)
                var path1Started = false
                var inGap1 = false
                var lastX1 = 0f; var lastY1 = 0f

                allReadingsWithTime.forEach { (timestamp, hr1, _) ->
                    if (hr1 <= 0 || hr1FirstValidTime == null || timestamp < hr1FirstValidTime) {
                        if (path1Started) inGap1 = true // hueco tras datos: se puenteará al reconectar
                        return@forEach
                    }
                    val normalizedTime = ((timestamp - sessionStartTime).toFloat() / totalTimeRange) * size.width
                    val y = size.height - ((hr1 - minHr).toFloat() / hrRange * size.height).coerceIn(0f, size.height)
                    when {
                        !path1Started -> { path1.moveTo(normalizedTime, y); path1Started = true }
                        inGap1 -> { bridge1.moveTo(lastX1, lastY1); bridge1.lineTo(normalizedTime, y); path1.moveTo(normalizedTime, y) }
                        else -> path1.lineTo(normalizedTime, y)
                    }
                    lastX1 = normalizedTime; lastY1 = y; inGap1 = false
                }

                if (path1Started) {
                    drawPath(path = bridge1, color = Color(0xFFE91E63).copy(alpha = 0.5f), style = Stroke(width = 3f, pathEffect = dashEffect))
                    drawPath(path = path1, color = Color(0xFFE91E63), style = Stroke(width = 3f))
                }

                // Dibujar HR2 - desde inicio de sesión, 0 hasta primer dato válido
                val path2 = Path()
                val bridge2 = Path()
                var path2Started = false
                var inGap2 = false
                var lastX2 = 0f; var lastY2 = 0f

                allReadingsWithTime.forEach { (timestamp, _, hr2) ->
                    if (hr2 <= 0 || hr2FirstValidTime == null || timestamp < hr2FirstValidTime) {
                        if (path2Started) inGap2 = true // hueco tras datos: se puenteará al reconectar
                        return@forEach
                    }
                    val normalizedTime = ((timestamp - sessionStartTime).toFloat() / totalTimeRange) * size.width
                    val y = size.height - ((hr2 - minHr).toFloat() / hrRange * size.height).coerceIn(0f, size.height)
                    when {
                        !path2Started -> { path2.moveTo(normalizedTime, y); path2Started = true }
                        inGap2 -> { bridge2.moveTo(lastX2, lastY2); bridge2.lineTo(normalizedTime, y); path2.moveTo(normalizedTime, y) }
                        else -> path2.lineTo(normalizedTime, y)
                    }
                    lastX2 = normalizedTime; lastY2 = y; inGap2 = false
                }

                if (path2Started) {
                    drawPath(path = bridge2, color = Color(0xFF00BCD4).copy(alpha = 0.5f), style = Stroke(width = 3f, pathEffect = dashEffect))
                    drawPath(path = path2, color = Color(0xFF00BCD4), style = Stroke(width = 3f))
                }
            }
        }
    }
}

@Composable
private fun ManualLapsSummaryCard(summaries: List<ManualLapSummary>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Vueltas manuales (${summaries.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            summaries.forEach { lap ->
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Flag,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(lap.title, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                lap.items.chunked(3).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        rowItems.forEach { item ->
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.value, fontWeight = FontWeight.SemiBold)
                                Text(
                                    item.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        // Relleno para que la última fila no estire sus celdas
                        repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * Spec 010, R4: tramos andando / corriendo / parado calculados al abrir la sesión (no se guardan).
 * Selector de sensibilidad (RF-4.2), resumen por actividad (RF-4.3), una fila por tramo (RF-4.4) y aviso si la
 * sesión no tiene pasos guardados (RF-4.5). Los textos salen de [GaitCardFormatter].
 */
@Composable
private fun GaitSegmentsCard(
    summary: GaitSummary,
    sensitivity: GaitSensitivity,
    onSensitivityChange: (GaitSensitivity) -> Unit
) {
    val rows = remember(summary) { summary.segments.map { GaitCardFormatter.row(it, summary.hasSteps) } }
    val lines = remember(summary) { summary.totals.map { GaitCardFormatter.summaryLine(it) } }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = GaitCardFormatter.TITLE,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GaitSensitivity.values().forEach { level ->
                    FilterChip(
                        selected = level == sensitivity,
                        onClick = { onSensitivityChange(level) },
                        label = { Text(GaitCardFormatter.label(level)) }
                    )
                }
            }
            if (!summary.hasSteps) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    GaitCardFormatter.NO_STEPS_WARNING,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            lines.forEach { line ->
                Text(line, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 2.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            val headers = buildList {
                addAll(listOf("", "Tiempo", "Distancia", "Ritmo", "Pulso"))
                if (summary.hasSteps) add("ppm")
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                headers.forEachIndexed { i, header ->
                    Text(
                        header,
                        modifier = if (i == 0) Modifier.width(28.dp) else Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Letra más pequeña: hasta 6 columnas tienen que caber a lo ancho del móvil
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(row.icon, modifier = Modifier.width(28.dp))
                        Text(row.duration, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Text(row.distance, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(row.pace, modifier = Modifier.weight(1f))
                        Text(row.hr, modifier = Modifier.weight(1f))
                        row.spm?.let { Text(it, modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * Spec 011, R10: tramos en bici calculados al abrir la sesión (no se guardan). Selector Velocidad / Cadencia y
 * sensibilidad (RF-10.1), resumen por actividad y una fila por tramo (RF-10.2). Por Velocidad sin GPS, solo el aviso
 * (RF-10.3). Los textos salen de [BikeCardFormatter].
 */
@Composable
private fun BikeSegmentsCard(
    summary: GaitSummary,
    hasGps: Boolean,
    criterion: BikeLapMode,
    onCriterionChange: (BikeLapMode) -> Unit,
    sensitivity: GaitSensitivity,
    onSensitivityChange: (GaitSensitivity) -> Unit
) {
    val showsSegments = BikeCardFormatter.showsSegments(criterion, hasGps)
    val rows = remember(summary, hasGps) { summary.segments.map { BikeCardFormatter.row(it, hasGps) } }
    val lines = remember(summary, hasGps) { summary.totals.map { BikeCardFormatter.summaryLine(it, hasGps) } }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = BikeCardFormatter.TITLE,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BikeCardFormatter.CRITERIA.forEach { option ->
                    FilterChip(
                        selected = option == criterion,
                        onClick = { onCriterionChange(option) },
                        label = { Text(option.label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GaitSensitivity.values().forEach { level ->
                    FilterChip(
                        selected = level == sensitivity,
                        onClick = { onSensitivityChange(level) },
                        label = { Text(GaitCardFormatter.label(level)) }
                    )
                }
            }
            if (!showsSegments) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    BikeCardFormatter.NO_GPS_SPEED_WARNING,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                lines.forEach { line ->
                    Text(line, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 2.dp))
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    BikeCardFormatter.headers(hasGps).forEachIndexed { i, header ->
                        Text(
                            header,
                            modifier = if (i == 0) Modifier.width(28.dp) else Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                    rows.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(row.icon, modifier = Modifier.width(28.dp))
                            Text(row.duration, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            row.distance?.let { Text(it, modifier = Modifier.weight(1f), maxLines = 1) }
                            row.speed?.let { Text(it, modifier = Modifier.weight(1f)) }
                            Text(row.hr, modifier = Modifier.weight(1f))
                            Text(row.rpm, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** Spec 009, RF-4.4: una fila por tramo de velocidad: zancada, pasos y tiempo. */
@Composable
private fun StrideBySpeedCard(bins: List<StrideBin>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Zancada según velocidad",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Velocidad", "Zancada", "Pasos", "Tiempo").forEach { header ->
                    Text(
                        header,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            bins.forEach { bin ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("${bin.lowKmh}–${bin.highKmh} km/h", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(String.format(Locale.getDefault(), "%.2f m", bin.strideM), modifier = Modifier.weight(1f))
                    Text("${bin.steps}", modifier = Modifier.weight(1f))
                    Text(
                        String.format(Locale.getDefault(), "%d:%02d", bin.seconds / 60, bin.seconds % 60),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkoutConfigCard(session: WorkoutSessionEntity) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Configuración",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ConfigItem("Calent.", "${session.warmupSeconds}s", Color(0xFFFFA726))
                ConfigItem("Trabajo", "${session.workSeconds}s", Color(0xFF4CAF50))
                ConfigItem("Descanso", "${session.restSeconds}s", Color(0xFFF44336))
                ConfigItem("Rondas", "${session.totalRounds}", Color(0xFF2196F3))
            }
        }
    }
}

@Composable
private fun ConfigItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RatingCard(
    currentRating: Int,
    onRatingChange: (Int) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Calificación del Esfuerzo",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row {
                (1..5).forEach { rating ->
                    Icon(
                        imageVector = if (rating <= currentRating) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Rating $rating",
                        tint = if (rating <= currentRating) Color(0xFFFFC107) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { onRatingChange(rating) }
                    )
                }
            }
        }
    }
}

@Composable
fun NotesCard(notes: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Notas",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = notes, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
