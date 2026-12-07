package com.tuapp.tabatatrainer.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import com.tuapp.tabatatrainer.data.local.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copia automática de la base en `Documentos/TabataTrainer/Copias/` (spec 017, D1 a D4, RF-1, RF-2 y RF-5;
 * `plan.md` §2). Sin Room nuevo: lee la base de Room tal cual.
 *
 * - Ámbito propio (vive con el proceso, no con los servicios): la copia sigue aunque el servicio se pare al guardar.
 * - [requestBackup] espera [SETTLE_MS] (que acaben los últimos `insert` de GPS, lecturas y vueltas) y junta las
 *   peticiones seguidas en una sola copia. [backupNow] la hace ya (botón de Ajustes, T-03).
 * - Una copia cada vez ([mutex]). Todo en `Dispatchers.IO`.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val requests = Channel<String>(Channel.CONFLATED)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _status = MutableStateFlow(readStatus())
    val status: StateFlow<BackupStatus> = _status.asStateFlow()

    init {
        scope.launch {
            for (reason in requests) {
                delay(SETTLE_MS)
                // Lo que haya llegado durante la espera va en esta misma copia
                val last = generateSequence { requests.tryReceive().getOrNull() }.lastOrNull() ?: reason
                backupNow(last)
            }
        }
    }

    /** RF-1: tras guardar una sesión. No bloquea a quien llama. */
    fun requestBackup(reason: String) {
        requests.trySend(reason)
    }

    /** Hace la copia ahora (espera si hay otra en curso) */
    suspend fun backupNow(reason: String): BackupResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val result = try {
                doBackup()
            } catch (e: Exception) {
                BackupResult.Failed(e.message ?: e.javaClass.simpleName)
            }
            when (result) {
                is BackupResult.Done -> {
                    Log.d(TAG, "💾 Copia hecha: ${result.fileName} (${result.sessions} sesiones, " +
                        "${result.bytes / 1024} KB; $reason)")
                    saveOk(result)
                }
                is BackupResult.Failed -> {
                    Log.e(TAG, "💾 Copia fallida: ${result.reason} ($reason)")
                    saveError(result.reason)
                }
                BackupResult.Unsupported -> Log.d(TAG, "💾 Sin copia automática: necesita Android 10 o superior")
            }
            result
        }
    }

    private fun doBackup(): BackupResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return BackupResult.Unsupported
        val dir = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }
        val tmp = File(dir, "copia.db")
        try {
            snapshotTo(tmp)
            val (version, sessions) = readCopy(tmp)
            val now = System.currentTimeMillis()
            val name = BackupName.format(now, version)
            writeToDocuments(tmp, name)
            cleanOldCopies(now)
            return BackupResult.Done(name, sessions, tmp.length())
        } finally {
            tmp.delete()
            File(tmp.path + "-journal").delete()
        }
    }

    /**
     * D3: foto coherente de la base sin cerrarla. Android 11+ (SQLite ≥ 3.27): `VACUUM INTO`, que lee en una sola
     * transacción aunque Room use WAL. Android 10: se vuelca el WAL y se copia el archivo.
     */
    private fun snapshotTo(tmp: File) {
        tmp.delete()
        val db = database.openHelper.writableDatabase
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            db.execSQL("VACUUM INTO ?", arrayOf<Any?>(tmp.absolutePath))
        } else {
            db.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
            context.getDatabasePath(DB_NAME).inputStream().use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            }
        }
    }

    /** Versión del esquema y número de sesiones de la copia */
    private fun readCopy(tmp: File): Pair<Int, Int> {
        SQLiteDatabase.openDatabase(tmp.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            val version = db.version
            val sessions = db.rawQuery("SELECT COUNT(*) FROM workout_sessions", null)
                .use { if (it.moveToFirst()) it.getInt(0) else 0 }
            return version to sessions
        }
    }

    /** D1: MediaStore, `IS_PENDING` mientras se escribe; si falla, se borra la entrada a medias */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToDocuments(tmp: File, name: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME)
            put(MediaStore.MediaColumns.RELATIVE_PATH, BackupName.FOLDER)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection(), values) ?: error("MediaStore no creó el archivo")
        try {
            val out = resolver.openOutputStream(uri) ?: error("No se pudo abrir el archivo de la copia")
            out.use { o -> tmp.inputStream().use { it.copyTo(o) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    /** D4 / RF-2: borra las copias propias que sobran (las de otra instalación no se ven: spec, casos límite) */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun cleanOldCopies(nowMs: Long) {
        val resolver = context.contentResolver
        val copies = mutableListOf<Pair<Long, BackupName>>()
        resolver.query(
            collection(),
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
            arrayOf(BackupName.FOLDER),
            null
        )?.use { c ->
            while (c.moveToNext()) {
                val parsed = BackupName.parse(c.getString(1) ?: continue) ?: continue
                copies += c.getLong(0) to parsed
            }
        }
        val toDelete = BackupRetention.toDelete(copies, { it.second.timeMs }, nowMs)
        toDelete.forEach { (id, _) ->
            runCatching { resolver.delete(ContentUris.withAppendedId(collection(), id), null, null) }
                .onFailure { Log.w(TAG, "💾 No se pudo borrar una copia vieja: ${it.message}") }
        }
        if (toDelete.isNotEmpty()) Log.d(TAG, "💾 Copias viejas borradas: ${toDelete.size} (quedan ${copies.size - toDelete.size})")
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun collection(): Uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    private fun readStatus() = BackupStatus(
        lastOkMs = prefs.getLong(KEY_OK_MS, 0L).takeIf { it > 0 },
        lastFile = prefs.getString(KEY_FILE, null),
        lastSessions = prefs.getInt(KEY_SESSIONS, -1).takeIf { it >= 0 },
        lastErrorMs = prefs.getLong(KEY_ERROR_MS, 0L).takeIf { it > 0 },
        lastError = prefs.getString(KEY_ERROR, null),
        supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    )

    private fun saveOk(done: BackupResult.Done) {
        prefs.edit()
            .putLong(KEY_OK_MS, System.currentTimeMillis())
            .putString(KEY_FILE, done.fileName)
            .putInt(KEY_SESSIONS, done.sessions)
            .apply()
        _status.value = readStatus()
    }

    private fun saveError(reason: String) {
        prefs.edit().putLong(KEY_ERROR_MS, System.currentTimeMillis()).putString(KEY_ERROR, reason).apply()
        _status.value = readStatus()
    }

    companion object {
        private const val TAG = "BackupManager"
        private const val PREFS = "backup"
        private const val KEY_OK_MS = "last_ok_ms"
        private const val KEY_FILE = "last_file"
        private const val KEY_SESSIONS = "last_sessions"
        private const val KEY_ERROR_MS = "last_error_ms"
        private const val KEY_ERROR = "last_error"

        /** Nombre de la base de Room (`AppDatabase`) */
        private const val DB_NAME = "tabata_trainer_db"
        private const val CACHE_DIR = "backup"

        /** Genérico: MediaStore no toca la extensión `.db` */
        private const val MIME = "application/octet-stream"

        /** Espera tras guardar una sesión antes de copiar */
        const val SETTLE_MS = 5_000L
    }
}
