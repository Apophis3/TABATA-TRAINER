package com.tuapp.tabatatrainer.util.steps

import com.tuapp.tabatatrainer.util.profile.Sex
import com.tuapp.tabatatrainer.util.steps.DailyActivitySummary.BikeRide
import com.tuapp.tabatatrainer.util.steps.DailyActivitySummary.Body
import com.tuapp.tabatatrainer.util.steps.DailyActivitySummary.ProfileField
import com.tuapp.tabatatrainer.util.steps.DailySteps.CadenceSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZoneOffset

/** Spec 021, plan §1: resumen del día (P5–P10) */
class DailyActivitySummaryTest {

    private val utc = ZoneOffset.UTC
    private val t0 = 1_796_601_600_000L // 07/12/2026 00:00 UTC
    private fun at(h: Int, m: Int, s: Int = 0) = t0 + ((h * 60L + m) * 60L + s) * 1000L
    private val noon = at(12, 0)

    private val man = Body(weightKg = 80f, heightCm = 180, ageYears = 45, sex = Sex.MALE)
    private val nobody = Body(null, null, null, null)

    /** [rpm] durante [seconds] s desde [startMs], una lectura por segundo */
    private fun pedal(startMs: Long, seconds: Int, rpm: Float = 60f, id: String = "s") =
        (0..seconds).map { CadenceSample(id, startMs + it * 1000L, rpm) }

    private fun compute(
        steps: List<StepMinute> = emptyList(),
        cadence: List<CadenceSample> = emptyList(),
        rides: List<BikeRide> = emptyList(),
        body: Body = man,
        stride: Double? = null,
        now: Long = noon,
        zone: ZoneId = utc,
        free: List<BikeMinute> = emptyList(),
    ) = DailyActivitySummary.compute(steps, cadence, rides, body, stride, t0, now, zone, free)

    @Test
    fun `los pasos del movil de un minuto con pedaleo no cuentan como caminando`() {
        val s = compute(
            steps = listOf(StepMinute(at(8, 0), 100), StepMinute(at(8, 1), 30), StepMinute(at(9, 0), 200)),
            cadence = pedal(at(9, 0), 10), // 10 vueltas en el minuto 9:00
        )
        assertEquals(130L, s.walkingSteps)
        assertEquals(20L, s.bikeSteps)
        assertEquals(150L, s.totalSteps)
    }

    @Test
    fun `tiempo de actividad son los minutos con 60 pasos o mas y los de pedaleo`() {
        val s = compute(
            steps = listOf(StepMinute(at(8, 0), 60), StepMinute(at(8, 1), 59), StepMinute(at(8, 2), 120)),
            cadence = pedal(at(9, 0, 30), 90), // de 9:00:30 a 9:02:00 → minutos 9:00, 9:01 y 9:02
        )
        assertEquals(2 + 3, s.activeMinutes)
    }

    @Test
    fun `barras por hora con caminando y bici`() {
        val s = compute(
            steps = listOf(StepMinute(at(8, 0), 100), StepMinute(at(8, 59), 50), StepMinute(at(23, 10), 7)),
            cadence = pedal(at(17, 0), 60),
        )
        assertEquals(24, s.hourly.size)
        assertEquals(150L, s.hourly[8].walkingSteps)
        assertEquals(7L, s.hourly[23].walkingSteps)
        assertEquals(120L, s.hourly[17].bikeSteps)
        assertEquals(0L, s.hourly[12].walkingSteps + s.hourly[12].bikeSteps)
    }

    @Test
    fun `las barras van por la hora local`() {
        // 07:30 UTC son las 8:30 en Madrid en diciembre
        val s = compute(steps = listOf(StepMinute(at(7, 30), 100)), zone = ZoneId.of("Europe/Madrid"))
        assertEquals(100L, s.hourly[8].walkingSteps)
        assertEquals(0L, s.hourly[7].walkingSteps)
    }

    @Test
    fun `distancia con la zancada por la altura y los km de bici`() {
        val s = compute(steps = listOf(StepMinute(at(8, 0), 1_000)), rides = listOf(BikeRide(10.0, 0, null)))
        assertEquals(0.747, s.walkingKm!!, 1e-9) // 1.000 × 1,80 m × 0,415
        assertEquals(10.747, s.distanceKm!!, 1e-9)
    }

