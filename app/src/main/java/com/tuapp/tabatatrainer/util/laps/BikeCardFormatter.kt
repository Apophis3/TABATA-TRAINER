package com.tuapp.tabatatrainer.util.laps

import java.util.Locale

/** Una fila de la tarjeta «Tramos en bici», ya con los textos (RF-10.2). Sin GPS, [distance] y [speed] son null. */
data class BikeRowModel(
    val icon: String,
    val duration: String,
    val distance: String?,
    val speed: String?,
    val hr: String,
    val rpm: String
)

/**
 * Spec 011, R10 (`plan.md` §8 bis): textos de la tarjeta «Tramos en bici» del detalle. Sin Android: la pantalla solo
 * pinta lo que sale de aquí (constitución, punto 2). Los tramos los da [GaitSummary] con el clasificador de bici.
 */
object BikeCardFormatter {

    const val TITLE = "Tramos en bici"

    /** RF-10.3: por Velocidad sin GPS no hay tramos que enseñar */
    const val NO_GPS_SPEED_WARNING = "Sin GPS: usa Cadencia"

    /** Criterios del selector, en este orden; empieza en Velocidad (RF-10.1) */
    val CRITERIA = listOf(BikeLapMode.SPEED, BikeLapMode.CADENCE)
    val DEFAULT_CRITERION = BikeLapMode.SPEED

    /** Por Velocidad sin GPS (spinning) la tarjeta solo enseña el aviso (RF-10.3) */
    fun showsSegments(criterion: BikeLapMode, hasGps: Boolean): Boolean = hasGps || criterion != BikeLapMode.SPEED

    /** Cabeceras de las columnas, en el orden de [BikeRowModel]; sin GPS, sin distancia ni velocidad */
    fun headers(hasGps: Boolean): List<String> =
        if (hasGps) listOf("", "Tiempo", "Distancia", "km/h", "Pulso", "rpm")
        else listOf("", "Tiempo", "Pulso", "rpm")

    /**
     * «🚴 Rodando · 3 tramos · 22:10 · 8,40 km»; sin GPS, sin la distancia; las paradas, como en la tarjeta a pie:
     * «⏸ Parado · 3 · 1:40».
     */
    fun summaryLine(total: GaitKindTotal, hasGps: Boolean, locale: Locale = Locale.getDefault()): String {
        if (total.kind == GaitKind.STOPPED || hasGps) return GaitCardFormatter.summaryLine(total, locale)
        val head = "${GaitCardFormatter.icon(total.kind)} ${GaitCardFormatter.name(total.kind)}"
        val count = "${total.count} ${if (total.count == 1) "tramo" else "tramos"}"
        return "$head · $count · ${GaitCardFormatter.duration(total.durationSec)}"
    }

    /** RF-10.2: duración, distancia, velocidad media (km/h), pulso medio y cadencia media (rpm) */
    fun row(stats: GaitSegmentStats, hasGps: Boolean, locale: Locale = Locale.getDefault()): BikeRowModel {
        val seg = stats.segment
        return BikeRowModel(
            icon = GaitCardFormatter.icon(seg.kind),
            duration = GaitCardFormatter.duration(seg.durationSec),
            distance = if (hasGps) GaitCardFormatter.km(seg.distanceM, locale) else null,
            speed = if (hasGps) LapRowFormatter.formatSpeed(speedOf(seg), locale) else null,
            hr = stats.avgHr?.toString() ?: LapRowFormatter.NO_DATA,
            rpm = stats.avgBikeCadence?.toString() ?: LapRowFormatter.NO_DATA
        )
    }

    /** Velocidad media del tramo; null si es una parada o mide menos de [GaitSegment.MIN_PACE_METERS] */
    private fun speedOf(seg: GaitSegment): Float? =
        if (seg.kind == GaitKind.STOPPED || seg.distanceM < GaitSegment.MIN_PACE_METERS) null
        else LapRowFormatter.speedKmh(seg.distanceM, seg.durationSec)
}
