package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import com.tuapp.tabatatrainer.util.sport.RideSport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class CurrentLapModelTest {

    private fun view(
        seconds: Int = 330,
        steps: Int? = 940,
        elevation: Float? = 8f,
        cadenceActive: Boolean = false,
        rpm: Float = 0f
    ) = CurrentLapModel.of(seconds, steps, elevation, cadenceActive, rpm, Locale.US)

    @Test
    fun cell_title_is_steps_per_minute_without_bike_sensor_and_cadence_with_it() {
        assertEquals("Pasos/min", view().cadenceLabel)
        assertEquals("Cadencia", view(cadenceActive = true, rpm = 87f).cadenceLabel)
    }

    @Test
    fun running_lap_shows_ppm_and_elevation() {
        val v = view()
        assertEquals("171", v.cadenceValue)
        assertEquals("ppm", v.cadenceUnit)
        assertEquals("8", v.elevation)
    }

    @Test
    fun missing_data_is_double_dash_never_zero() {
        val v = view(steps = null, elevation = null)
        assertEquals("--", v.cadenceValue)
        assertEquals("--", v.elevation)
    }

    @Test
    fun a_measured_zero_elevation_is_a_real_value() {
        assertEquals("0", view(elevation = 0f).elevation)
    }

    @Test
    fun just_started_lap_has_no_cadence_yet() {
        assertEquals("--", view(seconds = 3, steps = 6).cadenceValue)
    }

    @Test
    fun set_in_place_keeps_cadence() {
        assertEquals("160", view(seconds = 15, steps = 40).cadenceValue)
    }

    @Test
    fun active_bike_sensor_shows_rpm_never_ppm() {
        val v = view(cadenceActive = true, rpm = 87.4f)
        assertEquals("87", v.cadenceValue)
        assertEquals("rpm", v.cadenceUnit)
    }

    private fun lap(number: Int, type: LapType, typeNumber: Int) = LapData(
        number = number,
        type = type,
        typeNumber = typeNumber,
        startTimeSeconds = 0,
        endTimeSeconds = 300,
        distanceMeters = 1000f,
        avgSpeedKmh = 12f,
        avgHeartRate = 150,
        steps = 800
    )

    @Test
    fun last_manual_lap_is_the_highest_ordered_manual_and_ignores_autos() {
        val laps = listOf(
            lap(1, LapType.AUTO, 1),
            lap(2, LapType.MANUAL, 1),
            lap(3, LapType.AUTO, 2),
            lap(4, LapType.MANUAL, 2),
            lap(5, LapType.AUTO, 3)
        )
        val last = CurrentLapModel.lastManual(laps, Locale.US)!!
        assertEquals("M2", last.label)
        assertEquals("05:00", last.time)
        assertEquals("5:00", last.pace)
        assertEquals("150", last.heartRate)
        assertEquals("800", last.steps)
    }

    @Test
    fun no_manual_laps_gives_null() {
        assertNull(CurrentLapModel.lastManual(listOf(lap(1, LapType.AUTO, 1)), Locale.US))
        assertNull(CurrentLapModel.lastManual(emptyList(), Locale.US))
    }

    // --- Spec 011, RF-3.3 / RF-6.1: en bici ---

    private fun bike(steps: Int? = 120, cadenceActive: Boolean = true, rpm: Float = 82f) =
        CurrentLapModel.of(300, steps, 8f, cadenceActive, rpm, Locale.US, sport = RideSport.BIKE)

    @Test
    fun bike_lap_shows_rpm_cadence_and_elevation() {
        val v = bike()
        assertEquals("82", v.cadenceValue)
        assertEquals("rpm", v.cadenceUnit)
        assertEquals("Cadencia", v.cadenceLabel)
        assertEquals("8", v.elevation)
    }

    @Test
    fun bike_lap_without_pedalling_shows_no_cadence_and_never_steps_per_minute() {
        val v = bike(cadenceActive = false, rpm = 0f, steps = 900)
        assertEquals("--", v.cadenceValue)
        assertEquals("rpm", v.cadenceUnit)
        assertEquals("Cadencia", v.cadenceLabel)
    }

    // --- Spec 016: casillas de la ventana 3 ---

    private fun cells(
        lapSeconds: Int = 3,
        lapMeters: Float = 0f,
        speedKmh: Float = 7.7f,
        hr1: Int = 92,
        hr2: Int? = null,
        sport: RideSport = RideSport.BIKE
    ) = CurrentLapModel.cells(
        lapSeconds = lapSeconds,
        totalSeconds = 3725,
        lapMeters = lapMeters,
        totalMeters = 2690f,
        speedKmh = speedKmh,
        hr1 = hr1,
        hr2 = hr2,
        lap = CurrentLapModel.of(lapSeconds, 120, 0f, false, 0f, Locale.US, sport),
        locale = Locale.US
    )

    @Test
    fun lap_page_cells_are_lap_and_total_pairs_then_speed_hr_cadence_and_elevation() {
        val expected = listOf(
            "Tiempo vuelta", "Tiempo total", "Distancia vuelta", "Distancia total",
            "Velocidad", "HR1", "Cadencia", "Desnivel +"
        )
        assertEquals(expected, cells().map { it.label })
        // A pie, las mismas casillas (D1); sin cadenciómetro, pasos/min
        assertEquals(expected.map { if (it == "Cadencia") "Pasos/min" else it }, cells(sport = RideSport.FOOT).map { it.label })
        // Nunca vuelven las velocidades media / máxima de la vuelta, ni ritmo ni pasos
        val gone = setOf("Vel. media vuelta", "Vel. máx vuelta", "Ritmo vuelta", "Pasos")
        assertEquals(emptySet<String>(), cells().map { it.label }.toSet().intersect(gone))
    }

    @Test
    fun lap_page_values_and_color_pairs() {
        val c = cells(lapSeconds = 3, lapMeters = 0f).associateBy { it.label }
        assertEquals("00:03", c.getValue("Tiempo vuelta").value)
        assertEquals("1:02:05", c.getValue("Tiempo total").value)
        assertEquals("0.00", c.getValue("Distancia vuelta").value)   // RF-2: recién pulsada NUEVA VUELTA
        assertEquals("2.69", c.getValue("Distancia total").value)
        assertEquals("7.7", c.getValue("Velocidad").value)
        assertEquals("92", c.getValue("HR1").value)
        assertEquals(LapCellKind.LAP_TIME, c.getValue("Tiempo vuelta").kind)
        assertEquals(LapCellKind.TOTAL_TIME, c.getValue("Tiempo total").kind)
        assertEquals(LapCellKind.LAP_DISTANCE, c.getValue("Distancia vuelta").kind)
        assertEquals(LapCellKind.TOTAL_DISTANCE, c.getValue("Distancia total").kind)
        assertEquals(LapCellKind.PLAIN, c.getValue("Velocidad").kind)
    }

    @Test
    fun lap_page_hr2_only_with_its_slot_and_missing_data_is_double_dash() {
        val withHr2 = cells(hr1 = 0, hr2 = 0, speedKmh = 0.3f)
        assertEquals(9, withHr2.size)
        val c = withHr2.associateBy { it.label }
        assertEquals("--", c.getValue("HR1").value)
        assertEquals("--", c.getValue("HR2").value)
        assertEquals(LapCellKind.HR2, c.getValue("HR2").kind)
        assertEquals("--", c.getValue("Velocidad").value)   // RF-3: parado
    }

    @Test
    fun last_manual_bike_lap_shows_speed_and_sensor_cadence() {
        val withSensor = lap(4, LapType.MANUAL, 2).copy(cadenceSource = CadenceSource.BIKE_SENSOR, avgCadence = 77.6f)
        val last = CurrentLapModel.lastManual(listOf(lap(1, LapType.AUTO, 1), withSensor), Locale.US, RideSport.BIKE)!!
        assertEquals("M2", last.label)
        assertEquals("05:00", last.time)
        assertEquals("12.0", last.pace)          // 1000 m en 300 s
        assertEquals("Vel. media", last.paceLabel)
        assertEquals("km/h", last.paceUnit)
        assertEquals("150", last.heartRate)
        assertEquals("78", last.steps)
        assertEquals("Cadencia", last.stepsLabel)
        assertEquals("rpm", last.stepsUnit)

        // Sin cadenciómetro en esa vuelta: «--», nunca los pasos
        val noSensor = CurrentLapModel.lastManual(listOf(lap(2, LapType.MANUAL, 1)), Locale.US, RideSport.BIKE)!!
        assertEquals("--", noSensor.steps)
    }
}
