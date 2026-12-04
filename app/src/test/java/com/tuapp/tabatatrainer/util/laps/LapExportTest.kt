package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.data.local.LapEntity
import com.tuapp.tabatatrainer.util.sport.RideSport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LapExportTest {

    private fun lap(
        order: Int,
        type: String,
        typeNumber: Int,
        meters: Float,
        seconds: Int,
        hr: Int? = null,
        steps: Int? = null,
        label: String? = null,
        cadence: Float? = null,
        source: String? = null
    ) = LapEntity(
        sessionId = "s1",
        lapNumber = order,
        startTimestamp = 1_000_000L,
        endTimestamp = 1_000_000L + seconds * 1000L,
        startDistanceMeters = 0f,
        endDistanceMeters = meters,
        avgSpeedKmh = if (seconds > 0) meters / seconds * 3.6f else 0f,
        maxSpeedKmh = 0f,
        avgHeartRate = hr,
        maxHeartRate = hr,
        avgCadence = cadence,
        elevationGain = null,
        type = type,
        typeNumber = typeNumber,
        steps = steps,
        label = label,
        cadenceSource = source
    )

    @Test
    fun type_comes_from_the_persisted_type_not_from_the_distance() {
        // Una manual de 1000 m (antes se habría marcado "Auto") y una auto de 400 m (antes "Manual")
        val rows = LapExportRows.from(
            listOf(
                lap(1, "MANUAL", 1, 1000f, 330),
                lap(2, "AUTO", 1, 400f, 120)
            )
        )
        assertEquals(LapType.MANUAL, rows[0].type)
        assertEquals("Manual", rows[0].typeLabel)
        assertEquals(LapType.AUTO, rows[1].type)
        assertEquals("Auto", rows[1].typeLabel)
    }

    @Test
    fun rows_keep_global_order_and_per_series_numbers() {
        val rows = LapExportRows.from(
            listOf(
                lap(3, "AUTO", 2, 1000f, 330),
                lap(1, "AUTO", 1, 1000f, 330),
                lap(2, "MANUAL", 1, 600f, 200)
            )
        )
        assertEquals(listOf(1, 2, 3), rows.map { it.order })
        assertEquals(listOf(1, 1, 2), rows.map { it.typeNumber })
    }

    @Test
    fun duration_distance_and_sensor_values_come_from_the_lap_row() {
        val r = LapExportRows.from(listOf(lap(1, "MANUAL", 1, 500f, 180, hr = 150, steps = 520))).single()
        assertEquals(180, r.durationSeconds)
        assertEquals(500.0, r.distanceMeters, 0.001)
        assertEquals(150, r.avgHeartRate)
        assertEquals(520, r.steps)
    }

    @Test
    fun export_duration_ignores_a_pause_inside_the_window() {
        // 180 s de ruta (500 m a 10 km/h) pero 300 s de reloj de pared
        val l = lap(1, "MANUAL", 1, 500f, 180).copy(endTimestamp = 1_000_000L + 300_000L)
        assertEquals(180, LapExportRows.from(listOf(l)).single().durationSeconds)
    }

    @Test
    fun missing_sensor_values_stay_null_not_zero() {
        val r = LapExportRows.from(listOf(lap(1, "MANUAL", 1, 0f, 15))).single()
        assertEquals(null, r.avgHeartRate)
        assertEquals(null, r.steps)
        assertEquals(0.0, r.distanceMeters, 0.001)   // serie explosiva en el sitio
    }

    // ---- Spec 011, RF-4.4: exportación en bici ----

    @Test
    fun bike_export_has_no_steps_column_and_foot_keeps_it() {
        assertEquals("Pasos", LapExportRows.headers(RideSport.FOOT).last())
        assertEquals(12, LapExportRows.headers(RideSport.FOOT).size)
        assertEquals(LapExportRows.HEADERS.dropLast(1), LapExportRows.headers(RideSport.BIKE))
        assertTrue(LapExportRows.headers(RideSport.BIKE).contains("Vel. Media (km/h)"))
        assertTrue(LapExportRows.headers(RideSport.BIKE).contains("Cadencia Media (rpm)"))
    }

    @Test
    fun bike_rows_keep_speed_and_sensor_rpm_and_drop_steps() {
        val l = lap(1, "MANUAL", 1, 3000f, 360, hr = 140, steps = 33, cadence = 78.4f, source = "BIKE_SENSOR")
        val r = LapExportRows.from(listOf(l), RideSport.BIKE).single()
        assertEquals(30.0, r.avgSpeedKmh, 0.01)
        assertEquals(78.4f, r.avgCadence!!, 0.001f)
        assertEquals(null, r.steps)
    }

    @Test
    fun bike_rows_without_sensor_cadence_have_no_cadence() {
        val pedometer = lap(1, "AUTO", 1, 1000f, 180, steps = 200, cadence = 0f, source = "PEDOMETER")
        val zero = lap(2, "AUTO", 2, 1000f, 180, cadence = 0f, source = "BIKE_SENSOR")
        val rows = LapExportRows.from(listOf(pedometer, zero), RideSport.BIKE)
        assertEquals(listOf<Float?>(null, null), rows.map { it.avgCadence })
    }

    @Test
    fun foot_is_the_default_and_unchanged() {
        val l = lap(1, "MANUAL", 1, 500f, 180, hr = 150, steps = 520, cadence = 80f, source = "BIKE_SENSOR")
        assertEquals(LapExportRows.from(listOf(l)), LapExportRows.from(listOf(l), RideSport.FOOT))
        assertEquals(520, LapExportRows.from(listOf(l)).single().steps)
    }

    // ---- Spec 010, RF-6.7: serie de actividad ----

    @Test
    fun activity_laps_are_their_own_series_with_the_activity_in_the_type() {
        val rows = LapExportRows.from(
            listOf(
                lap(1, "ACTIVITY", 1, 300f, 150, label = "WALK"),
                lap(2, "AUTO", 1, 1000f, 330),
                lap(3, "ACTIVITY", 2, 900f, 270, label = "RUN"),
                lap(4, "MANUAL", 1, 1200f, 450),
                lap(5, "ACTIVITY", 3, 5f, 20, label = "STOPPED")
            )
        )
        assertEquals(
            listOf(LapType.ACTIVITY, LapType.AUTO, LapType.ACTIVITY, LapType.MANUAL, LapType.ACTIVITY),
            rows.map { it.type }
        )
        assertEquals(
            listOf("Actividad · Andando", "Auto", "Actividad · Corriendo", "Manual", "Actividad · Parado"),
            rows.map { it.typeLabel }
        )
        assertEquals(listOf(1, 1, 2, 1, 3), rows.map { it.typeNumber })
    }

    @Test
    fun activity_lap_without_a_known_activity_is_still_an_activity() {
        assertEquals("Actividad", LapExportRows.from(listOf(lap(1, "ACTIVITY", 1, 300f, 150))).single().typeLabel)
        assertEquals("Actividad", LapExportRows.typeLabel(LapType.ACTIVITY, "SALTAR"))
        assertEquals(null, LapExportRows.kindOf(null))
        assertEquals(GaitKind.STOPPED, LapExportRows.kindOf("STOPPED"))
        // La actividad no se mezcla en AUTO ni MANUAL aunque la fila la traiga
        assertEquals("Auto", LapExportRows.typeLabel(LapType.AUTO, "RUN"))
        assertEquals("Manual", LapExportRows.typeLabel(LapType.MANUAL, "RUN"))
    }

    @Test
    fun unknown_type_falls_back_to_manual_and_no_laps_gives_no_rows() {
        assertEquals(LapType.MANUAL, LapExportRows.typeOf("OTRO"))
        assertTrue(LapExportRows.from(emptyList()).isEmpty())
    }

    @Test
    fun deleting_a_session_deletes_its_laps_and_other_children_before_the_session() {
        val calls = mutableListOf<String>()
        runBlocking {
            SessionDeletion.deleteWithChildren(
                deleteLaps = { calls += "laps" },
                deleteGpsPoints = { calls += "gps" },
                deleteSensorReadings = { calls += "readings" },
                deleteRawLog = { calls += "rawlog" },
                deleteSession = { calls += "session" }
            )
        }
        assertTrue("laps" in calls)
        assertTrue("rawlog" in calls)
        assertEquals("session", calls.last())
        assertEquals(5, calls.size)
    }

    @Test
    fun if_a_child_delete_fails_the_session_is_kept() {
        val calls = mutableListOf<String>()
        try {
            runBlocking {
                SessionDeletion.deleteWithChildren(
                    deleteLaps = { calls += "laps" },
                    deleteGpsPoints = { error("fallo de disco") },
                    deleteSensorReadings = { calls += "readings" },
                    deleteRawLog = { calls += "rawlog" },
                    deleteSession = { calls += "session" }
                )
            }
        } catch (_: IllegalStateException) {
        }
        assertTrue("session" !in calls)
    }

    // ---------------------------------------------------------------- spec 011, T-09: actividades de bici

    @Test
    fun bike_activity_laps_export_their_activity_in_the_type() {
        val rows = LapExportRows.from(
            listOf(
                lap(1, "ACTIVITY", 1, 2000f, 300, label = "RIDE", cadence = 80f, source = "BIKE_SENSOR"),
                lap(2, "ACTIVITY", 2, 0f, 60, label = "STOPPED"),
                lap(3, "ACTIVITY", 3, 500f, 40, label = "INTERVAL", cadence = 95f, source = "BIKE_SENSOR"),
                lap(4, "ACTIVITY", 4, 400f, 60, label = "RECOVERY", cadence = 60f, source = "BIKE_SENSOR")
            ),
            sport = RideSport.BIKE
        )
        assertEquals(
            listOf("Actividad · Rodando", "Actividad · Parado", "Actividad · Intervalo", "Actividad · Recuperación"),
            rows.map { it.typeLabel }
        )
        assertEquals(listOf(80f, null, 95f, 60f), rows.map { it.avgCadence })
        assertEquals(listOf(null, null, null, null), rows.map { it.steps })
        assertEquals(GaitKind.INTERVAL, LapExportRows.kindOf("INTERVAL"))
    }
}
