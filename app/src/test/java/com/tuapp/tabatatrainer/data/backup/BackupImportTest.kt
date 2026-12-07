package com.tuapp.tabatatrainer.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec 017, D5 y RF-4: juntar sin duplicar ni borrar (`plan.md` §4). La misma lógica se probó con Python sobre bases
 * reales del S22.
 */
class BackupImportTest {

    private val columns = mapOf(
        "workout_sessions" to listOf("id", "startTime", "sport"),
        "sensor_readings" to listOf("id", "sessionId", "timestamp", "heartRate"),
        "gps_points" to listOf("id", "sessionId", "latitude"),
        "poi_points" to listOf("id", "sessionId", "name"),
        "lap_records" to listOf("id", "sessionId", "lapNumber"),
        "device_profiles" to listOf("deviceId", "deviceName")
    )

    private fun plan(
        copy: List<String> = listOf("a", "b", "c"),
        phone: List<String> = listOf("b", "z"),
        copyDevices: List<String> = listOf("d1", "d2"),
        phoneDevices: List<String> = listOf("d2"),
        phoneColumns: Map<String, List<String>> = columns,
        copyColumns: Map<String, List<String>> = columns
    ) = BackupImport.plan(copy, phone, copyDevices, phoneDevices, phoneColumns, copyColumns)

    @Test
    fun only_sessions_not_on_the_phone_go_in() {
        val p = plan()
        assertEquals(listOf("a", "c"), p.newSessionIds)
        assertEquals(1, p.alreadyOnPhone)
    }

    @Test
    fun copy_already_imported_brings_nothing() {
        val p = plan(copy = listOf("a", "b"), phone = listOf("a", "b", "c"), copyDevices = listOf("d2"))
        assertTrue(p.newSessionIds.isEmpty())
        assertEquals(2, p.alreadyOnPhone)
        assertTrue(p.newDeviceIds.isEmpty())
    }

    @Test
    fun children_are_copied_without_their_id_and_sessions_with_it() {
        val p = plan()
        assertEquals(listOf("id", "startTime", "sport"), p.columns["workout_sessions"])
        assertEquals(listOf("sessionId", "timestamp", "heartRate"), p.columns["sensor_readings"])
        listOf("gps_points", "poi_points", "lap_records").forEach { t ->
            assertFalse(t, "id" in p.columns.getValue(t))
            assertTrue(t, "sessionId" in p.columns.getValue(t))
        }
    }

    @Test
    fun missing_sensors_go_in_and_existing_ones_are_left_alone() {
        assertEquals(listOf("d1"), plan().newDeviceIds)
    }

    @Test
    fun only_columns_in_both_are_copied_and_a_missing_table_is_skipped() {
        val copyCols = columns - "poi_points" +
            ("workout_sessions" to listOf("id", "startTime", "extraDeLaCopia")) +
            ("lap_records" to listOf("id", "sessionId"))
        val p = plan(copyColumns = copyCols)
        assertEquals(listOf("id", "startTime"), p.columns["workout_sessions"])
        assertEquals(listOf("sessionId"), p.columns["lap_records"])
        assertFalse("poi_points" in p.columns)
    }

    @Test
    fun duplicated_ids_in_the_copy_count_once() {
        val p = plan(copy = listOf("a", "a", "b"), phone = emptyList())
        assertEquals(listOf("a", "b"), p.newSessionIds)
        assertEquals(0, p.alreadyOnPhone)
    }

    @Test(expected = IllegalArgumentException::class)
    fun without_sessions_table_in_the_copy_nothing_is_imported() {
        plan(copyColumns = columns - "workout_sessions")
    }

    @Test(expected = IllegalArgumentException::class)
    fun a_weird_column_name_is_refused() {
        val bad = columns + ("gps_points" to listOf("id", "sessionId", "x`; DROP TABLE y; --"))
        plan(phoneColumns = bad, copyColumns = bad)
    }

    @Test
    fun select_reads_the_rows_of_the_given_ids() {
        assertEquals(
            "SELECT `sessionId`, `latitude` FROM gps_points WHERE sessionId IN (?, ?, ?)",
            BackupImport.select("gps_points", listOf("sessionId", "latitude"), "sessionId", 3)
        )
        assertTrue(BackupImport.CHUNK < 999)
    }
}
