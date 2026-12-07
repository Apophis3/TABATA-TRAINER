package com.tuapp.tabatatrainer.util.steps

import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 021, plan §3: hora del reloj de cada lectura del sensor de pasos (lotes de 60 s) */
class PedometerTimeTest {

    private val now = 1_796_640_000_000L          // 07/12/2026 10:40 UTC
    private val elapsedNow = 5_000_000_000_000L   // ~83 min desde el encendido, en ns

    @Test
    fun `una lectura de hace 45 s va 45 s atras`() {
        val event = elapsedNow - 45_000_000_000L
        assertEquals(now - 45_000L, PedometerTime.eventWallTime(event, now, elapsedNow))
    }

    @Test
    fun `una lectura de ahora mismo es la hora actual`() {
        assertEquals(now, PedometerTime.eventWallTime(elapsedNow, now, elapsedNow))
    }

    @Test
    fun `una lectura en el futuro toma la hora actual`() {
        assertEquals(now, PedometerTime.eventWallTime(elapsedNow + 2_000_000_000L, now, elapsedNow))
    }

    @Test
    fun `una lectura de hace mas de un dia toma la hora actual`() {
        val event = elapsedNow - (PedometerTime.MAX_AGE_MS + 1_000L) * 1_000_000L
        assertEquals(now, PedometerTime.eventWallTime(event, now, elapsedNow))
    }

    @Test
    fun `un lote de un minuto reparte las lecturas en su minuto real y no en el de llegada`() {
        // Pedaleo hasta las 10:39:00; el lote llega a las 10:40:00 con lecturas de 10:39:10 y 10:39:50
        val a = PedometerTime.eventWallTime(elapsedNow - 50_000_000_000L, now, elapsedNow)
        val b = PedometerTime.eventWallTime(elapsedNow - 10_000_000_000L, now, elapsedNow)
        assertEquals(now - 60_000L, DailySteps.minuteStart(a))
        assertEquals(now - 60_000L, DailySteps.minuteStart(b))
    }
}
