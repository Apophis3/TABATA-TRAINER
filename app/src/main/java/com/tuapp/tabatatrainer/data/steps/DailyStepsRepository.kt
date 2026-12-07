package com.tuapp.tabatatrainer.data.steps

import android.util.Log
import com.tuapp.tabatatrainer.data.local.SensorReadingDao
import com.tuapp.tabatatrainer.util.steps.DailySteps
import javax.inject.Inject
import javax.inject.Singleton

/** Spec 020, plan §3: foto de los pasos de hoy */
data class DailyStepsSnapshot(
    /** Pasos del móvil (Health Connect); null si no se pudieron leer ni hay cifra guardada de hoy */
    val phoneSteps: Long?,
    val bikeSteps: Long,
    val total: Long,
    val goal: Int,
    val status: HealthConnectSteps.Status,
) {
    val progress: Float get() = DailySteps.progress(total, goal)
}

@Singleton
class DailyStepsRepository @Inject constructor(
    private val healthConnect: HealthConnectSteps,
    private val settings: DailyStepsSettings,
    private val sensorReadingDao: SensorReadingDao,
) {
    suspend fun today(nowMs: Long = System.currentTimeMillis()): DailyStepsSnapshot {
        val dayStart = DailySteps.startOfDay(nowMs)
        val status = healthConnect.status()

        val read = if (status == HealthConnectSteps.Status.OK) healthConnect.readSteps(dayStart, nowMs + 1) else null
        if (read != null) settings.savePhoneSteps(dayStart, read)
        val phone = read ?: settings.cachedPhoneSteps(dayStart)

        val bike = runCatching {
            val rows = sensorReadingDao.getCadenceReadingsBetween(dayStart, nowMs + 1)
            DailySteps.bikeSteps(
                DailySteps.pedalRevolutions(rows.map { DailySteps.CadenceSample(it.sessionId, it.timestampMs, it.rpm) })
            )
        }.onFailure { Log.e(TAG, "🚴 No se pudo leer la cadencia de hoy", it) }.getOrDefault(0L)

        val goal = settings.goal.value
        val total = DailySteps.total(phone, bike)
        Log.d(TAG, "👣 Hoy: móvil=$phone${if (read == null && phone != null) " (guardada)" else ""} bici=$bike total=$total meta=$goal HC=$status")
        return DailyStepsSnapshot(phone, bike, total, goal, status)
    }

    private companion object { const val TAG = "DailySteps" }
}
