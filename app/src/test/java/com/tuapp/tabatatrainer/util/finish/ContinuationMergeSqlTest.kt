package com.tuapp.tabatatrainer.util.finish

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 019, plan §5: sentencias de la unión de un tramo nuevo a la salida original */
class ContinuationMergeSqlTest {

    private val stmts = ContinuationMergeSql.statements("ORIG", "TEMP", 326.5f, 243)

    @Test
    fun bind_turns_names_into_placeholders_in_order() {
        val s = ContinuationMergeSql.bind(
            "UPDATE t SET a = :dist, b = :secs WHERE id = :temp OR id = :orig OR x = :temp",
            mapOf("orig" to "O", "temp" to "T", "dist" to 1.5, "secs" to 7)
        )
        assertEquals("UPDATE t SET a = ?, b = ? WHERE id = ? OR id = ? OR x = ?", s.sql)
        assertEquals(listOf(1.5, 7, "T", "O", "T"), s.args)
    }

    @Test(expected = IllegalArgumentException::class)
    fun missing_value_fails() {
        ContinuationMergeSql.bind("DELETE FROM t WHERE id = :nope", emptyMap())
    }

    @Test(expected = IllegalArgumentException::class)
    fun same_session_fails() {
        ContinuationMergeSql.statements("X", "X", 0f, 0)
    }

    @Test
    fun no_names_left_and_args_match_placeholders() {
        assertEquals(ContinuationMergeSql.TEMPLATES.size, stmts.size)
        stmts.forEach { s ->
            assertFalse(s.sql, s.sql.contains(":"))
            assertEquals(s.sql, s.sql.count { it == '?' }, s.args.size)
        }
    }

    @Test
    fun distance_and_time_of_the_original_are_passed() {
        val poi = stmts.first { it.sql.startsWith("UPDATE poi_points") }
        assertTrue(poi.args.contains(326.5))
        assertTrue(poi.args.contains(243))
        val noDistance = ContinuationMergeSql.statements("ORIG", "TEMP", null, 0)
        assertTrue(noDistance.first { it.sql.startsWith("UPDATE poi_points") }.args.contains(0.0))
    }

    @Test
    fun numbers_change_before_ids_and_session_row_goes_last() {
        val order = stmts.map { it.sql.substringBefore(" SET").substringBefore(" WHERE") }
        assertEquals(
            listOf(
                "UPDATE gps_points", "UPDATE gps_points", "UPDATE sensor_readings", "UPDATE poi_points",
                "UPDATE lap_records", "UPDATE lap_records", "DELETE FROM workout_sessions"
            ),
            order
        )
        // Las vueltas cambian de número antes de cambiar de sesión (las subconsultas solo ven el original)
        assertFalse(stmts[4].sql.contains("sessionId = ?,"))
        assertTrue(stmts[5].sql.startsWith("UPDATE lap_records SET sessionId = ?"))
        assertEquals(listOf("TEMP"), stmts.last().args)
    }
}
