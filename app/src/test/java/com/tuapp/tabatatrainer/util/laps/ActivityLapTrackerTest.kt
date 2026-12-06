package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.laps.GaitKind.INTERVAL
import com.tuapp.tabatatrainer.util.laps.GaitKind.RECOVERY
import com.tuapp.tabatatrainer.util.laps.GaitKind.RIDE
import com.tuapp.tabatatrainer.util.laps.GaitKind.RUN
import com.tuapp.tabatatrainer.util.laps.GaitKind.STOPPED
import com.tuapp.tabatatrainer.util.laps.GaitKind.WALK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Spec 010, T-06: vueltas por actividad en directo (`plan.md` §5.1–§5.2) */
class ActivityLapTrackerTest {

    private val t0 = 1_000_000L

    /** Salida sintética: un segundo por muestra, con distancia, pasos y desnivel acumulados */
    private class Track(private val t0: Long) {
        val seconds = mutableListOf<ActivitySecond>()
        private var t = 0
        private var d = 0f
        private var steps = 0
        private var gain = 0f

        fun add(
            n: Int, speedKmh: Float, spm: Int?,
            hr1: Int? = null, hr2: Int? = null, bike1: Float? = null, stepsPerSec: Int = 0, gainPerSec: Float = 0f,
            bike2: Float? = null
        ): Track {
            repeat(n) {
                seconds += ActivitySecond(
                    tSec = t, wallMs = t0 + t * 1000L, distanceM = d, speedKmh = speedKmh, spm = spm,
                    hr1 = hr1, hr2 = hr2, bikeCadence1 = bike1, bikeCadence2 = bike2, steps = steps, elevationGainM = gain
                )
                d += speedKmh / 3.6f
                steps += stepsPerSec
                gain += gainPerSec
                t++
            }
            return this
        }

        fun walk(n: Int) = add(n, 5f, 115)
        fun run(n: Int) = add(n, 10f, 160)
        fun stop(n: Int) = add(n, 0f, 0)

        val last: ActivitySecond get() = seconds.last()
        val samples: List<GaitSample> get() = seconds.map { it.toGaitSample() }
    }

    private fun track() = Track(t0)

    /** Vueltas fijadas en directo (con el segundo en que quedaron fijas) y las de `finish` */
    private class Run(val fixedAt: List<Pair<Int, ActivityLap>>, val finished: List<ActivityLap>, val changes: List<Pair<Int, GaitKind>>) {
        val all: List<ActivityLap> get() = fixedAt.map { it.second } + finished
    }

    private fun live(
        track: Track,
        sensitivity: GaitSensitivity = GaitSensitivity.NORMAL,
        classifier: GaitClassify = GaitClassifier::classify
    ): Run {
        val tracker = ActivityLapTracker(sensitivity, classifier)
        val fixed = mutableListOf<Pair<Int, ActivityLap>>()
        val changes = mutableListOf<Pair<Int, GaitKind>>()
        track.seconds.forEach { s ->
            val tick = tracker.onSecond(s)
            tick.fixed.forEach { fixed += s.tSec to it }
            tick.changedTo?.let { changes += s.tSec to it }
        }
        val last = track.last
        return Run(fixed, tracker.finish(last.tSec, last.wallMs, last.distanceM), changes)
    }

    /** Lo que da la fase A, con la regla de RF-6.6 (la última vuelta de < 5 s no se guarda) */
    private fun expected(
        track: Track,
        sensitivity: GaitSensitivity,
        classifier: GaitClassify = GaitClassifier::classify
    ): List<GaitSegment> {
        val segments = GaitSegmenter.segment(track.samples, sensitivity, classifier)
        return if (segments.isNotEmpty() && segments.last().durationSec < LapGuard.MIN_DURATION_SECONDS)
            segments.dropLast(1) else segments
    }

    // ------------------------------------------------------------------ directo = diferido (RF-6.5)

    /** Igual que en `GaitSegmenterTest`: tramos de 1–90 s de andar, correr, parar o zona dudosa */
    private fun messyTrack(seed: Int): Track {
        val rnd = Random(seed)
        val track = track()
        repeat(40) {
            val s = rnd.nextInt(1, 91)
            when (rnd.nextInt(5)) {
                0 -> track.walk(s)
                1 -> track.run(s)
                2 -> track.stop(s)
                3 -> track.add(s, 6.5f, 140)
                else -> track.add(s, rnd.nextFloat() * 12f, if (rnd.nextBoolean()) null else rnd.nextInt(0, 180))
            }
        }
        return track
    }

