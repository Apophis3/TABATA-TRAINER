package com.tuapp.tabatatrainer.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

/** Spec 021 (plan §2): pasos del podómetro propio por minuto */
@Dao
abstract class StepMinuteDao {

    /**
     * Suma [steps] al minuto [minuteStartMs] (lo crea si no está). Dos sentencias en vez de UPSERT: Android 8–10
     * traen un SQLite sin `ON CONFLICT … DO UPDATE`. Probado con `specs/021-own-pedometer/herramientas/`.
     */
    @Transaction
    open suspend fun addSteps(minuteStartMs: Long, steps: Long) {
        insertEmptyMinute(minuteStartMs)
        incrementSteps(minuteStartMs, steps)
    }

    @Query("INSERT OR IGNORE INTO step_minutes (minuteStartMs, steps) VALUES (:minuteStartMs, 0)")
    abstract suspend fun insertEmptyMinute(minuteStartMs: Long)

    @Query("UPDATE step_minutes SET steps = steps + :steps WHERE minuteStartMs = :minuteStartMs")
    abstract suspend fun incrementSteps(minuteStartMs: Long, steps: Long)

    /** Minutos con pasos entre [fromMs] (incluido) y [toMs] (excluido), en orden */
    @Query("SELECT * FROM step_minutes WHERE minuteStartMs >= :fromMs AND minuteStartMs < :toMs ORDER BY minuteStartMs")
    abstract suspend fun getBetween(fromMs: Long, toMs: Long): List<StepMinuteEntity>
}
