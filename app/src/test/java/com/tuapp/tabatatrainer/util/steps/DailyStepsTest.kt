package com.tuapp.tabatatrainer.util.steps

import com.tuapp.tabatatrainer.util.steps.DailySteps.CadenceSample
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

/** Spec 020, plan §2: pasos del día = móvil + 2 × vueltas de pedal */
class DailyStepsTest {

    private fun s(sec: Long, rpm: Float?, id: String = "a") = CadenceSample(id, sec * 1000, rpm)

    @Test
    fun `60 rpm durante 60 s son 60 vueltas y 120 pasos`() {
        val samples = (0L..60L).map { s(it, 60f) }
        val revs = DailySteps.pedalRevolutions(samples)
        assertEquals(60.0, revs, 1e-9)
        assertEquals(120L, DailySteps.bikeSteps(revs))
    }

    @Test
    fun `parado o sin dato no suma`() {
        val samples = listOf(s(0, 80f), s(1, 0f), s(2, null), s(3, 0f))
        assertEquals(0.0, DailySteps.pedalRevolutions(samples), 1e-9)
    }

    @Test
    fun `un hueco largo cuenta como mucho 5 s`() {
        val samples = listOf(s(0, 60f), s(100, 60f))
        assertEquals(5.0, DailySteps.pedalRevolutions(samples), 1e-9)
    }

    @Test
    fun `cada sesion va aparte y el orden de llegada da igual`() {
        val a = listOf(s(10, 60f, "a"), s(11, 60f, "a"))
        val b = listOf(s(12, 120f, "b"), s(13, 120f, "b"))
        // Mezcladas y desordenadas: el salto 11 → 12 entre sesiones no cuenta
        val revs = DailySteps.pedalRevolutions(listOf(b[1], a[1], b[0], a[0]))
        assertEquals(1.0 + 2.0, revs, 1e-9)
    }

    @Test
    fun `total suma el movil y la bici, sin movil cuenta solo la bici`() {
        assertEquals(10_200L, DailySteps.total(5_000L, 5_200L))
        assertEquals(5_200L, DailySteps.total(null, 5_200L))
    }

    @Test
    fun `el 07-12 con el Garmin da unos 10 200 pasos`() {
        // 2.600 vueltas (total_cycles del FIT) × 2 + 5.000 del widget de Samsung
        assertEquals(10_200L, DailySteps.total(5_000L, DailySteps.bikeSteps(2_600.0)))
    }

    @Test
    fun `progreso de la meta entre 0 y 1`() {
        assertEquals(0.5f, DailySteps.progress(3_000, 6_000), 1e-6f)
        assertEquals(1f, DailySteps.progress(10_200, 6_000), 1e-6f)
        assertEquals(0f, DailySteps.progress(100, 0), 1e-6f)
    }

    @Test
    fun `medianoche local`() {
        val zone = ZoneId.of("Atlantic/Canary")
        val ride = 1_796_650_285_712L   // 2026-12-07 13:31 en Canarias (WET)
        val midnight = DailySteps.startOfDay(ride, zone)
        assertEquals(java.time.LocalDate.of(2026, 12, 7).atStartOfDay(zone).toInstant().toEpochMilli(), midnight)
    }

    @Test
    fun `formato con punto de miles`() {
        assertEquals("0", DailySteps.format(0))
        assertEquals("950", DailySteps.format(950))
        assertEquals("5.000", DailySteps.format(5_000))
        assertEquals("10.200", DailySteps.format(10_200))
        assertEquals("1.234.567", DailySteps.format(1_234_567))
    }

    @Test
    fun `meta valida entre 1 000 y 100 000`() {
        assertEquals(true, DailySteps.isValidGoal(6_000))
        assertEquals(false, DailySteps.isValidGoal(999))
        assertEquals(false, DailySteps.isValidGoal(100_001))
    }

    @Test
    fun `vueltas por minuto van al minuto de la lectura y suman lo mismo`() {
        // 60 rpm de 0:59:58 a 1:00:02 (segundos 3598 a 3602)
        val samples = (3_598L..3_602L).map { s(it, 60f) }
        val byMinute = DailySteps.revolutionsByMinute(samples)
        assertEquals(mapOf(59 * 60_000L to 1.0, 60 * 60_000L to 3.0), byMinute)
        assertEquals(DailySteps.pedalRevolutions(samples), byMinute.values.sum(), 1e-9)
    }

    @Test
    fun `minutos sin pedaleo no aparecen`() {
        val samples = listOf(s(0, 0f), s(1, 0f), s(2, null))
        assertEquals(emptyMap<Long, Double>(), DailySteps.revolutionsByMinute(samples))
    }
}