    /** Salidas de pocos segundos, donde todos los tramos son cortos */
    private fun tinyTrack(seed: Int): Track {
        val rnd = Random(seed)
        val track = track()
        repeat(rnd.nextInt(1, 5)) {
            val s = rnd.nextInt(1, 9)
            when (rnd.nextInt(3)) {
                0 -> track.walk(s)
                1 -> track.run(s)
                else -> track.stop(s)
            }
        }
        return track
    }

    @Test
    fun live_laps_equal_phase_a_segments_on_random_rides() {
        for (seed in 1..60) {
            val track = messyTrack(seed)
            for (sensitivity in GaitSensitivity.values()) {
                val run = live(track, sensitivity)
                assertEquals("semilla $seed, $sensitivity", expected(track, sensitivity), run.all.map { it.toSegment() })
            }
        }
    }

    @Test
    fun live_laps_equal_phase_a_segments_on_tiny_rides() {
        for (seed in 1..100) {
            val track = tinyTrack(seed)
            for (sensitivity in GaitSensitivity.values()) {
                assertEquals(
                    "semilla $seed, $sensitivity",
                    expected(track, sensitivity), live(track, sensitivity).all.map { it.toSegment() }
                )
            }
        }
    }

    @Test
    fun a_lap_is_fixed_only_after_its_whole_window_and_never_changes() {
        for (seed in 1..20) {
            val track = messyTrack(seed)
            val sensitivity = GaitSensitivity.NORMAL
            val run = live(track, sensitivity)
            run.fixedAt.zipWithNext().forEach { (a, b) -> assertTrue(a.first <= b.first) }
            run.fixedAt.forEach { (at, lap) ->
                // Queda fija cuando el tramo siguiente ya dura al menos su mínimo (10 s si es parada), nunca antes
                assertTrue("semilla $seed: fija en $at, acaba en ${lap.endSec}", at >= lap.endSec + sensitivity.stopMinSec)
            }
            // Contiguas y alternando actividad
            run.all.zipWithNext().forEach { (a, b) ->
                assertEquals(a.endSec, b.startSec)
                assertEquals(a.endM, b.startM, 0f)
                assertTrue(a.kind != b.kind)
            }
        }
    }

    // ------------------------------------------------------------------ cuándo queda fija (§5.1)

    @Test
    fun walk_lap_is_fixed_when_running_reaches_its_minimum() {
        // Ejemplo de plan.md §5.1: corres desde 2:02 → se confirma a 2:16 → «Andando 0:00–2:02» queda fija a 2:32
        val track = track().walk(122).run(100)
        val run = live(track)

        assertEquals(listOf(136 to RUN), run.changes)          // aviso al confirmarse (D1)
        assertEquals(1, run.fixedAt.size)
        val (at, lap) = run.fixedAt.single()
        assertEquals(152, at)                                   // 122 + 30 s de tramo mínimo
        assertEquals(WALK, lap.kind)
        assertEquals(0 to 122, lap.startSec to lap.endSec)
        assertEquals(0f, lap.startM, 0f)
        assertEquals(track.seconds[122].distanceM, lap.endM, 0f)

        val final = run.finished.single()
        assertEquals(RUN, final.kind)
        assertEquals(122 to track.last.tSec, final.startSec to final.endSec)
    }

    @Test
    fun a_pending_stop_delays_fixing_because_the_cut_is_retroactive() {
        // Aclarado en la T-06: a 2:10 (130 s) correr lleva 30 s, pero hay una parada sin confirmar desde 125.
        // Al confirmarse (134), correr acaba en 125: 25 s, corto, y se une a andar.
        val track = track().walk(100).run(25).stop(40)
        val run = live(track)

        assertTrue(run.fixedAt.none { it.first < 135 })
        val (at, lap) = run.fixedAt.single()
        assertEquals(135, at)                                   // la parada ya dura su mínimo (10 s)
        assertEquals(WALK, lap.kind)
        assertEquals(0 to 125, lap.startSec to lap.endSec)      // incluye los 25 s de correr
        assertEquals(STOPPED, run.finished.single().kind)
        assertEquals(125, run.finished.single().startSec)
    }

