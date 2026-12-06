package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import com.tuapp.tabatatrainer.util.sport.RideSport
import java.util.Locale

/**
 * Cadencia y desnivel ya formateados de la vuelta manual en curso (ventana 3). Desde la spec 016 (D1) ya no hay ritmo,
 * pasos ni velocidades media y máxima de la vuelta.
 */
data class CurrentLapView(
    val cadenceValue: String,    // "171" | "--"
    val cadenceUnit: String,     // "ppm" | "rpm"
    val elevation: String,       // "8" | "--"
    val cadenceLabel: String = "Pasos/min"   // "Cadencia" con cadenciómetro o en bici | "Pasos/min" sin él (spec 007 R7.2)
)

/**
 * Tipo de casilla de la ventana 3: la pantalla pone el color (spec 016, D2). Tiempo de la vuelta y total en un mismo
 * tono; distancia de la vuelta y total en otro.
 */
enum class LapCellKind { PLAIN, LAP_TIME, TOTAL_TIME, LAP_DISTANCE, TOTAL_DISTANCE, HR1, HR2 }

/** Una casilla de la ventana 3 (spec 016, D1) */
data class LapCell(val value: String, val unit: String, val label: String, val kind: LapCellKind = LapCellKind.PLAIN)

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
 * En bici (spec 011, RF-6.1) la cadencia siempre en rpm («--» si no se pedalea). Casillas: [cells] (spec 016).
 */
object CurrentLapModel {

    const val NO_DATA = "--"

    /** Antes de este mínimo la cadencia de la vuelta baila demasiado para ser útil */
    const val MIN_SECONDS_FOR_CADENCE = 10

    fun of(
        lapSeconds: Int,
        lapSteps: Int?,
        lapElevationGainM: Float?,
        cadenceActive: Boolean,
        cadenceRpm: Float,
        locale: Locale = Locale.getDefault(),
        sport: RideSport = RideSport.FOOT
    ): CurrentLapView {
        val elevation = lapElevationGainM?.let { String.format(locale, "%.0f", it) } ?: NO_DATA
        val rpm = if (cadenceActive) String.format(locale, "%.0f", cadenceRpm) else null
        if (sport == RideSport.BIKE) {
            return CurrentLapView(rpm ?: NO_DATA, "rpm", elevation, cadenceLabel = "Cadencia")
        }
        val ppm = if (lapSeconds >= MIN_SECONDS_FOR_CADENCE) {
            LapBlockMetrics.cadencePpm(lapSteps, lapSeconds, CadenceSource.PEDOMETER)
        } else {
            null
        }
        return CurrentLapView(
            cadenceValue = rpm ?: ppm?.toString() ?: NO_DATA,
            cadenceUnit = if (cadenceActive) "rpm" else "ppm",
            elevation = elevation,
            cadenceLabel = if (cadenceActive) "Cadencia" else "Pasos/min"
        )
    }

    /**
     * Spec 016, D1: casillas de la ventana 3 en orden de lectura, igual a pie y en bici: Tiempo vuelta, Tiempo total,
     * Distancia vuelta, Distancia total, Velocidad, HR1, HR2 (solo si [hr2] no es null, D4), cadencia y Desnivel +.
     * [hr1] / [hr2] a 0 o menos → «--». Velocidad «--» por debajo de [MIN_SPEED_KMH] (RF-3).
     */
    fun cells(
        lapSeconds: Int,
        totalSeconds: Int,
        lapMeters: Float,
        totalMeters: Float,
        speedKmh: Float,
        hr1: Int,
        hr2: Int?,
        lap: CurrentLapView,
        locale: Locale = Locale.getDefault()
    ): List<LapCell> {
        fun km(meters: Float) = String.format(locale, "%.2f", meters.coerceAtLeast(0f) / 1000f)
        fun bpm(hr: Int) = if (hr > 0) hr.toString() else NO_DATA
        return listOfNotNull(
            LapCell(formatDuration(lapSeconds), "", "Tiempo vuelta", LapCellKind.LAP_TIME),
            LapCell(formatDuration(totalSeconds), "", "Tiempo total", LapCellKind.TOTAL_TIME),
            LapCell(km(lapMeters), "km", "Distancia vuelta", LapCellKind.LAP_DISTANCE),
            LapCell(km(totalMeters), "km", "Distancia total", LapCellKind.TOTAL_DISTANCE),
            LapCell(
                if (speedKmh > MIN_SPEED_KMH) String.format(locale, "%.1f", speedKmh) else NO_DATA, "km/h", "Velocidad"
            ),
            LapCell(bpm(hr1), "bpm", "HR1", LapCellKind.HR1),
            hr2?.let { LapCell(bpm(it), "bpm", "HR2", LapCellKind.HR2) },
            LapCell(lap.cadenceValue, lap.cadenceUnit, lap.cadenceLabel),
            LapCell(lap.elevation, "m", "Desnivel +")
        )
    }

    /** Por debajo de esto la velocidad es ruido del GPS parado */
    const val MIN_SPEED_KMH = 0.5f

    /** "05:53" o, desde una hora, "1:05:53" */
    fun formatDuration(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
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
