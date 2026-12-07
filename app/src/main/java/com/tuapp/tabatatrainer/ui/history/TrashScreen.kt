package com.tuapp.tabatatrainer.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.tabatatrainer.data.local.SessionDao
import com.tuapp.tabatatrainer.data.local.SessionTrash
import com.tuapp.tabatatrainer.data.local.WorkoutSessionEntity
import com.tuapp.tabatatrainer.util.finish.TrashPolicy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/** Papelera (spec 019, D4 y RF-4; `plan.md` §2): sesiones borradas o descartadas, 30 días para recuperarlas. */
@HiltViewModel
class TrashViewModel @Inject constructor(
    sessionDao: SessionDao,
    private val sessionTrash: SessionTrash
) : ViewModel() {

    val sessions: StateFlow<List<WorkoutSessionEntity>> = sessionDao
        .getTrash()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun restore(session: WorkoutSessionEntity) {
        viewModelScope.launch { sessionTrash.restore(session.id) }
    }

    fun deleteForever(session: WorkoutSessionEntity) {
        viewModelScope.launch { sessionTrash.deleteForever(session) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    onBack: () -> Unit,
    viewModel: TrashViewModel = hiltViewModel()
) {
    val sessions by viewModel.sessions.collectAsState()
    var toDelete by remember { mutableStateOf<WorkoutSessionEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Papelera", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { padding ->
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "La papelera está vacía",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Lo que borres se guarda aquí ${TrashPolicy.KEEP_DAYS} días",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            val now = remember(sessions) { System.currentTimeMillis() }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    TrashCard(
                        session = session,
                        nowMs = now,
                        onRestore = { viewModel.restore(session) },
                        onDelete = { toDelete = session }
                    )
                }
            }
        }
    }

    toDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("¿Borrar para siempre?") },
            text = { Text("Se borrarán todos sus datos, incluido el GPS. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteForever(session)
                    toDelete = null
                }) {
                    Text("Borrar ya", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun TrashCard(
    session: WorkoutSessionEntity,
    nowMs: Long,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es")).format(Date(session.startTime))
    val kind = if (session.activityType == TrashPolicy.FREE_RIDE) "Ruta libre" else "Tabata"
    val distance = session.totalDistanceMeters?.takeIf { it > 0f }?.let { String.format(Locale("es"), " · %.2f km", it / 1000f) } ?: ""
    val daysLeft = session.deletedAt?.let { TrashPolicy.daysLeft(it, nowMs) } ?: TrashPolicy.KEEP_DAYS

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(date, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "$kind$distance",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (daysLeft == 1) "Se borra en 1 día" else "Se borra en $daysLeft días",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDelete) {
                    Text("Borrar ya", color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(onClick = onRestore) {
                    Text("Recuperar")
                }
            }
        }
    }
}