    @Test
    fun short_run_is_merged_into_the_walk_and_no_lap_is_fixed() {
        val track = track().walk(120).run(20).walk(120)
        val run = live(track)

        assertTrue(run.fixedAt.isEmpty())
        val only = run.finished.single()
        assertEquals(WALK, only.kind)
        assertEquals(0 to track.last.tSec, only.startSec to only.endSec)
        // El cambio a correr sí se confirmó (avisó, D1), aunque no haya vuelta de correr
        assertEquals(listOf(RUN, WALK), run.changes.map { it.second })
    }

    @Test
    fun leading_short_segment_joins_the_first_lap() {
        val track = track().run(20).walk(100).run(60)
        val run = live(track)

        assertEquals(150, run.fixedAt.single().first)
        val first = run.fixedAt.single().second
        assertEquals(WALK, first.kind)
        assertEquals(0 to 120, first.startSec to first.endSec)
        assertEquals(t0, first.startWallMs)
        assertEquals(RUN, run.finished.single().kind)
    }

    // ------------------------------------------------------------------ finish (RF-2.6, RF-6.6)

    @Test
    fun final_lap_shorter_than_five_seconds_is_not_saved() {
        val tiny = track().walk(3)
        assertTrue(live(tiny).all.isEmpty())

        val fiveSeconds = track().walk(6)                       // segundos 0..5: dura 5 s
        val lap = live(fiveSeconds).finished.single()
        assertEquals(5, lap.durationSec)
    }

    @Test
    fun finish_closes_at_the_stop_time_and_wall_clock() {
        // Se para estando en pausa: el fin llega después del último segundo recibido
        val track = track().walk(100).run(60)
        val tracker = ActivityLapTracker()
        track.seconds.forEach { tracker.onSecond(it) }
        val laps = tracker.finish(200, t0 + 999_000L, 400f)

        val final = laps.last()
        assertEquals(RUN, final.kind)
        assertEquals(200, final.endSec)
        assertEquals(400f, final.endM, 0f)
        assertEquals(t0 + 999_000L, final.endWallMs)
    }

    @Test
    fun finish_without_seconds_gives_nothing_and_the_tracker_can_be_reused() {
        val tracker = ActivityLapTracker()
        assertTrue(tracker.finish(0, t0, 0f).isEmpty())

        track().walk(50).seconds.forEach { tracker.onSecond(it) }
        assertEquals(1, tracker.finish(49, t0 + 49_000, 60f).size)

        // Tras finish queda vacío: una ruta nueva empieza de cero
        val again = track().run(40)
        again.seconds.forEach { tracker.onSecond(it) }
        val lap = tracker.finish(again.last.tSec, again.last.wallMs, again.last.distanceM).single()
        assertEquals(RUN, lap.kind)
        assertEquals(0, lap.startSec)
    }

    @Test
    fun changed_to_is_reported_only_on_the_confirmation_second() {
        val run = live(track().walk(60).stop(30).walk(60))
        assertEquals(listOf(69 to STOPPED, 104 to WALK), run.changes)   // 60 + 10 − 1; 90 + 15 − 1
    }

    // ------------------------------------------------------------------ métricas (RF-6.3)

    @Test
    fun metrics_are_computed_over_each_lap_only() {
        val track = track()
            .add(100, 5f, 115, hr1 = 100, stepsPerSec = 2, gainPerSec = 0.1f)
            .add(100, 10f, 160, hr1 = 150, stepsPerSec = 3)
        val run = live(track)
        val walk = run.fixedAt.single().second
        val runLap = run.finished.single()

        assertEquals(WALK, walk.kind)
        assertEquals(0 to 100, walk.startSec to walk.endSec)
        assertEquals(100, walk.avgHr)
        assertEquals(100, walk.maxHr)
        assertEquals(5f, walk.maxSpeedKmh, 0f)
        assertEquals(5f, walk.avgSpeedKmh, 0.01f)
        assertEquals(200, walk.steps)                            // contadores en 100 − en 0
        assertEquals(10f, walk.elevationGainM!!, 0.01f)
        assertEquals(CadenceSource.PEDOMETER, walk.cadenceSource)
        assertNull(walk.avgBikeCadence)
        assertEquals(t0, walk.startWallMs)
        assertEquals(t0 + 100_000L, walk.endWallMs)

        assertEquals(RUN, runLap.kind)
        assertEquals(150, runLap.avgHr)
        assertEquals(10f, runLap.maxSpeedKmh, 0f)
        assertEquals(99 * 3, runLap.steps)                       // hasta el último segundo (199)
        assertEquals(0f, runLap.elevationGainM!!, 0.01f)
        assertEquals(runLap.startWallMs, walk.endWallMs)
        // Las vueltas no cuentan nada dos veces
        assertEquals(track.last.steps, (walk.steps ?: 0) + (runLap.steps ?: 0))
    }

