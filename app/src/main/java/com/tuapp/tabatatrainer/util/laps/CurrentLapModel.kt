package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import com.tuapp.tabatatrainer.util.sport.RideSport
import java.util.Locale

/**
 * Textos ya formateados de la vuelta manual en curso (ventana 3, spec 006 RF-8.7).
 * A pie, [pace] es el ritmo y [steps] los pasos. En bici (spec 011, RF-3.2) [pace] es la velocidad media de la vuelta
 * y [steps] su velocidad máxima, con sus etiquetas y unidades en [paceLabel]/[paceUnit] y [stepsLabel]/[stepsUnit].
 */
data class CurrentLapView(
    val pace: String,            // "5:30" | "24.3" (bici) | "--"
    val steps: String,           // "412" | "31.0" (bici) | "--"
    val cadenceValue: String,    // "171" | "--"
    val cadenceUnit: String,     // "ppm" | "rpm"
    val elevation: String,       // "8" | "--"
    val cadenceLabel: String = "Pasos/min",   // "Cadencia" con cadenciómetro | "Pasos/min" sin él (spec 007 R7.2)
    val paceLabel: String = "Ritmo vuelta",
    val paceUnit: String = "min/km",
    val stepsLabel: String = "Pasos",
    val stepsUnit: String = ""
)

/**
 * Resumen de la última vuelta manual cerrada. A pie: tiempo, ritmo, FC y pasos. En bici (spec 011, RF-3.3): tiempo,
 * velocidad media (km/h), FC y cadencia (rpm), con sus etiquetas y unidades.
 */
data class LastManualLap(
    val label: String,   // "M2"
    val time: String,
    val pace: String,
    val heartRate: String,
    val steps: String,
    val paceLabel: String = "Ritmo",
    val paceUnit: String = "",
    val stepsLabel: String = "Pasos",
    val stepsUnit: String = ""
)

/**
 * Qué muestra la ventana 3 de la vuelta en curso. Sin Android: los números entran por parámetro.
 * Sin dato → "--", nunca 0 (RF-7.6). La cadencia en ppm es la de ESTA vuelta (pasos ÷ minutos de la vuelta);
 * si el sensor de bici está emitiendo se muestra su cadencia en rpm, y nunca se mezclan las dos (RF-7.5).
 * En bici (spec 011, RF-3.2, RF-6.1) no hay ritmo ni pasos: velocidad media y máxima de la vuelta, y la cadencia
 * siempre en rpm («--» si no se pedalea).
 */
object CurrentLapModel {

    const val NO_DATA = "--"

    /** Antes de estos mínimos el ritmo y la cadencia de la vuelta bailan demasiado para ser útiles */
    const val MIN_METERS_FOR_PACE = 10f
    const val MIN_SECONDS_FOR_CADENCE = 10

    fun of(
        lapSeconds: Int,
        lapMeters: Float,
        lapSteps: Int?,
        lapElevationGainM: Float?,
        cadenceActive: Boolean,
        cadenceRpm: Float,
        locale: Locale = Locale.getDefault(),
        sport: RideSport = RideSport.FOOT,
        lapMaxSpeedKmh: Float = 0f
    ): CurrentLapView {
        val elevation = lapElevationGainM?.let { String.format(locale, "%.0f", it) } ?: NO_DATA
        if (sport == RideSport.BIKE) {
            val avgKmh = if (lapMeters >= MIN_METERS_FOR_PACE) LapRowFormatter.speedKmh(lapMeters, lapSeconds) else null
            return CurrentLapView(
                pace = LapRowFormatter.formatSpeed(avgKmh, locale),
                steps = LapRowFormatter.formatSpeed(lapMaxSpeedKmh.takeIf { it > 0f }, locale),
                cadenceValue = if (cadenceActive) String.format(locale, "%.0f", cadenceRpm) else NO_DATA,
                cadenceUnit = "rpm",
                elevation = elevation,
                cadenceLabel = "Cadencia",
                paceLabel = "Vel. media vuelta",
                paceUnit = "km/h",
                stepsLabel = "Vel. máx vuelta",
                stepsUnit = "km/h"
            )
        }
        val paceSec = if (lapMeters >= MIN_METERS_FOR_PACE) {
            PaceCalculator.secPerKm(lapSeconds, lapMeters)?.takeIf { it <= LapRowFormatter.MAX_LAP_PACE_SEC_PER_KM }
        } else {
            null
        }
        val ppm = if (lapSeconds >= MIN_SECONDS_FOR_CADENCE) {
            LapBlockMetrics.cadencePpm(lapSteps, lapSeconds, CadenceSource.PEDOMETER)
        } else {
            null
        }
        return CurrentLapView(
            pace = PaceCalculator.format(paceSec),
            steps = lapSteps?.toString() ?: NO_DATA,
            cadenceValue = if (cadenceActive) String.format(locale, "%.0f", cadenceRpm) else ppm?.toString() ?: NO_DATA,
            cadenceUnit = if (cadenceActive) "rpm" else "ppm",
            elevation = elevation,
            cadenceLabel = if (cadenceActive) "Cadencia" else "Pasos/min"
        )
    }

    /** Última vuelta MANUAL cerrada (la de mayor orden global), o null si aún no hay ninguna */
    fun lastManual(
        laps: List<LapData>,
        locale: Locale = Locale.getDefault(),
        sport: RideSport = RideSport.FOOT
    ): LastManualLap? {
        val lap = laps.filter { it.type == LapType.MANUAL }.maxByOrNull { it.number } ?: return null
        val cells = LapTableModel.rows(listOf(lap), locale).single().cells
        fun at(header: String) = cells[LapTableModel.SCROLL_HEADERS.indexOf(header)]
        if (sport == RideSport.BIKE) {
            val duration = lap.endTimeSeconds - lap.startTimeSeconds
            return LastManualLap(
                label = at("Tipo"),
                time = at("Tiempo"),
                pace = LapRowFormatter.formatSpeed(LapRowFormatter.speedKmh(lap.distanceMeters, duration), locale),
                heartRate = at("FC"),
                steps = LapRowFormatter.bikeCadence(lap),
                paceLabel = "Vel. media",
                paceUnit = "km/h",
                stepsLabel = "Cadencia",
                stepsUnit = "rpm"
            )
        }
        return LastManualLap(
            label = at("Tipo"),
            time = at("Tiempo"),
            pace = at("Ritmo"),
            heartRate = at("FC"),
            steps = at("Pasos")
        )
    }
}
