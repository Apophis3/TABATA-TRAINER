package com.tuapp.tabatatrainer.data.steps

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec 020, plan §3: pasos del móvil de hoy desde Health Connect (Samsung Health los vuelca ahí).
 * Cualquier fallo devuelve null: nunca rompe la app ni el widget.
 */
@Singleton
class HealthConnectSteps @Inject constructor(@ApplicationContext private val context: Context) {

    enum class Status { NOT_AVAILABLE, NEEDS_UPDATE, NO_PERMISSION, OK }

    private fun sdkStatus(): Int = runCatching { HealthConnectClient.getSdkStatus(context) }
        .getOrDefault(HealthConnectClient.SDK_UNAVAILABLE)

    private fun clientOrNull(): HealthConnectClient? =
        if (sdkStatus() == HealthConnectClient.SDK_AVAILABLE) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else null

    suspend fun status(): Status = when (sdkStatus()) {
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NEEDS_UPDATE
        HealthConnectClient.SDK_AVAILABLE ->
            if (grantedPermissions().contains(PERMISSION_READ_STEPS)) Status.OK else Status.NO_PERMISSION
        else -> Status.NOT_AVAILABLE
    }

    suspend fun grantedPermissions(): Set<String> = runCatching {
        clientOrNull()?.permissionController?.getGrantedPermissions()
    }.getOrNull() ?: emptySet()

    suspend fun hasBackgroundPermission(): Boolean = grantedPermissions().contains(PERMISSION_READ_IN_BACKGROUND)

    /** Pasos entre [fromMs] y [toMs] (Health Connect ya quita los repetidos entre apps). Null si no se puede leer. */
    suspend fun readSteps(fromMs: Long, toMs: Long): Long? {
        val client = clientOrNull() ?: return null
        return runCatching {
            val result = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(fromMs), Instant.ofEpochMilli(toMs)),
                )
            )
            result[StepsRecord.COUNT_TOTAL] ?: 0L
        }.onFailure { Log.w(TAG, "👣 No se pudieron leer los pasos de Health Connect: ${it.message}") }
            .getOrNull()
    }

    companion object {
        private const val TAG = "DailySteps"
        const val PERMISSION_READ_STEPS = "android.permission.health.READ_STEPS"
        const val PERMISSION_READ_IN_BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"
        val PERMISSIONS = setOf(PERMISSION_READ_STEPS, PERMISSION_READ_IN_BACKGROUND)
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    }
}
