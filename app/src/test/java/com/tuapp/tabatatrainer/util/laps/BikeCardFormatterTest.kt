package com.tuapp.tabatatrainer.util.laps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Spec 011, T-09: textos de la tarjeta «Tramos en bici» (R10) */
class BikeCardFormatterTest {

    private val es = Locale("es", "ES")

    private fun stats(kind: GaitKind, start: Int, end: Int, startM: Float, endM: Float, hr: Int? = 130, rpm: Int? = 82) =
        GaitSegmentStats(GaitSegment(kind, start, end, startM, endM), avgHr = hr, avgSpm = null, avgBikeCadence = rpm)

    @Test
    fun selector_starts_at_speed_and_offers_speed_and_cadence() {
        assertEquals(BikeLapMode.SPEED, BikeCardFormatter.DEFAULT_CRITERION)
        assertEquals(listOf("Velocidad", "Cadencia"), BikeCardFormatter.CRITERIA.map { it.label })
        assertEquals("Tramos en bici", BikeCardFormatter.TITLE)
    }

    @Test
    fun speed_without_gps_only_shows_the_warning() {
        assertFalse(BikeCardFormatter.showsSegments(BikeLapMode.SPEED, hasGps = false))
        assertTrue(BikeCardFormatter.showsSegments(BikeLapMode.CADENCE, hasGps = false))
        assertTrue(BikeCardFormatter.showsSegments(BikeLapMode.SPEED, hasGps = true))
        assertEquals("Sin GPS: usa Cadencia", BikeCardFormatter.NO_GPS_SPEED_WARNING)
    }

    @Test
    fun headers_drop_distance_and_speed_without_gps() {
        assertEquals(listOf("", "Tiempo", "Distancia", "km/h", "Pulso", "rpm"), BikeCardFormatter.headers(hasGps = true))
        assertEquals(listOf("", "Tiempo", "Pulso", "rpm"), BikeCardFormatter.headers(hasGps = false))
    }

    @Test
    fun row_has_duration_distance_speed_pulse_and_rpm() {
        // 3 km en 10 min = 18 km/h
        val row = BikeCardFormatter.row(stats(GaitKind.RIDE, 0, 600, 0f, 3000f), hasGps = true, locale = es)
        assertEquals(BikeRowModel("🚴", "10:00", "3,00 km", "18,0", "130", "82"), row)
    }

    @Test
    fun stops_and_very_short_segments_have_no_speed_and_missing_data_is_double_dash() {
        val stop = BikeCardFormatter.row(stats(GaitKind.STOPPED, 600, 700, 3000f, 3002f, hr = null, rpm = null), true, es)
        assertEquals("--", stop.speed)
        assertEquals("--", stop.hr)
        assertEquals("--", stop.rpm)
        val short = BikeCardFormatter.row(stats(GaitKind.INTERVAL, 0, 30, 0f, 40f), true, es)
        assertEquals("--", short.speed)
    }

    @Test
    fun row_without_gps_has_no_distance_or_speed() {
        val row = BikeCardFormatter.row(stats(GaitKind.INTERVAL, 0, 45, 0f, 0f, rpm = 95), hasGps = false, locale = es)
        assertEquals(BikeRowModel("🔥", "0:45", null, null, "130", "95"), row)
    }

    @Test
    fun summary_lines_with_and_without_gps() {
        val ride = GaitKindTotal(GaitKind.RIDE, 3, 1330, 8400f)
        assertEquals("🚴 Rodando · 3 tramos · 22:10 · 8,40 km", BikeCardFormatter.summaryLine(ride, true, es))
        val interval = GaitKindTotal(GaitKind.INTERVAL, 1, 64, 0f)
        assertEquals("🔥 Intervalo · 1 tramo · 1:04", BikeCardFormatter.summaryLine(interval, false, es))
        val stopped = GaitKindTotal(GaitKind.STOPPED, 2, 100, 0f)
        assertEquals("⏸ Parado · 2 · 1:40", BikeCardFormatter.summaryLine(stopped, false, es))
    }

    @Test
    fun totals_list_stops_last() {
        val summary = GaitSummary(
            listOf(
                stats(GaitKind.STOPPED, 0, 20, 0f, 0f),
                stats(GaitKind.RECOVERY, 20, 80, 0f, 0f),
                stats(GaitKind.INTERVAL, 80, 120, 0f, 0f)
            ),
            hasSteps = false
        )
        assertEquals(listOf(GaitKind.INTERVAL, GaitKind.RECOVERY, GaitKind.STOPPED), summary.totals.map { it.kind })
    }
}
