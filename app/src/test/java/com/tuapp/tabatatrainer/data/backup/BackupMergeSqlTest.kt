package com.tuapp.tabatatrainer.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 017, D5 y RF-4: juntar sin duplicar ni borrar (`plan.md` §1). Probado también con Python sobre bases reales. */
class BackupMergeSqlTest {

    private val columns = mapOf(
        "workout_sessions" to listOf("id", "startTime", "sport"),
        "sensor_readings" to listOf("id", "sessionId", "timestamp", "heartRate"),
        "gps_points" to listOf("id", "sessionId", "latitude"),
        "poi_points" to listOf("id", "sessionId", "name"),
        "lap_records" to listOf("id", "sessionId", "lapNumber"),
        "device_profiles" to listOf("deviceId", "deviceName")
    )

    @Test
    fun new_session_ids_are_the_ones_not_on_the_phone() {
        assertEquals(
            listOf(
                "DROP TABLE IF EXISTS temp.import_ids",
                "CREATE TEMP TABLE import_ids AS SELECT id FROM backup.workout_sessions " +
                    "WHERE id NOT IN (SELECT id FROM main.workout_sessions)"
            ),
            BackupMergeSql.prepare
        )
    }

    @Test
    fun sessions_go_in_only_if_new_with_all_their_columns() {
        val sql = BackupMergeSql.insert(columns)
        assertEquals(
            "INSERT INTO main.workout_sessions (`id`, `startTime`, `sport`) SELECT `id`, `startTime`, `sport` " +
                "FROM backup.workout_sessions WHERE id IN (SELECT id FROM temp.import_ids)",
            sql.first()
        )
    }

    @Test
    fun children_go_in_without_their_id_and_only_for_new_sessions() {
        val sql = BackupMergeSql.insert(columns)
        assertEquals(
            "INSERT INTO main.sensor_readings (`sessionId`, `timestamp`, `heartRate`) " +
                "SELECT `sessionId`, `timestamp`, `heartRate` FROM backup.sensor_readings " +
                "WHERE sessionId IN (SELECT id FROM temp.import_ids)",
            sql[1]
        )
        listOf("gps_points", "poi_points", "lap_records").forEach { t ->
            val s = sql.single { it.startsWith("INSERT INTO main.$t ") }
            assertFalse(s, s.contains("`id`"))
            assertTrue(s, s.endsWith("WHERE sessionId IN (SELECT id FROM temp.import_ids)"))
        }
    }

    @Test
    fun missing_sensors_go_in_and_existing_ones_are_left_alone() {
        assertEquals(
            "INSERT OR IGNORE INTO main.device_profiles (`deviceId`, `deviceName`) " +
                "SELECT `deviceId`, `deviceName` FROM backup.device_profiles",
            BackupMergeSql.insert(columns).last()
        )
    }

    @Test
    fun nothing_is_deleted_or_replaced_on_the_phone() {
        val all = BackupMergeSql.prepare + BackupMergeSql.insert(columns) + BackupMergeSql.CLEANUP
        assertTrue(all.none { it.contains("DELETE") || it.contains("REPLACE") || it.contains("UPDATE") })
        assertTrue(all.filter { it.startsWith("DROP") }.all { it.contains("temp.import_ids") })
    }

    @Test
    fun a_missing_child_table_is_skipped() {
        val sql = BackupMergeSql.insert(columns - "poi_points" - "device_profiles")
        assertEquals(4, sql.size)
        assertTrue(sql.none { it.contains("poi_points") || it.contains("device_profiles") })
    }

    @Test(expected = IllegalArgumentException::class)
    fun without_sessions_table_there_is_nothing_to_merge() {
        BackupMergeSql.insert(columns - "workout_sessions")
    }

    @Test(expected = IllegalArgumentException::class)
    fun a_weird_column_name_is_refused() {
        BackupMergeSql.insert(columns + ("gps_points" to listOf("id", "sessionId", "x`); DROP TABLE y; --")))
    }
}
