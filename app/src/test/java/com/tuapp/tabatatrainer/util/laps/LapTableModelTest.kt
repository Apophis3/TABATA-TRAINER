package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import com.tuapp.tabatatrainer.util.sport.RideSport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LapTableModelTest {

    private fun lap(
        number: Int,
        type: LapType = LapType.AUTO,
        typeNumber: Int = number,
        meters: Float = 1000f,
        seconds: Int = 330,
        hrAvg: Int = 150,
        hrMax: Int = 170,
        steps: Int? = 940,
        elevation: Float? = 8f,
        source: CadenceSource = CadenceSource.PEDOMETER,
        avgCadence: Float = 0f,
        label: GaitKind? = null
    ) = LapData(
        number = number,
        type = type,
        typeNumber = typeNumber,
        startTimeSeconds = number * 1000,
        endTimeSeconds = number * 1000 + seconds,
        distanceMeters = meters,
        avgSpeedKmh = 10.9f,
        avgHeartRate = hrAvg,
        maxHeartRate = hrMax,
        avgCadence = avgCadence,
        steps = steps,
        elevationGain = elevation,
        cadenceSource = source,
        label = label
    )

    private fun cells(l: LapData) = LapTableModel.rows(listOf(l), Locale.US).single().cells
    private fun cell(l: LapData, header: String) = cells(l)[LapTableModel.SCROLL_HEADERS.indexOf(header)]

    @Test
    fun table_has_ten_columns_the_first_one_fixed() {
        assertEquals(10, LapTableModel.COLUMN_COUNT)
        assertEquals(9, LapTableModel.SCROLL_HEADERS.size)
        assertEquals("#", LapTableModel.FIXED_HEADER)
    }

    @Test
    fun twenty_laps_give_twenty_rows_newest_first_each_with_nine_cells() {
        // 20 vueltas mezcladas: una MANUAL cada 4 (series independientes)
        var autos = 0
        var manuals = 0
        val laps = (1..20).map { n ->
            if (n % 4 == 0) lap(n, LapType.MANUAL, ++manuals) else lap(n, LapType.AUTO, ++autos)
        }
        val rows = LapTableModel.rows(laps, Locale.US)

        assertEquals(20, rows.size)
        assertEquals((20 downTo 1).toList(), rows.map { it.order })
        assertTrue(rows.all { it.cells.size == LapTableModel.SCROLL_HEADERS.size })
        assertEquals("M5", rows.first().cells[0])      // la 20 es la 5ª manual
        assertEquals("A1", rows.last().cells[0])       // la 1 es la 1ª auto
        assertEquals(15, rows.count { it.cells[0].startsWith("A") })
        assertEquals(5, rows.count { it.cells[0].startsWith("M") })
    }

    @Test
    fun style_comes_from_the_lap_type() {
        val rows = LapTableModel.rows(listOf(lap(1, LapType.AUTO), lap(2, LapType.MANUAL, 1)), Locale.US)
        val manual = rows[0]
        val auto = rows[1]
        assertTrue(manual.style.bold)
        assertTrue(manual.style.showFlag)
        assertFalse(auto.style.bold)
        assertFalse(auto.style.showFlag)
    }

    @Test
    fun running_lap_shows_every_value() {
        val l = lap(1)
        assertEquals("A1", cell(l, "Tipo"))
        assertEquals("1.00", cell(l, "Km"))
        assertEquals("05:30", cell(l, "Tiempo"))
        assertEquals("5:30", cell(l, "Ritmo"))
        assertEquals("150", cell(l, "FC"))
        assertEquals("170", cell(l, "FC máx"))
        assertEquals("940", cell(l, "Pasos"))
        assertEquals("171 ppm", cell(l, "Cadencia"))
        assertEquals("8", cell(l, "Desnivel +"))
    }

    @Test
    fun missing_data_is_double_dash_never_zero() {
        val l = lap(1, hrAvg = 0, hrMax = 0, steps = null, elevation = null, source = CadenceSource.NONE)
        assertEquals("--", cell(l, "FC"))
        assertEquals("--", cell(l, "FC máx"))
        assertEquals("--", cell(l, "Pasos"))
        assertEquals("--", cell(l, "Cadencia"))
        assertEquals("--", cell(l, "Desnivel +"))
    }

    @Test
    fun set_in_place_has_no_pace_but_keeps_time_and_steps() {
        val l = lap(1, LapType.MANUAL, 1, meters = 0f, seconds = 15, steps = 40, elevation = 0f)
        assertEquals("0.00", cell(l, "Km"))
        assertEquals("00:15", cell(l, "Tiempo"))
        assertEquals("--", cell(l, "Ritmo"))
        assertEquals("40", cell(l, "Pasos"))
        assertEquals("160 ppm", cell(l, "Cadencia"))
        assertEquals("0", cell(l, "Desnivel +"))   // 0 m medido es un dato real, no "sin dato"
    }

    @Test
    fun bike_sensor_never_shows_ppm() {
        val withRpm = lap(1, steps = 940, source = CadenceSource.BIKE_SENSOR, avgCadence = 87.4f)
        assertEquals("87 rpm", cell(withRpm, "Cadencia"))
        val noRpm = lap(2, steps = 940, source = CadenceSource.BIKE_SENSOR, avgCadence = 0f)
        assertEquals("--", cell(noRpm, "Cadencia"))
        assertFalse(cell(noRpm, "Cadencia").contains("ppm"))
    }

    @Test
    fun very_slow_lap_shows_no_pace_instead_of_a_huge_one() {
        // 10 m en 1 h → más de 60:00 /km
        val l = lap(1, meters = 10f, seconds = 3600)
        assertEquals("--", cell(l, "Ritmo"))
        assertEquals("1:00:00", cell(l, "Tiempo"))
    }

    // ---- Spec 010, RF-6.7: serie de actividad ----

    @Test
    fun activity_lap_shows_icon_its_series_number_and_every_value() {
        val l = lap(3, LapType.ACTIVITY, 2, meters = 400f, seconds = 120, steps = 340, label = GaitKind.RUN)
        assertEquals("🏃2", cell(l, "Tipo"))
        assertEquals("0.40", cell(l, "Km"))
        assertEquals("02:00", cell(l, "Tiempo"))
        assertEquals("5:00", cell(l, "Ritmo"))
        assertEquals("150", cell(l, "FC"))
        assertEquals("340", cell(l, "Pasos"))
        assertEquals("170 ppm", cell(l, "Cadencia"))
        assertEquals(LapRowFormatter.ACTIVITY_STYLE, LapTableModel.rows(listOf(l), Locale.US).single().style)
    }

    @Test
    fun stopped_activity_lap_has_no_pace() {
        val l = lap(1, LapType.ACTIVITY, 1, meters = 2f, seconds = 15, steps = 3, label = GaitKind.STOPPED)
        assertEquals("⏸1", cell(l, "Tipo"))
        assertEquals("--", cell(l, "Ritmo"))
    }

    @Test
    fun three_series_mixed_keep_global_order_own_numbers_and_own_styles() {
        val laps = listOf(
            lap(1, LapType.ACTIVITY, 1, label = GaitKind.WALK),
            lap(2, LapType.AUTO, 1),
            lap(3, LapType.MANUAL, 1),
            lap(4, LapType.ACTIVITY, 2, label = GaitKind.RUN),
            lap(5, LapType.AUTO, 2)
        )
        val rows = LapTableModel.rows(laps, Locale.US)
        assertEquals(listOf(5, 4, 3, 2, 1), rows.map { it.order })
        assertEquals(listOf("A2", "🏃2", "M1", "A1", "🚶1"), rows.map { it.cells[0] })
        assertEquals(
            listOf(
                LapRowFormatter.AUTO_STYLE, LapRowFormatter.ACTIVITY_STYLE, LapRowFormatter.MANUAL_STYLE,
                LapRowFormatter.AUTO_STYLE, LapRowFormatter.ACTIVITY_STYLE
            ),
            rows.map { it.style }
        )
    }

    @Test
    fun no_laps_gives_no_rows() {
        assertTrue(LapTableModel.rows(emptyList(), Locale.US).isEmpty())
    }

    // --- Spec 011, RF-3.3: tabla en vivo en bici ---

    private fun bikeCell(l: LapData, header: String) =
        LapTableModel.rows(listOf(l), Locale.US, RideSport.BIKE).single()
            .cells[LapTableModel.BIKE_SCROLL_HEADERS.indexOf(header)]

    @Test
    fun bike_headers_swap_pace_and_steps_for_speeds_in_the_same_columns() {
        assertEquals(LapTableModel.SCROLL_HEADERS, LapTableModel.headers(RideSport.FOOT))
        val bike = LapTableModel.headers(RideSport.BIKE)
        assertEquals(LapTableModel.SCROLL_HEADERS.size, bike.size)
        assertEquals("Vel.", bike[LapTableModel.SCROLL_HEADERS.indexOf("Ritmo")])
        assertEquals("V. máx", bike[LapTableModel.SCROLL_HEADERS.indexOf("Pasos")])
        // El resto, igual y en el mismo sitio
        LapTableModel.SCROLL_HEADERS.forEachIndexed { i, h ->
            if (h != "Ritmo" && h != "Pasos") assertEquals(h, bike[i])
        }
    }

    @Test
    fun bike_row_shows_lap_average_and_max_speed_in_km_h() {
        val l = lap(1).copy(maxSpeedKmh = 14.2f)
        assertEquals("10.9", bikeCell(l, "Vel."))      // 1000 m en 330 s
        assertEquals("14.2", bikeCell(l, "V. máx"))
        assertEquals("--", bikeCell(lap(2, meters = 0f), "Vel."))
        assertEquals("--", bikeCell(lap(3), "V. máx"))   // sin velocidad máxima guardada
    }

    @Test
    fun bike_row_cadence_is_only_the_sensor_never_steps_per_minute() {
        assertEquals("82 rpm", bikeCell(lap(1, source = CadenceSource.BIKE_SENSOR, avgCadence = 81.6f), "Cadencia"))
        assertEquals("--", bikeCell(lap(2, source = CadenceSource.PEDOMETER, steps = 940), "Cadencia"))
    }

    @Test
    fun foot_rows_are_the_same_with_or_without_the_sport() {
        val laps = listOf(lap(1), lap(2, LapType.MANUAL, 1), lap(3, source = CadenceSource.BIKE_SENSOR, avgCadence = 70f))
        assertEquals(LapTableModel.rows(laps, Locale.US), LapTableModel.rows(laps, Locale.US, RideSport.FOOT))
    }
}
