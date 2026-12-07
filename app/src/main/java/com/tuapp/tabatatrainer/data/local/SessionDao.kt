package com.tuapp.tabatatrainer.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Spec 019, plan §2: una sesión es visible (Historial, Inicio, estadísticas, sugerencia de FC máx) si no está en la
 * papelera y no es un tramo de «Seguir esta salida» sin unir. Toda consulta que liste o resuma sesiones lo lleva.
 */
const val VISIBLE_SESSION = "deletedAt IS NULL AND continuesSessionId IS NULL"

@Dao
interface SessionDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: WorkoutSessionEntity)
    
    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)
    
    @Delete
    suspend fun deleteSession(session: WorkoutSessionEntity)
    
    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: String): WorkoutSessionEntity?
    
    @Query("SELECT * FROM workout_sessions WHERE $VISIBLE_SESSION ORDER BY startTime DESC")
    fun getAllSessions(): Flow<List<WorkoutSessionEntity>>
    
    @Query("SELECT * FROM workout_sessions WHERE $VISIBLE_SESSION ORDER BY startTime DESC LIMIT :limit")
    fun getRecentSessions(limit: Int = 10): Flow<List<WorkoutSessionEntity>>
    
    @Query("SELECT * FROM workout_sessions WHERE isCompleted = 1 AND $VISIBLE_SESSION ORDER BY startTime DESC")
    fun getCompletedSessions(): Flow<List<WorkoutSessionEntity>>
    
    // Estadísticas
    @Query("SELECT AVG(avgHeartRate) FROM workout_sessions WHERE avgHeartRate IS NOT NULL AND $VISIBLE_SESSION")
    suspend fun getAverageHeartRateAllTime(): Float?
    
    @Query("SELECT MAX(maxHeartRate) FROM workout_sessions WHERE $VISIBLE_SESSION")
    suspend fun getMaxHeartRateEver(): Int?
    
    @Query("SELECT COUNT(*) FROM workout_sessions WHERE isCompleted = 1 AND $VISIBLE_SESSION")
    suspend fun getCompletedSessionsCount(): Int
    
    @Query("""
        SELECT COUNT(*) FROM workout_sessions 
        WHERE startTime >= :startOfDay AND startTime < :endOfDay AND $VISIBLE_SESSION
    """)
    suspend fun getSessionsCountForDay(startOfDay: Long, endOfDay: Long): Int

    /**
     * Spec 012, RF-2.3: la sesión con el pulso máximo más alto (HR1 o HR2) hasta [upToBpm], con su fecha. Solo
     * lectura, sin cambiar el esquema. Null si no hay sesiones con pulso.
     */
    @Query("""
        SELECT bpm, startTimeMs FROM (
            SELECT MAX(COALESCE(maxHeartRate, 0), COALESCE(maxHeartRate2, 0)) AS bpm, startTime AS startTimeMs
            FROM workout_sessions
            WHERE $VISIBLE_SESSION
        )
        WHERE bpm > 0 AND bpm <= :upToBpm
        ORDER BY bpm DESC, startTimeMs DESC
        LIMIT 1
    """)
    suspend fun getHighestRecordedHeartRate(upToBpm: Int): HighestHeartRateRow?

    // --- Papelera (spec 019, plan §2) ---

    /** Sesiones en la papelera, la última mandada primero */
    @Query("SELECT * FROM workout_sessions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun getTrash(): Flow<List<WorkoutSessionEntity>>

    /**
     * A la papelera. Quita también el enlace de tramo (`continuesSessionId`): un tramo en la papelera con enlace no
     * saldría ni en el Historial ni en la Papelera.
     */
    @Query("UPDATE workout_sessions SET deletedAt = :nowMs, continuesSessionId = NULL WHERE id = :sessionId")
    suspend fun moveToTrash(sessionId: String, nowMs: Long)

    /** Recuperar de la papelera */
    @Query("UPDATE workout_sessions SET deletedAt = NULL WHERE id = :sessionId")
    suspend fun restore(sessionId: String)

    /** Las que llevan en la papelera desde antes de [limitMs] (`TrashPolicy.expiryLimit`): se borran de verdad */
    @Query("SELECT * FROM workout_sessions WHERE deletedAt IS NOT NULL AND deletedAt < :limitMs")
    suspend fun getExpiredTrash(limitMs: Long): List<WorkoutSessionEntity>
}