    @Test
    fun `la zancada medida manda sobre la altura`() {
        val s = compute(steps = listOf(StepMinute(at(8, 0), 1_000)), stride = 0.8)
        assertEquals(0.8, s.walkingKm!!, 1e-9)
    }

    @Test
    fun `calorias de caminar son medio kcal por kg y km`() {
        val s = compute(steps = listOf(StepMinute(at(8, 0), 1_000)), stride = 0.8)
        assertEquals(0.5 * 80 * 0.8, s.activityKcal!!, 1e-9)
    }

    @Test
    fun `bici con pulso por Keytel y sin pulso por 6 MET`() {
        val hour = 3_600_000L
        val withHr = compute(rides = listOf(BikeRide(20.0, hour, avgHr = 124)))
        assertEquals(689.98853, withHr.activityKcal!!, 1e-4)
        val noHr = compute(rides = listOf(BikeRide(20.0, hour, avgHr = null)))
        assertEquals(6.0 * 80 * 1.0, noHr.activityKcal!!, 1e-9)
    }

    @Test
    fun `Keytel de mujer`() {
        val woman = Body(60f, 165, 30, Sex.FEMALE)
        val s = compute(rides = listOf(BikeRide(8.0, 30 * 60_000L, avgHr = 140)), body = woman)
        assertEquals(264.20507, s.activityKcal!!, 1e-4)
    }

    @Test
    fun `reposo por Mifflin-St Jeor en la parte del dia pasada y total`() {
        val s = compute(steps = listOf(StepMinute(at(8, 0), 1_000)), stride = 0.8, now = noon)
        assertEquals(1_705.0 / 2, s.restingKcal!!, 1e-9) // 10·80 + 6,25·180 − 5·45 + 5 = 1.705 al día
        assertEquals(1_705.0 / 2 + 32.0, s.totalKcal!!, 1e-9)

        val woman = compute(body = Body(60f, 165, 30, Sex.FEMALE), now = at(23, 59, 59) + 1000)
        assertEquals(1_320.25, woman.restingKcal!!, 1e-9) // día entero
    }

    @Test
    fun `pasado el dia el reposo no pasa de 24 h`() {
        val s = compute(now = t0 + 30 * 3_600_000L)
        assertEquals(1_705.0, s.restingKcal!!, 1e-9)
    }

    @Test
    fun `sin perfil salen los pasos y el tiempo, y se dice que falta`() {
        val s = compute(
            steps = listOf(StepMinute(at(8, 0), 100)),
            rides = listOf(BikeRide(5.0, 600_000L, avgHr = 130)),
            body = nobody,
        )
        assertEquals(100L, s.walkingSteps)
        assertEquals(1, s.activeMinutes)
        assertNull(s.walkingKm)
        assertNull(s.distanceKm)
        assertNull(s.activityKcal)
        assertNull(s.restingKcal)
        assertNull(s.totalKcal)
        assertEquals(ProfileField.entries.toSet(), s.missing)
    }

    @Test
    fun `sin sexo hay kcal de actividad sin pulso pero no total`() {
        val s = compute(
            steps = listOf(StepMinute(at(8, 0), 1_000)),
            rides = listOf(BikeRide(5.0, 3_600_000L, avgHr = null)),
            body = man.copy(sex = null),
            stride = 0.8,
        )
        assertEquals(32.0 + 480.0, s.activityKcal!!, 1e-9)
        assertNull(s.restingKcal)
        assertNull(s.totalKcal)
        assertEquals(setOf(ProfileField.SEX), s.missing)
    }

    @Test
    fun `un dia sin nada da ceros`() {
        val s = compute()
        assertEquals(0L, s.totalSteps)
        assertEquals(0, s.activeMinutes)
        assertEquals(0.0, s.distanceKm!!, 1e-9)
        assertEquals(0.0, s.activityKcal!!, 1e-9)
        assertTrue(s.missing.isEmpty())
    }

    // Spec 023: vueltas sin sesión

    @Test
    fun `las vueltas sin sesion suman a la bici y ese minuto no cuenta como caminando`() {
        val s = compute(
            steps = listOf(StepMinute(at(18, 0), 40), StepMinute(at(18, 1), 90)),
            free = listOf(BikeMinute(at(18, 0), 70), BikeMinute(at(18, 2), 80)),
        )
        assertEquals(90L, s.walkingSteps)
        assertEquals(2L * (70 + 80), s.bikeSteps)
        assertEquals(90L + 300L, s.totalSteps)
    }

