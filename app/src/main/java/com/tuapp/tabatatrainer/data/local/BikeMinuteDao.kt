package com.tuapp.tabatatrainer.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction

/** Spec 023 (plan §2): vueltas de pedal sin sesión por minuto */
@Dao
abstract class BikeMinuteDao {

    /**
     * Suma [revolutions] al minuto [minuteStartMs] (lo crea si no está). Dos sentencias en vez de UPSERT, como
     * `StepMinuteDao.addSteps`: Android 8–10 traen un SQLite sin `ON CONFLICT … DO UPDATE`. Probado con
     * `specs/023-bike-without-session/herramientas/`.
     */
    @Transaction
    open suspend fun addRevolutions(minuteStartMs: Long, revolutions: Long) {
        insertEmptyMinute(minuteStartMs)
        incrementRevolutions(minuteStartMs, revolutions)
    }

    @Query("INSERT OR IGNORE INTO bike_minutes (minuteStartMs, revolutions) VALUES (:minuteStartMs, 0)")
    abstract suspend fun insertEmptyMinute(minuteStartMs: Long)

    @Query("UPDATE bike_minutes SET revolutions = revolutions + :revolutions WHERE minuteStartMs = :minuteStartMs")
    abstract suspend fun incrementRevolutions(minuteStartMs: Long, revolutions: Long)

    /** Minutos con vueltas entre [fromMs] (incluido) y [toMs] (excluido), en orden */
    @Query("SELECT * FROM bike_minutes WHERE minuteStartMs >= :fromMs AND minuteStartMs < :toMs ORDER BY minuteStartMs")
    abstract suspend fun getBetween(fromMs: Long, toMs: Long): List<BikeMinuteEntity>
}
