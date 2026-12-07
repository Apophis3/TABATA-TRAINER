package com.tuapp.tabatatrainer.util.finish

import com.tuapp.tabatatrainer.util.finish.FinishSheetMode.ASK_DISCARD
import com.tuapp.tabatatrainer.util.finish.FinishSheetMode.NORMAL
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 019, D3 / P3: cuándo la hoja pregunta «¿Descartar?» */
class FinishSheetModeTest {

    @Test
    fun ride_shorter_than_one_minute_asks() {
        assertEquals(ASK_DISCARD, FinishSheetMode.of(isFreeRide = true, totalSeconds = 59, distanceMeters = 500f))
        assertEquals(NORMAL, FinishSheetMode.of(isFreeRide = true, totalSeconds = 60, distanceMeters = 500f))
    }

    @Test
    fun ride_shorter_than_100_m_asks() {
        assertEquals(ASK_DISCARD, FinishSheetMode.of(isFreeRide = true, totalSeconds = 600, distanceMeters = 99.9f))
        assertEquals(NORMAL, FinishSheetMode.of(isFreeRide = true, totalSeconds = 600, distanceMeters = 100f))
    }

    @Test
    fun ride_without_distance_counts_as_zero_metres() {
        assertEquals(ASK_DISCARD, FinishSheetMode.of(isFreeRide = true, totalSeconds = 600, distanceMeters = null))
    }

    @Test
    fun tabata_only_looks_at_time() {
        assertEquals(ASK_DISCARD, FinishSheetMode.of(isFreeRide = false, totalSeconds = 30, distanceMeters = null))
        assertEquals(NORMAL, FinishSheetMode.of(isFreeRide = false, totalSeconds = 240, distanceMeters = null))
        assertEquals(NORMAL, FinishSheetMode.of(isFreeRide = false, totalSeconds = 240, distanceMeters = 0f))
    }

    @Test
    fun the_short_cut_route_of_2026_12_07_would_not_ask() {
        // Sesión 2471e302: 243 s y 326,6 m; se cerró de un toque. Con el botón de mantener ya no pasa; esta hoja
        // sale NORMAL (Guardar principal) porque pasa del minuto y de los 100 m
        assertEquals(NORMAL, FinishSheetMode.of(isFreeRide = true, totalSeconds = 243, distanceMeters = 326.6f))
    }
}
