package com.tuapp.tabatatrainer.data.local

import android.util.Log
import com.tuapp.tabatatrainer.rawlog.RawLogExporter
import com.tuapp.tabatatrainer.util.finish.TrashPolicy
import com.tuapp.tabatatrainer.util.laps.SessionDeletion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Papelera de 30 días (spec 019, D4 y P5; `plan.md` §2). Un único sitio para mandar a la papelera, recuperar y borrar
 * de verdad, de modo que Historial, Detalle, Papelera y la purga hagan exactamente lo mismo.
 *
 * - Borrar desde Historial o Detalle = [moveToTrash]; nada se borra en el acto.
 * - El borrado de verdad ([deleteForever]) solo desde la Papelera («Borrar ya») y en la purga al abrir la app
 *   ([purgeExpired]).
 */
@Singleton
class SessionTrash @Inject constructor(
    private val sessionDao: SessionDao,
    private val gpsDao: GpsDao,
    private val sensorReadingDao: SensorReadingDao,
    private val rawLogExporter: RawLogExporter
) {

    suspend fun moveToTrash(sessionId: String, nowMs: Long = System.currentTimeMillis()) {
        sessionDao.moveToTrash(sessionId, nowMs)
        Log.d(TAG, "🗑️ A la papelera $sessionId")
    }

    suspend fun restore(sessionId: String) {
        sessionDao.restore(sessionId)
        Log.d(TAG, "♻️ Recuperada de la papelera $sessionId")
    }

    /** Borrado de verdad, con todo lo que cuelga de la sesión (spec 006, RF-P2; spec 008, R14) */
    suspend fun deleteForever(session: WorkoutSessionEntity) {
        SessionDeletion.deleteWithChildren(
            deleteLaps = { gpsDao.deleteLapsForSession(session.id) },
            deleteGpsPoints = { gpsDao.deletePointsForSession(session.id) },
            deleteSensorReadings = { sensorReadingDao.deleteReadingsForSession(session.id) },
            deleteRawLog = { withContext(Dispatchers.IO) { rawLogExporter.delete(session.id) } },
            deleteSession = { sessionDao.deleteSession(session) }
        )
        Log.d(TAG, "🗑️ Borrada para siempre ${session.id}")
    }

    /** D4: al abrir la app, borra de verdad las que llevan más de 30 días en la papelera. Devuelve cuántas. */
    suspend fun purgeExpired(nowMs: Long = System.currentTimeMillis()): Int {
        val expired = sessionDao.getExpiredTrash(TrashPolicy.expiryLimit(nowMs))
        expired.forEach { deleteForever(it) }
        Log.d(TAG, "🧹 Purga de la papelera: ${expired.size} borradas")
        return expired.size
    }

    private companion object {
        const val TAG = "SessionTrash"
    }
}
