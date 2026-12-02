package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.laps.HeartRateCardLayout.SINGLE_HR1
import com.tuapp.tabatatrainer.util.laps.HeartRateCardLayout.SINGLE_HR2
import com.tuapp.tabatatrainer.util.laps.HeartRateCardLayout.SPLIT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartRateCardPolicyTest {

    @Test
    fun `detalle sin pulso de HR2 - no se muestra HR2`() {
        assertEquals(false, HeartRateCardPolicy.hasHr2(listOf(null, null), null, null))
        assertEquals(false, HeartRateCardPolicy.hasHr2(listOf(0, null), 0, 0))
        assertEquals(false, HeartRateCardPolicy.hasHr2(emptyList(), null, null))
    }

    @Test
    fun `detalle con algun pulso de HR2 - se muestra HR2`() {
        assertEquals(true, HeartRateCardPolicy.hasHr2(listOf(null, 0, 132), null, null))
        // Ruta antigua sin lecturas por segundo: cuentan las medias guardadas en la sesión
        assertEquals(true, HeartRateCardPolicy.hasHr2(emptyList(), 128, null))
        assertEquals(true, HeartRateCardPolicy.hasHr2(emptyList(), null, 150))
    }

    @Test
    fun `dos bandas con senal - tarjeta partida`() {
        assertEquals(SPLIT, HeartRateCardPolicy.desired(true, true, SINGLE_HR1))
    }

    @Test
    fun `solo una con senal - tarjeta unica de ese hueco`() {
        assertEquals(SINGLE_HR1, HeartRateCardPolicy.desired(true, false, SPLIT))
        assertEquals(SINGLE_HR2, HeartRateCardPolicy.desired(false, true, SPLIT))
    }

    @Test
    fun `ninguna con senal - se queda como estaba`() {
        assertEquals(SINGLE_HR2, HeartRateCardPolicy.desired(false, false, SINGLE_HR2))
        assertEquals(SPLIT, HeartRateCardPolicy.desired(false, false, SPLIT))
    }

    @Test
    fun `de unica a partida espera mas que la frescura - un dato suelto no parte la tarjeta`() {
        assertTrue(HeartRateCardPolicy.holdMs(SINGLE_HR1, SPLIT) > HeartRateCardPolicy.STALE_MS)
        assertTrue(HeartRateCardPolicy.holdMs(SINGLE_HR2, SPLIT) > HeartRateCardPolicy.STALE_MS)
    }

    @Test
    fun `de partida a unica y entre unicas espera poco - sin cambio no espera`() {
        assertEquals(HeartRateCardPolicy.DEFAULT_HOLD_MS, HeartRateCardPolicy.holdMs(SPLIT, SINGLE_HR1))
        assertEquals(HeartRateCardPolicy.DEFAULT_HOLD_MS, HeartRateCardPolicy.holdMs(SINGLE_HR1, SINGLE_HR2))
        assertEquals(0L, HeartRateCardPolicy.holdMs(SPLIT, SPLIT))
    }
}
