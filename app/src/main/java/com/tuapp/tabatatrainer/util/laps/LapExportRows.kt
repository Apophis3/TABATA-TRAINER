package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.data.local.LapEntity
import com.tuapp.tabatatrainer.util.sport.RideSport

/** Fila de la hoja "Laps" del Excel, ya calculada a partir de una vuelta persistida (spec 006, RF-P2) */
data class LapExportRow(
    val order: Int,                 // orden global (AUTO y MANUAL mezcladas)
    val type: LapType,
    val typeLabel: String,          // "Auto" | "Manual" | "Actividad · Corriendo" (spec 010, RF-6.7)
    val typeNumber: Int,            // número dentro de su serie
    val durationSeconds: Int,
    val distanceMeters: Double,
    val avgSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val avgHeartRate: Int?,
    val maxHeartRate: Int?,
    val avgCadence: Float?,
    val steps: Int?
)

/**
 * Convierte las vueltas guardadas en filas de exportación. El tipo sale SIEMPRE del `type` persistido:
 * ya no se deduce de la distancia (antes: 900–1100 m = auto).
 *
 * En bici (spec 011, RF-4.4, RF-6.1): sin columna «Pasos» (la hoja ya lleva la velocidad media en km/h y no tiene
 * ritmo) y la cadencia es solo la del cadenciómetro en rpm (`BIKE_SENSOR` y > 0); sin ella, null. A pie, igual que
 * antes.
 */
object LapExportRows {

    /** Cabeceras de la hoja «Laps» a pie, en el orden de las celdas */
    val HEADERS = listOf(
        "Lap #", "Tipo", "Nº en su serie", "Tiempo (s)", "Distancia (m)", "Distancia (km)",
        "Vel. Media (km/h)", "Vel. Máx (km/h)", "HR Media", "HR Máx", "Cadencia Media (rpm)", "Pasos"
    )

    /** En bici, las mismas sin «Pasos» (la última) */
    val BIKE_HEADERS = HEADERS.dropLast(1)

    fun headers(sport: RideSport): List<String> = if (sport.showsSteps) HEADERS else BIKE_HEADERS

    fun from(laps: List<LapEntity>, sport: RideSport = RideSport.FOOT): List<LapExportRow> =
        laps.sortedBy { it.lapNumber }.map { lap ->
            val type = typeOf(lap.type)
            val bike = sport == RideSport.BIKE
            LapExportRow(
                order = lap.lapNumber,
                type = type,
                typeLabel = typeLabel(type, lap.label),
                typeNumber = lap.typeNumber,
                durationSeconds = LapDuration.secondsOf(lap),
                distanceMeters = (lap.endDistanceMeters - lap.startDistanceMeters).coerceAtLeast(0f).toDouble(),
                avgSpeedKmh = lap.avgSpeedKmh.toDouble(),
                maxSpeedKmh = lap.maxSpeedKmh.toDouble(),
                avgHeartRate = lap.avgHeartRate,
                maxHeartRate = lap.maxHeartRate,
                avgCadence = if (bike) bikeCadence(lap) else lap.avgCadence,
                steps = if (bike) null else lap.steps
            )
        }

    /** Cadencia del cadenciómetro de la vuelta (rpm); null si no viene del sensor de bici o es 0 */
    private fun bikeCadence(lap: LapEntity): Float? =
        lap.avgCadence?.takeIf { lap.cadenceSource == CadenceSource.BIKE_SENSOR.name && it > 0f }

    /** Valor desconocido (fila de una versión futura o corrupta) → MANUAL, que es el valor por defecto de la columna */
    fun typeOf(raw: String): LapType = LapType.values().firstOrNull { it.name == raw } ?: LapType.MANUAL

    /** `lap_records.label` (spec 010) → actividad; null si no hay o no se reconoce */
    fun kindOf(raw: String?): GaitKind? = GaitKind.values().firstOrNull { it.name == raw }

    /** «Auto», «Manual» o, en la serie de actividad, «Actividad · Corriendo» («Actividad» si falta la actividad) */
    fun typeLabel(type: LapType, rawLabel: String?): String = when (type) {
        LapType.AUTO -> "Auto"
        LapType.MANUAL -> "Manual"
        LapType.ACTIVITY -> kindOf(rawLabel)?.let { "Actividad · ${GaitCardFormatter.name(it)}" } ?: "Actividad"
    }
}