    @Test
    fun hr2_and_bike_cadence_are_used_when_there_is_no_hr1() {
        val track = track()
            .add(60, 5f, 115, hr2 = 110, bike1 = 80f)
            .add(60, 10f, 160, hr1 = 140, hr2 = 120)
        val run = live(track)
        val walk = run.fixedAt.single().second
        val runLap = run.finished.single()

        assertEquals(110, walk.avgHr)                            // solo HR2 → HR2
        assertEquals(80f, walk.avgBikeCadence!!, 0f)
        assertEquals(CadenceSource.BIKE_SENSOR, walk.cadenceSource)
        assertEquals(140, runLap.avgHr)                          // HR1 manda si lo hay
        assertNull(runLap.avgBikeCadence)
    }

    @Test
    fun lap_without_counters_has_no_steps_nor_elevation() {
        val track = Track(t0)
        repeat(40) { t ->
            track.seconds += ActivitySecond(tSec = t, wallMs = t0 + t * 1000L, distanceM = t * 2f, speedKmh = 7.2f, spm = null)
        }
        val lap = live(track).finished.single()
        assertNull(lap.steps)
        assertNull(lap.elevationGainM)
        assertNull(lap.avgHr)
        assertEquals(CadenceSource.NONE, lap.cadenceSource)
    }

    // ------------------------------------------------------------------ bici (spec 011, T-08; RF-8.1)

    /** Salida en bici: tramos de 1–90 s parado, rodando suave o fuerte, bajando sin pedalear o en zona dudosa */
    private fun messyBikeTrack(seed: Int, tiny: Boolean = false): Track {
        val rnd = Random(seed)
        val track = track()
        repeat(if (tiny) rnd.nextInt(1, 5) else 40) {
            val s = if (tiny) rnd.nextInt(1, 9) else rnd.nextInt(1, 91)
            val c2 = rnd.nextBoolean()   // el cadenciómetro en C1 o en C2
            fun cad(n: Int, speed: Float, rpm: Float?) =
                if (c2) track.add(n, speed, null, bike2 = rpm) else track.add(n, speed, null, bike1 = rpm)
            when (rnd.nextInt(5)) {
                0 -> cad(s, 0f, null)
                1 -> cad(s, 18f, 60f)
                2 -> cad(s, 28f, 95f)
                3 -> cad(s, 30f, null)
                else -> cad(s, rnd.nextFloat() * 8f, if (rnd.nextBoolean()) null else rnd.nextFloat() * 110f)
            }
        }
        return track
    }

    @Test
    fun live_bike_laps_equal_phase_a_segments_on_random_rides() {
        for (classifier in listOf<GaitClassify>(BikeClassifier::bySpeed, BikeClassifier::byCadence)) {
            for (seed in 1..60) {
                for (tiny in listOf(false, true)) {
                    val track = messyBikeTrack(seed, tiny)
                    for (sensitivity in GaitSensitivity.values()) {
                        assertEquals(
                            "semilla $seed, ${if (tiny) "corta" else "larga"}, $sensitivity",
                            expected(track, sensitivity, classifier),
                            live(track, sensitivity, classifier).all.map { it.toSegment() }
                        )
                    }
                }
            }
        }
    }

