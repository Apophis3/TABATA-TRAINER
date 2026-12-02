package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.laps.GaitKind.RUN
import com.tuapp.tabatatrainer.util.laps.GaitKind.STOPPED
import com.tuapp.tabatatrainer.util.laps.GaitKind.WALK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/** Spec 010, T-04: textos de la tarjeta de tramos (RF-4.3, RF-4.4, RF-3.1) */
class GaitCardFormatterTest {

    private val es = Locale.forLanguageTag("es-ES")

    @Test
    fun summary_lines_follow_the_spec_examples() {
        assertEquals(
            "🏃 Corriendo · 5 tramos · 22:10 · 4,12 km",
            GaitCardFormatter.summaryLine(GaitKindTotal(RUN, 5, 22 * 60 + 10, 4120f), es)
        )
        assertEquals(
            "🚶 Andando · 4 tramos · 9:30 · 0,98 km",
            GaitCardFormatter.summaryLine(GaitKindTotal(WALK, 4, 9 * 60 + 30, 980f), es)
        )
        assertEquals("⏸ Parado · 3 · 1:40", GaitCardFormatter.summaryLine(GaitKindTotal(STOPPED, 3, 100, 2f), es))
    }

    @Test
    fun one_segment_is_singular() {
        assertEquals(
            "🚶 Andando · 1 tramo · 0:45 · 0,06 km",
            GaitCardFormatter.summaryLine(GaitKindTotal(WALK, 1, 45, 60f), es)
        )
    }

    @Test
    fun duration_adds_hours_only_from_one_hour() {
        assertEquals("0:05", GaitCardFormatter.duration(5))
        assertEquals("59:59", GaitCardFormatter.duration(3599))
        assertEquals("1:02:03", GaitCardFormatter.duration(3723))
    }

    @Test
    fun run_row_has_pace_hr_and_steps() {
        val seg = GaitSegment(RUN, 0, 300, 0f, 1000f)
        val row = GaitCardFormatter.row(GaitSegmentStats(seg, avgHr = 155, avgSpm = 162), hasSteps = true, locale = es)
        assertEquals(GaitRowModel("🏃", "5:00", "1,00 km", "5:00", "155", "162"), row)
    }

    @Test
    fun stopped_or_short_segment_has_no_pace_and_missing_data_is_dashes() {
        val stop = GaitCardFormatter.row(GaitSegmentStats(GaitSegment(STOPPED, 0, 60, 0f, 3f), null, null), true, es)
        assertEquals("--", stop.pace)
        assertEquals("--", stop.hr)
        assertEquals("--", stop.spm)

        val short = GaitCardFormatter.row(GaitSegmentStats(GaitSegment(WALK, 0, 40, 0f, 49f), 100, 110), true, es)
        assertEquals("--", short.pace)                       // < 50 m
    }

    @Test
    fun session_without_steps_has_no_steps_column() {
        val row = GaitCardFormatter.row(GaitSegmentStats(GaitSegment(WALK, 0, 60, 0f, 80f), 100, null), false, es)
        assertNull(row.spm)
    }

    @Test
    fun sensitivity_labels_are_names_not_numbers() {
        assertEquals(
            listOf("Suave", "Normal", "Nerviosa"),
            GaitSensitivity.values().map { GaitCardFormatter.label(it) }
        )
    }
}