/** Fila de [SessionDao.getHighestRecordedHeartRate] (spec 012). */
data class HighestHeartRateRow(val bpm: Int, val startTimeMs: Long)

@Dao
interface SensorReadingDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: SensorReadingEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadings(readings: List<SensorReadingEntity>)
    
    @Query("SELECT * FROM sensor_readings WHERE sessionId = :sessionId ORDER BY timestamp")
    fun getReadingsForSession(sessionId: String): Flow<List<SensorReadingEntity>>
    
    @Query("SELECT * FROM sensor_readings WHERE sessionId = :sessionId ORDER BY timestamp")
    suspend fun getReadingsForSessionSync(sessionId: String): List<SensorReadingEntity>
    
    @Query("""
        SELECT AVG(heartRate) FROM sensor_readings 
        WHERE sessionId = :sessionId AND heartRate IS NOT NULL
    """)
    suspend fun getAvgHeartRate(sessionId: String): Float?
    
    @Query("""
        SELECT MAX(heartRate) FROM sensor_readings 
        WHERE sessionId = :sessionId AND heartRate IS NOT NULL
    """)
    suspend fun getMaxHeartRate(sessionId: String): Int?
    
    @Query("""
        SELECT MIN(heartRate) FROM sensor_readings 
        WHERE sessionId = :sessionId AND heartRate IS NOT NULL AND heartRate > 0
    """)
    suspend fun getMinHeartRate(sessionId: String): Int?
    
    @Query("""
        SELECT AVG(cadence) FROM sensor_readings 
        WHERE sessionId = :sessionId AND cadence IS NOT NULL
    """)
    suspend fun getAvgCadence(sessionId: String): Float?
    
    @Query("""
        SELECT MAX(cadence) FROM sensor_readings 
        WHERE sessionId = :sessionId AND cadence IS NOT NULL
    """)
    suspend fun getMaxCadence(sessionId: String): Float?
    
    @Query("DELETE FROM sensor_readings WHERE sessionId = :sessionId")
    suspend fun deleteReadingsForSession(sessionId: String)

    /**
     * Spec 020, plan §3: lecturas entre [fromMs] y [toMs] de las sesiones fuera de la papelera que tuvieron pedaleo en
     * ese rango (todas sus filas, con y sin cadencia, para medir bien el tiempo entre lecturas). Un tramo de «Seguir
     * esta salida» aún sin unir también cuenta: es pedaleo real y sus lecturas no están en otra sesión. Solo lectura.
     */
    @Query("""
        SELECT r.sessionId AS sessionId, r.timestamp AS timestampMs, r.cadence AS rpm
        FROM sensor_readings r
        JOIN workout_sessions s ON s.id = r.sessionId
        WHERE r.timestamp >= :fromMs AND r.timestamp < :toMs
          AND s.deletedAt IS NULL
          AND r.sessionId IN (
              SELECT DISTINCT sessionId FROM sensor_readings
              WHERE timestamp >= :fromMs AND timestamp < :toMs AND cadence > 0
          )
        ORDER BY r.sessionId, r.timestamp
    """)
    suspend fun getCadenceReadingsBetween(fromMs: Long, toMs: Long): List<CadenceReadingRow>
}

/** Fila de [SensorReadingDao.getCadenceReadingsBetween] (spec 020). */
data class CadenceReadingRow(val sessionId: String, val timestampMs: Long, val rpm: Float?)
