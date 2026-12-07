package com.tuapp.tabatatrainer.util.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 021, plan §1: lecturas del contador del móvil → pasos por minuto */
class StepMinuteAccumulatorTest {

    private val t0 = 1_796_601_600_000L // 07/12/2026 00:00 UTC
    private fun at(h: Int, m: Int, s: Int = 0) = t0 + ((h * 60L + m) * 60L + s) * 1000L

    @Test
    fun `la primera lectura solo fija la base`() {
        val acc = StepMinuteAccumulator()
        assertNull(acc.onReading(5_000, at(10, 0), bootCount = 7))
        assertEquals(StepMinuteAccumulator.Base(5_000, 7), acc.base)
    }

    @Test
    fun `la diferencia va al minuto de la lectura`() {
        val acc = StepMinuteAccumulator()
        acc.onReading(1_000, at(10, 0, 5), 7)
        assertEquals(StepMinute(at(10, 0), 50), acc.onReading(1_050, at(10, 0, 30), 7))
        assertEquals(StepMinute(at(10, 1), 20), acc.onReading(1_070, at(10, 1, 59), 7))
    }

    @Test
    fun `sin pasos nuevos no devuelve nada`() {
        val acc = StepMinuteAccumulator()
        acc.onReading(1_000, at(10, 0), 7)
        assertNull(acc.onReading(1_000, at(10, 1), 7))
    }

    @Test
    fun `tras reiniciar el movil el contador empieza de 0`() {
        val acc = StepMinuteAccumulator()
        acc.onReading(8_000, at(9, 0), 7)
        // Otro arranque: aunque el valor sea mayor, son todos pasos nuevos
        assertEquals(StepMinute(at(11, 0), 9_000), acc.onReading(9_000, at(11, 0), 8))
        assertEquals(StepMinute(at(11, 5), 100), acc.onReading(9_100, at(11, 5), 8))
    }

    @Test
    fun `si el contador baja con el mismo arranque tambien cuenta desde 0`() {
        val acc = StepMinuteAccumulator()
        acc.onReading(8_000, at(9, 0), 7)
        assertEquals(StepMinute(at(9, 30), 40), acc.onReading(40, at(9, 30), 7))
    }

    @Test
    fun `sigue desde la base guardada tras cerrarse el proceso`() {
        val acc = StepMinuteAccumulator(StepMinuteAccumulator.Base(1_000, 7))
        assertEquals(StepMinute(at(12, 0), 200), acc.onReading(1_200, at(12, 0, 10), 7))
    }
}
