package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import com.tuapp.tabatatrainer.util.sport.RideSport
import java.util.Locale

/**
 * Fila de la tabla de la ventana 4 (spec 006, R8). [order] es la columna fija (nº global) y [cells] las 9 columnas
 * que se desplazan en horizontal, en el orden de [LapTableModel.SCROLL_HEADERS].
 */
data class LapTableRow(
    val order: Int,
    val style: LapRowStyle,
    val cells: List<String>
)

/**
 * Qué muestra cada celda de la tabla de vueltas. Sin Android: lo que se pinta se decide aquí.
 * - 10 columnas: nº (fija) · tipo · km · tiempo · ritmo · FC · FC máx · pasos · cadencia · desnivel (RF-8.1).
 * - Dato ausente → "--", nunca 0 (RF-7.6). Ritmo con la misma regla que la lista ([LapRowFormatter]).
 * - Cadencia: pasos ÷ minutos de ESA vuelta (ppm); con sensor de bici (rpm ≠ ppm) se muestra la cadencia del sensor
 *   con su unidad, nunca ppm (RF-7.5).
 * - Estilo AUTO tenue / MANUAL negrita / ACTIVITY cian sale del tipo (RF-5.2), igual que en la lista; la etiqueta
 *   de una ACTIVITY es el icono de su actividad («🏃2», spec 010, RF-6.7).
 */
object LapTableModel {

    const val NO_DATA = "--"
    const val FIXED_HEADER = "#"

    /** Cabeceras de las columnas que se desplazan en horizontal (la columna nº va aparte, fija) */
    val SCROLL_HEADERS = listOf("Tipo", "Km", "Tiempo", "Ritmo", "FC", "FC máx", "Pasos", "Cadencia", "Desnivel +")

    /**
     * En bici (spec 011, RF-3.3): ritmo → velocidad media y pasos → velocidad máxima de la vuelta, en km/h. La
     * cadencia ya tiene su columna (rpm). Mismo número de columnas y en el mismo sitio que [SCROLL_HEADERS]; los
     * títulos son cortos para caber en el ancho de las columnas de ritmo y pasos.
     */
    val BIKE_SCROLL_HEADERS = listOf("Tipo", "Km", "Tiempo", "Vel.", "FC", "FC máx", "V. máx", "Cadencia", "Desnivel +")

    fun headers(sport: RideSport): List<String> = if (sport == RideSport.BIKE) BIKE_SCROLL_HEADERS else SCROLL_HEADERS

    /** Total de columnas incluida la fija */
    val COLUMN_COUNT: Int get() = 1 + SCROLL_HEADERS.size

    /** La más reciente primero (igual que la lista de la ventana 3) */
    fun rows(
        laps: List<LapData>,
        locale: Locale = Locale.getDefault(),
        sport: RideSport = RideSport.FOOT
    ): List<LapTableRow> =
        laps.sortedByDescending { it.number }.map { rowOf(it, locale, sport) }

    private fun rowOf(lap: LapData, locale: Locale, sport: RideSport): LapTableRow {
        val duration = lap.endTimeSeconds - lap.startTimeSeconds
        val base = LapRowFormatter.format(lap.type, lap.typeNumber, lap.distanceMeters, duration, locale, lap.label)
        val bike = sport == RideSport.BIKE
        return LapTableRow(
            order = lap.number,
            style = base.style,
            cells = listOf(
                base.label,
                base.distanceKm,
                base.time,
                if (bike) LapRowFormatter.formatSpeed(LapRowFormatter.speedKmh(lap.distanceMeters, duration), locale)
                else base.pace,
                if (lap.avgHeartRate > 0) "${lap.avgHeartRate}" else NO_DATA,
                if (lap.maxHeartRate > 0) "${lap.maxHeartRate}" else NO_DATA,
                if (bike) LapRowFormatter.formatSpeed(lap.maxSpeedKmh.takeIf { it > 0f }, locale)
                else lap.steps?.toString() ?: NO_DATA,
                if (bike) bikeCadenceCell(lap) else cadenceCell(lap, duration),
                lap.elevationGain?.let { String.format(locale, "%.0f", it) } ?: NO_DATA
            )
        )
    }

    /** En bici la cadencia es solo la del sensor, nunca ppm del podómetro (RF-6.1) */
    private fun bikeCadenceCell(lap: LapData): String =
        LapRowFormatter.bikeCadence(lap).let { if (it == NO_DATA) it else "$it rpm" }

    private fun cadenceCell(lap: LapData, duration: Int): String =
        if (lap.cadenceSource == CadenceSource.BIKE_SENSOR) {
            if (lap.avgCadence > 0f) "${Math.round(lap.avgCadence)} rpm" else NO_DATA
        } else {
            LapBlockMetrics.cadencePpm(lap.steps, duration, lap.cadenceSource)?.let { "$it ppm" } ?: NO_DATA
        }
}