    @Test
    fun `las vueltas sin sesion entran en actividad y barras junto a las de las sesiones`() {
        val s = compute(
            cadence = pedal(at(9, 0), 60),                                   // 60 vueltas, minutos 9:00 y 9:01
            free = listOf(BikeMinute(at(9, 5), 10), BikeMinute(at(17, 30), 75)),
        )
        assertEquals(2 + 2, s.activeMinutes)
        assertEquals(2L * (60 + 10), s.hourly[9].bikeSteps)
        assertEquals(150L, s.hourly[17].bikeSteps)
        assertEquals(2L * (60 + 10 + 75), s.bikeSteps)
    }

    @Test
    fun `en un minuto con sesion y contador cuenta el mayor y no se suman`() {
        // La escucha cuenta también durante la sesión (P4): mismo pedaleo medido dos veces
        val s = compute(
            cadence = pedal(at(9, 0), 60),                                   // minutos 9:00 (59) y 9:01 (1)
            free = listOf(BikeMinute(at(9, 0), 58), BikeMinute(at(9, 1), 3), BikeMinute(at(9, 2), 20)),
        )
        assertEquals(2L * (59 + 3 + 20), s.bikeSteps)                     // 9:00 sesión, 9:01 contador (play a mitad)
        assertEquals(3, s.activeMinutes)
        assertEquals(2L * (59 + 3 + 20), s.hourly[9].bikeSteps)
    }

    @Test
    fun `minuto con pausa de la sesion cuenta lo que dio el sensor`() {
        // Tabata del 09/12: descanso con 68 s en pausa → sesión 4 vueltas, contador 23
        val s = compute(
            cadence = pedal(at(9, 25), 10, rpm = 24f),
            free = listOf(BikeMinute(at(9, 25), 23)),
        )
        assertEquals(46L, s.bikeSteps)
        assertEquals(1, s.activeMinutes)
    }

    @Test
    fun `las calorias sin sesion no cuentan los minutos de la sesion`() {
        val s = compute(
            cadence = pedal(at(9, 0), 60),
            free = listOf(BikeMinute(at(9, 0), 58), BikeMinute(at(18, 0), 80)),
            body = man,
        )
        val onlySession = compute(cadence = pedal(at(9, 0), 60), body = man)
        assertEquals(onlySession.activityKcal!! + 6.0 * 80 / 60.0, s.activityKcal!!, 1e-9)   // 1 min a 6 MET
    }

    @Test
    fun `calorias de las vueltas sin sesion por 6 MET y sin distancia`() {
        val free = (0 until 30).map { BikeMinute(at(18, it), 80) }        // 30 min pedaleando
        val s = compute(free = free)
        assertEquals(6.0 * 80 * 0.5, s.activityKcal!!, 1e-9)
        assertEquals(0.0, s.bikeKm, 1e-9)
        assertEquals(0.0, s.distanceKm!!, 1e-9)
    }

    @Test
    fun `sin peso las vueltas sin sesion no dan calorias y se dice que falta`() {
        val s = compute(free = listOf(BikeMinute(at(18, 0), 80)), body = man.copy(weightKg = null))
        assertEquals(160L, s.bikeSteps)
        assertNull(s.activityKcal)
        assertTrue(ProfileField.WEIGHT in s.missing)
    }

    @Test
    fun `un minuto con mas de 300 vueltas no cuenta`() {
        val s = compute(free = listOf(BikeMinute(at(17, 5), 65_069), BikeMinute(at(17, 6), 80)))
        assertEquals(160L, s.bikeSteps)
        assertEquals(1, s.activeMinutes)
    }

    @Test
    fun `minutos sin vueltas no cuentan`() {
        val s = compute(steps = listOf(StepMinute(at(18, 0), 70)), free = listOf(BikeMinute(at(18, 0), 0)))
        assertEquals(70L, s.walkingSteps)
        assertEquals(0L, s.bikeSteps)
        assertEquals(0.5 * 80 * (70 * 1.80 * 0.415 / 1000.0), s.activityKcal!!, 1e-9)   // solo caminar
    }
}
