package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LapRowFormatterTest {

    private fun row(type: LapType, n: Int, meters: Float, seconds: Int) =
        LapRowFormatter.format(type, n, meters, seconds, Locale.US)

    @Test
    fun auto_km_at_5_30_shows_pace_5_30() {
        val r = row(LapType.AUTO, 3, 1000f, 330)
        assertEquals("A3", r.label)
        assertEquals("1.00", r.distanceKm)
        assertEquals("05:30", r.time)
        assertEquals("5:30", r.pace)
    }

    @Test
    fun manual_lap_at_6_00_shows_pace_6_00_using_its_own_distance() {
        val r = row(LapType.MANUAL, 2, 500f, 180)    // 3:00 por 500 m = 6:00/km
        assertEquals("M2", r.label)
        assertEquals("0.50", r.distanceKm)
        assertEquals("6:00", r.pace)
    }

    @Test
    fun zero_distance_shows_double_dash_never_zero_pace() {
        val r = row(LapType.MANUAL, 1, 0f, 15)       // serie explosiva en el sitio
        assertEquals("--", r.pace)
        assertEquals("0.00", r.distanceKm)
        assertEquals("00:15", r.time)
    }

    @Test
    fun practically_standing_still_shows_double_dash() {
        assertEquals("--", row(LapType.MANUAL, 1, 3f, 20).pace)    // 111:07 /km
    }

    @Test
    fun style_depends_only_on_type() {
        // Misma geometría que un AUTO típico, pero MANUAL: el estilo sigue al tipo, no a la distancia
        val manualOf1000 = row(LapType.MANUAL, 1, 1000f, 330)
        val autoOf200 = row(LapType.AUTO, 1, 200f, 60)
        assertTrue(manualOf1000.style.bold)
        assertTrue(manualOf1000.style.showFlag)
        assertFalse(autoOf200.style.bold)
        assertFalse(autoOf200.style.showFlag)
        assertEquals("M", manualOf1000.tag)
        assertEquals("A", autoOf200.tag)
        // y no cambia con el número ni con la posición
        assertEquals(row(LapType.MANUAL, 1, 10f, 10).style, row(LapType.MANUAL, 99, 5000f, 1800).style)
        assertEquals(row(LapType.AUTO, 1, 10f, 10).style, row(LapType.AUTO, 99, 1000f, 330).style)
    }

    @Test
    fun auto_and_manual_look_different_in_color_weight_and_background() {
        val a = LapRowFormatter.AUTO_STYLE
        val m = LapRowFormatter.MANUAL_STYLE
        assertNotEquals(a.textColorArgb, m.textColorArgb)
        assertNotEquals(a.bold, m.bold)
        assertNotEquals(a.rowBackgroundArgb, m.rowBackgroundArgb)
    }

    @Test
    fun text_colors_have_contrast_of_4_5_or_more_on_the_screen_background() {
        // Fondo de la pantalla: degradado CoolGray 0xFF36454F ↔ 0xFF2D2D2D (el más claro es el caso peor)
        val lightestBackground = 0xFF36454FL
        val darkestBackground = 0xFF2D2D2DL
        listOf(LapRowFormatter.AUTO_COLOR, LapRowFormatter.MANUAL_COLOR, LapRowFormatter.ACTIVITY_COLOR).forEach { c ->
            assertTrue(LapRowFormatter.contrastRatio(c, lightestBackground) >= 4.5)
            assertTrue(LapRowFormatter.contrastRatio(c, darkestBackground) >= 4.5)
        }
    }

    // ---- Spec 010, RF-6.7: serie de actividad ----

    private fun activity(kind: GaitKind?, n: Int, meters: Float = 400f, seconds: Int = 120) =
        LapRowFormatter.format(LapType.ACTIVITY, n, meters, seconds, Locale.US, kind)

    @Test
    fun activity_lap_label_is_its_icon_and_its_own_series_number() {
        assertEquals("🏃2", activity(GaitKind.RUN, 2).label)
        assertEquals("🚶3", activity(GaitKind.WALK, 3).label)
        assertEquals("⏸1", activity(GaitKind.STOPPED, 1).label)
        assertEquals("🏃", activity(GaitKind.RUN, 2).tag)
        // Fila sin actividad guardada (corrupta): sigue siendo de la serie, con una etiqueta neutra
        assertEquals("Ac4", activity(null, 4).label)
    }

    @Test
    fun activity_lap_keeps_time_distance_and_pace_rules() {
        val r = activity(GaitKind.RUN, 1, meters = 400f, seconds = 120)   // 2:00 por 400 m = 5:00/km
        assertEquals("0.40", r.distanceKm)
        assertEquals("02:00", r.time)
        assertEquals("5:00", r.pace)
        assertEquals("--", activity(GaitKind.STOPPED, 1, meters = 0f, seconds = 15).pace)
    }

    @Test
    fun kind_is_ignored_for_auto_and_manual() {
        assertEquals("A", LapRowFormatter.tagOf(LapType.AUTO, GaitKind.RUN))
        assertEquals("M", LapRowFormatter.tagOf(LapType.MANUAL, GaitKind.WALK))
        assertEquals("A3", LapRowFormatter.format(LapType.AUTO, 3, 1000f, 330, Locale.US, GaitKind.RUN).label)
    }

    @Test
    fun activity_style_is_its_own_and_does_not_depend_on_the_activity() {
        val s = LapRowFormatter.ACTIVITY_STYLE
        assertEquals(s, LapRowFormatter.styleOf(LapType.ACTIVITY))
        assertNotEquals(LapRowFormatter.AUTO_STYLE, s)
        assertNotEquals(LapRowFormatter.MANUAL_STYLE, s)
        assertNotEquals(LapRowFormatter.AUTO_COLOR, s.textColorArgb)
        assertNotEquals(LapRowFormatter.MANUAL_COLOR, s.textColorArgb)
        assertFalse(s.showFlag)   // la bandera es solo de las manuales
        assertEquals(activity(GaitKind.RUN, 1).style, activity(GaitKind.STOPPED, 9).style)
        // El estilo de AUTO y MANUAL no cambia con la serie nueva
        assertEquals(LapRowFormatter.AUTO_STYLE, LapRowFormatter.styleOf(LapType.AUTO))
        assertEquals(LapRowFormatter.MANUAL_STYLE, LapRowFormatter.styleOf(LapType.MANUAL))
    }

    @Test
    fun activity_banner_text_has_icon_and_name() {
        assertEquals("🏃 Corriendo", LapRowFormatter.activityBanner(GaitKind.RUN))
        assertEquals("🚶 Andando", LapRowFormatter.activityBanner(GaitKind.WALK))
        assertEquals("⏸ Parado", LapRowFormatter.activityBanner(GaitKind.STOPPED))
    }

    @Test
    fun contrast_helper_matches_known_wcag_values() {
        assertEquals(21.0, LapRowFormatter.contrastRatio(0xFFFFFFFFL, 0xFF000000L), 0.01)
        assertEquals(1.0, LapRowFormatter.contrastRatio(0xFF777777L, 0xFF777777L), 0.001)
    }

    @Test
    fun time_over_an_hour_uses_h_mm_ss() {
        assertEquals("1:02:03", LapRowFormatter.formatTime(3723))
        assertEquals("00:00", LapRowFormatter.formatTime(-4))
    }

    // --- Spec 011, RF-3.2 / RF-3.3: velocidad y cadencia de bici ---

    @Test
    fun lap_speed_is_distance_over_time_and_missing_without_either() {
        assertEquals(10.909f, LapRowFormatter.speedKmh(1000f, 330)!!, 0.001f)
        assertEquals(null, LapRowFormatter.speedKmh(0f, 330))
        assertEquals(null, LapRowFormatter.speedKmh(1000f, 0))
    }

    @Test
    fun speed_is_formatted_with_one_decimal_or_double_dash() {
        assertEquals("24.0", LapRowFormatter.formatSpeed(24.04f, Locale.US))
        assertEquals("--", LapRowFormatter.formatSpeed(null, Locale.US))
    }

    @Test
    fun bike_cadence_comes_only_from_the_sensor() {
        fun lap(source: CadenceSource, rpm: Float) = LapData(
            number = 1, startTimeSeconds = 0, endTimeSeconds = 60, distanceMeters = 300f, avgSpeedKmh = 18f,
            avgHeartRate = 0, avgCadence = rpm, steps = 90, cadenceSource = source
        )
        assertEquals("78", LapRowFormatter.bikeCadence(lap(CadenceSource.BIKE_SENSOR, 77.5f)))
        assertEquals("--", LapRowFormatter.bikeCadence(lap(CadenceSource.BIKE_SENSOR, 0f)))
        assertEquals("--", LapRowFormatter.bikeCadence(lap(CadenceSource.PEDOMETER, 77f)))
    }

    // ---------------------------------------------------------------- spec 011, T-09: actividades de bici

    @Test
    fun bike_activity_laps_use_their_icon_as_tag() {
        assertEquals("🚴", LapRowFormatter.tagOf(LapType.ACTIVITY, GaitKind.RIDE))
        assertEquals("🔥", LapRowFormatter.tagOf(LapType.ACTIVITY, GaitKind.INTERVAL))
        assertEquals("😮‍💨", LapRowFormatter.tagOf(LapType.ACTIVITY, GaitKind.RECOVERY))
        val row = LapRowFormatter.format(LapType.ACTIVITY, 2, 1500f, 300, Locale.US, kind = GaitKind.RIDE)
        assertEquals("🚴2", row.label)
        assertEquals(LapRowFormatter.ACTIVITY_STYLE, row.style)
    }

    @Test
    fun bike_activity_banners_match_rf_9_2() {
        assertEquals("🚴 Rodando", LapRowFormatter.activityBanner(GaitKind.RIDE))
        assertEquals("⏸ Parado", LapRowFormatter.activityBanner(GaitKind.STOPPED))
        assertEquals("🔥 Intervalo", LapRowFormatter.activityBanner(GaitKind.INTERVAL))
        assertEquals("😮‍💨 Recuperación", LapRowFormatter.activityBanner(GaitKind.RECOVERY))
    }
}
