package com.tuapp.tabatatrainer.data.steps

import android.util.Log
import com.tuapp.tabatatrainer.data.local.BikeMinuteDao
import com.tuapp.tabatatrainer.data.local.SensorReadingDao
import com.tuapp.tabatatrainer.data.local.StepMinuteDao
import com.tuapp.tabatatrainer.util.steps.BikeMinute
import com.tuapp.tabatatrainer.util.steps.DailyActivitySummary
import com.tuapp.tabatatrainer.util.steps.DailySteps
import com.tuapp.tabatatrainer.util.steps.StepMinute
import javax.inject.Inject
import javax.inject.Singleton

/** Spec 020, plan §3 (spec 021, plan §4): foto de los pasos de hoy */
data class DailyStepsSnapshot(
    /** Pasos caminando (podómetro propio, sin los minutos con pedaleo); null con el podómetro apagado y sin pasos hoy */
    val phoneSteps: Long?,
    val bikeSteps: Long,
    val total: Long,
    val goal: Int,
) {
    val progress: Float get() = DailySteps.progress(total, goal)
}

@Singleton
class DailyStepsRepository @Inject constructor(
    private val settings: DailyStepsSettings,
    private val pedometer: PedometerSettings,
    private val stepMinuteDao: StepMinuteDao,
    private val sensorReadingDao: SensorReadingDao,
    private val bikeMinuteDao: BikeMinuteDao,
) {
    /**
     * Caminando y bici salen de [DailyActivitySummary.compute] (spec 021, plan §4): la misma regla para la franja,
     * el widget, el aviso del podómetro y la pantalla «Pasos de hoy». Health Connect ya no entra (P1).
     * [log] = false para el servicio del podómetro, que la pide cada minuto.
     */
    suspend fun today(nowMs: Long = System.currentTimeMillis(), log: Boolean = true): DailyStepsSnapshot {
        val dayStart = DailySteps.startOfDay(nowMs)

        val minutes = runCatching {
            stepMinuteDao.getBetween(dayStart, nowMs + 1).map { StepMinute(it.minuteStartMs, it.steps) }
        }.onFailure { Log.e(TAG, "👣 No se pudieron leer los pasos de hoy", it) }.getOrDefault(emptyList())

        val cadence = runCatching {
            sensorReadingDao.getCadenceReadingsBetween(dayStart, nowMs + 1)
                .map { DailySteps.CadenceSample(it.sessionId, it.timestampMs, it.rpm) }
        }.onFailure { Log.e(TAG, "🚴 No se pudo leer la cadencia de hoy", it) }.getOrDefault(emptyList())

        // Spec 023: vueltas sin sesión (cadenciómetro escuchado por el podómetro)
        val freeBike = runCatching {
            bikeMinuteDao.getBetween(dayStart, nowMs + 1).map { BikeMinute(it.minuteStartMs, it.revolutions) }
        }.onFailure { Log.e(TAG, "🚴 No se pudieron leer las vueltas sin sesión de hoy", it) }.getOrDefault(emptyList())

        val summary = DailyActivitySummary.compute(
            stepMinutes = minutes,
            cadence = cadence,
            rides = emptyList(),
            body = DailyActivitySummary.Body(null, null, null, null),
            measuredStrideM = null,
            dayStartMs = dayStart,
            nowMs = nowMs,
            freeBikeMinutes = freeBike,
        )
        val enabled = pedometer.enabled.value
        val phone = if (!enabled && minutes.isEmpty()) null else summary.walkingSteps
        val bike = summary.bikeSteps
        val goal = settings.goal.value
        val total = DailySteps.total(phone, bike)
        if (log) Log.d(TAG, "👣 Hoy: caminando=$phone bici=$bike total=$total minutos=${minutes.size} sinSesión=${freeBike.size} podómetro=$enabled")
        return DailyStepsSnapshot(phone, bike, total, goal)
    }

    private companion object { const val TAG = "DailySteps" }
}