    @Test
    fun the_detector_sees_the_cadence_of_c1_or_else_of_c2() {
        fun second(c1: Float?, c2: Float?) =
            ActivitySecond(tSec = 0, wallMs = t0, distanceM = 0f, speedKmh = 0f, bikeCadence1 = c1, bikeCadence2 = c2)
        assertEquals(80f, second(80f, 60f).toGaitSample().bikeCadence)
        assertEquals(60f, second(null, 60f).toGaitSample().bikeCadence)
        assertEquals(60f, second(0f, 60f).toGaitSample().bikeCadence)
        assertNull(second(null, 0f).toGaitSample().bikeCadence)
    }

    @Test
    fun bike_laps_carry_bike_activities_and_their_cadence() {
        val track = track()
            .add(60, 20f, null, bike2 = 60f)     // cadenciómetro de carretera en C2
            .add(40, 28f, null, bike2 = 95f)
            .add(60, 20f, null, bike2 = 60f)
        val byCadence = live(track, classifier = BikeClassifier::byCadence)
        assertEquals(listOf(RECOVERY, INTERVAL, RECOVERY), byCadence.all.map { it.kind })
        assertEquals(listOf(74 to INTERVAL, 114 to RECOVERY), byCadence.changes)   // 60 + 15 − 1; 100 + 15 − 1
        assertEquals(95f, byCadence.all[1].avgBikeCadence!!, 0f)
        assertEquals(CadenceSource.BIKE_SENSOR, byCadence.all[1].cadenceSource)

        val bySpeed = live(track().add(90, 18f, null, bike1 = 60f).add(40, 0f, null).add(60, 18f, null, bike1 = 60f),
            classifier = BikeClassifier::bySpeed)
        assertEquals(listOf(RIDE, STOPPED, RIDE), bySpeed.all.map { it.kind })
        assertEquals(90 to 130, bySpeed.all[1].startSec to bySpeed.all[1].endSec)
    }

    // ------------------------------------------------------------------ zonas de pulso (spec 013, RF-2.3)

    /** Salida con pulso: tramos de 1–90 s en HR1 o HR2 (a veces sin pulso), de 90 a 200 lpm */
    private fun messyHrTrack(seed: Int, tiny: Boolean = false): Track {
        val rnd = Random(seed)
        val track = track()
        repeat(if (tiny) rnd.nextInt(1, 5) else 40) {
            val s = if (tiny) rnd.nextInt(1, 9) else rnd.nextInt(1, 91)
            val hr = if (rnd.nextInt(6) == 0) null else rnd.nextInt(90, 200)
            if (rnd.nextBoolean()) track.add(s, 20f, null, hr1 = hr) else track.add(s, 20f, null, hr2 = hr)
        }
        return track
    }

    @Test
    fun live_zone_laps_equal_phase_a_segments_on_random_rides() {
        val classifier = HrZoneClassifier(PulseZones(176))
        for (seed in 1..60) {
            for (tiny in listOf(false, true)) {
                val track = messyHrTrack(seed, tiny)
                for (sensitivity in GaitSensitivity.values()) {
                    assertEquals(
                        "semilla $seed, ${if (tiny) "corta" else "larga"}, $sensitivity",
                        expected(track, sensitivity, classifier),
                        live(track, sensitivity, classifier).all.map { it.toSegment() }
                    )
                }
            }
        }
    }

    @Test
    fun the_detector_sees_the_hr_of_hr1_or_else_of_hr2() {
        fun second(h1: Int?, h2: Int?) =
            ActivitySecond(tSec = 0, wallMs = t0, distanceM = 0f, speedKmh = 0f, hr1 = h1, hr2 = h2)
        assertEquals(150, second(150, 120).toGaitSample().hr)
        assertEquals(120, second(null, 120).toGaitSample().hr)
        assertEquals(120, second(0, 120).toGaitSample().hr)
        assertNull(second(null, 0).toGaitSample().hr)
    }

    @Test
    fun zone_laps_follow_the_heart_rate() {
        val track = track()
            .add(60, 20f, null, hr1 = 130)     // R1
            .add(60, 20f, null, hr1 = 165)     // R3
            .add(60, 20f, null, hr1 = 130)
        val run = live(track, classifier = HrZoneClassifier(PulseZones(176)))
        assertEquals(listOf(GaitKind.R1, GaitKind.R3, GaitKind.R1), run.all.map { it.kind })
        assertEquals(listOf(74 to GaitKind.R3, 134 to GaitKind.R1), run.changes)
        assertEquals(165, run.all[1].avgHr)
    }
}
