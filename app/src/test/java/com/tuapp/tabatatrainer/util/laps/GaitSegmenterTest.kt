package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.laps.GaitKind.RUN
import com.tuapp.tabatatrainer.util.laps.GaitKind.STOPPED
import com.tuapp.tabatatrainer.util.laps.GaitKind.WALK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GaitSegmenterTest {

    /** Salida sintética: una muestra por segundo, distancia acumulada según la velocidad */
    private class Track {
        val samples = mutableListOf<GaitSample>()
        private var t = 0
        private var d = 0f

        fun add(seconds: Int, speedKmh: Float, spm: Int?): Track {
            repeat(seconds) {
                samples += GaitSample(t, d, speedKmh, spm)
                d += speedKmh / 3.6f
                t++
            }
            return this
        }

        fun walk(s: Int) = add(s, 5f, 115)
        fun run(s: Int) = add(s, 10f, 160)
        fun stop(s: Int) = add(s, 0f, 0)

        val lastSec: Int get() = samples.last().tSec
        fun meters(t: Int): Float = samples[t].distanceM
    }

    private fun kinds(segments: List<GaitSegment>) = segments.map { it.kind }

    /** Pasa las muestras una a una y devuelve, para cada tramo cerrado, el segundo en que se cerró */
    private fun live(samples: List<GaitSample>, sensitivity: GaitSensitivity = GaitSensitivity.NORMAL):
            List<Pair<Int, GaitSegment>> {
        val segmenter = GaitSegmenter(sensitivity)
        val out = mutableListOf<Pair<Int, GaitSegment>>()
        samples.forEach { s -> segmenter.onSample(s).forEach { out += s.tSec to it } }
        return out
    }

    // ------------------------------------------------------------------ clasificación (R1)

    @Test
    fun classify_with_steps() {
        assertEquals(RUN, GaitClassifier.classify(GaitSample(0, 0f, 10f, 160), null))
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 5f, 115), null))
        assertEquals(STOPPED, GaitClassifier.classify(GaitSample(0, 0f, 0f, 0), null))
        assertEquals(STOPPED, GaitClassifier.classify(GaitSample(0, 0f, 1f, 19), null))
    }

    @Test
    fun speed_only_ignores_the_steps() {
        // Spec 012, RF-5.2 (a pie · Velocidad): 10 km/h con pasos de andar sigue siendo correr
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 10f, 100), null))
        assertEquals(RUN, GaitClassifier.bySpeedOnly(GaitSample(0, 0f, 10f, 100), null))
        assertEquals(STOPPED, GaitClassifier.bySpeedOnly(GaitSample(0, 0f, 1f, 150), null))
        assertEquals(WALK, GaitClassifier.bySpeedOnly(GaitSample(0, 0f, 5f, 160), null))
        assertEquals(RUN, GaitClassifier.bySpeedOnly(GaitSample(0, 0f, 7.5f), RUN))   // zona dudosa: la anterior
    }

    @Test
    fun stopped_below_walking_cadence_while_the_step_average_is_still_falling() {
        // RF-1.5 (cambio de la T-05): sin velocidad, menos de 60 pasos/min ya es parado
        assertEquals(STOPPED, GaitClassifier.classify(GaitSample(0, 0f, 0f, 54), WALK))
        assertEquals(STOPPED, GaitClassifier.classify(GaitSample(0, 0f, 1.4f, 59), WALK))
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 0f, 60), WALK))
        // Con velocidad de andar, pocos pasos no es parado
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 4f, 40), WALK))
    }

    @Test
    fun stop_is_found_although_the_step_average_lags_after_stopping() {
        // Como en la salida del 2026-12-02: al pararse, la media de 10 s baja 102 → 84 → 66 → 54 → 42 → 36 sin llegar
        // a 0. Con el umbral de 20 no salía ninguna parada en Normal.
        val track = Track().walk(60)
        listOf(102, 84, 66, 54, 42).forEach { track.add(1, 0f, it) }
        track.add(10, 0f, 36).walk(60)
        val segments = GaitSegmenter.segment(track.samples, GaitSensitivity.NORMAL)
        assertEquals(listOf(WALK, STOPPED, WALK), kinds(segments))
        assertEquals(63, segments[1].startSec)   // primer segundo con menos de 60 pasos/min
        assertEquals(75, segments[1].endSec)
    }

    @Test
    fun steps_win_over_a_gps_speed_of_zero_when_walking_slowly() {
        // GpsManager da velocidad 0 por debajo de 0,7 m/s: con 100 pasos/min se está andando
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 0f, 100), STOPPED))
    }

    @Test
    fun jumping_in_place_is_not_running() {
        // RF-1.3: muchos pasos pero < 3 km/h
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 2.5f, 170), RUN))
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 0.5f, 160), null))
    }

    @Test
    fun steps_hysteresis_band_keeps_previous_kind() {
        val s = GaitSample(0, 0f, 7f, 140)
        assertEquals(RUN, GaitClassifier.classify(s, RUN))
        assertEquals(WALK, GaitClassifier.classify(s, WALK))
        assertEquals(WALK, GaitClassifier.classify(s, null))
        assertEquals(RUN, GaitClassifier.classify(s.copy(spm = 145), WALK))
        assertEquals(WALK, GaitClassifier.classify(s.copy(spm = 135), RUN))
    }

    @Test
    fun speed_only_when_there_are_no_steps() {
        assertEquals(RUN, GaitClassifier.classify(GaitSample(0, 0f, 9f, null), null))
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 5f, null), RUN))
        assertEquals(STOPPED, GaitClassifier.classify(GaitSample(0, 0f, 1f, null), WALK))
        // 7–8 km/h y 1,5–2 km/h: se mantiene lo anterior (RF-1.4/RF-1.6)
        assertEquals(RUN, GaitClassifier.classify(GaitSample(0, 0f, 7.5f, null), RUN))
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 7.5f, null), WALK))
        assertEquals(STOPPED, GaitClassifier.classify(GaitSample(0, 0f, 1.8f, null), STOPPED))
        assertEquals(WALK, GaitClassifier.classify(GaitSample(0, 0f, 1.8f, null), null))
    }

    // ------------------------------------------------------------------ cortes (R2)

    @Test
    fun walk_run_stop_walk_gives_four_segments_cut_at_the_real_second() {
        val track = Track().walk(120).run(120).stop(30).walk(120)
        val segments = GaitSegmenter.segment(track.samples)

        assertEquals(listOf(WALK, RUN, STOPPED, WALK), kinds(segments))
        assertEquals(listOf(0, 120, 240, 270), segments.map { it.startSec })
        assertEquals(listOf(120, 240, 270, track.lastSec), segments.map { it.endSec })
        assertEquals(track.meters(120), segments[1].startM, 0f)
        assertEquals(track.meters(240), segments[2].startM, 0f)
        assertEquals(track.meters(270), segments[3].startM, 0f)
        assertEquals(track.samples.last().distanceM, segments.last().endM, 0f)
    }

    @Test
    fun cut_is_retroactive_but_published_when_confirmed() {
        val track = Track().walk(100).run(100)
        val cuts = live(track.samples)

        assertEquals(1, cuts.size)
        val (closedAt, walk) = cuts[0]
        assertEquals(114, closedAt)          // 15 s de confirmación: segundos 100…114
        assertEquals(WALK, walk.kind)
        assertEquals(0, walk.startSec)
        assertEquals(100, walk.endSec)       // pero el corte cae en el primer segundo corriendo
        assertEquals(track.meters(100), walk.endM, 0f)
    }

    @Test
    fun brief_change_does_not_cut() {
        val track = Track().walk(60).run(10).walk(60)
        assertTrue(live(track.samples).isEmpty())
        val segments = GaitSegmenter.segment(track.samples)
        assertEquals(listOf(WALK), kinds(segments))
        assertEquals(0, segments[0].startSec)
        assertEquals(track.lastSec, segments[0].endSec)
    }

    @Test
    fun eighty_percent_rule_tolerates_a_few_odd_seconds() {
        // 3 segundos andando dentro de la ventana de 15: 12/15 = 80 % → corta en el segundo 100
        val ok = Track().walk(100).run(5).walk(3).run(60)
        assertEquals(listOf(100), live(ok.samples).map { it.second.endSec })

        // 4 segundos andando: 11/15 < 80 % → el candidato 100 cae; el siguiente (109) sí se confirma
        val late = Track().walk(100).run(5).walk(4).run(60)
        assertEquals(listOf(109), live(late.samples).map { it.second.endSec })
    }

    @Test
    fun unconfirmed_change_at_the_end_does_not_cut() {
        val track = Track().walk(100).run(10)
        val segments = GaitSegmenter.segment(track.samples)
        assertEquals(listOf(WALK), kinds(segments))
        assertEquals(track.lastSec, segments[0].endSec)
    }

    @Test
    fun hysteresis_band_does_not_split_walking_or_running() {
        val walking = Track().walk(60).add(60, 6f, 140).walk(60)
        assertEquals(listOf(WALK), kinds(GaitSegmenter.segment(walking.samples)))

        val running = Track().run(60).add(60, 9f, 140).run(60)
        assertEquals(listOf(RUN), kinds(GaitSegmenter.segment(running.samples)))
    }

    @Test
    fun short_stop_stays_inside_the_segment_but_twitchy_keeps_it() {
        val track = Track().walk(100).stop(7).walk(100)
        // Normal: parada mínima 10 s → no hay tramo de parada
        assertEquals(listOf(WALK), kinds(GaitSegmenter.segment(track.samples, GaitSensitivity.NORMAL)))
        // Nerviosa: parada mínima 6 s → sí
        val twitchy = GaitSegmenter.segment(track.samples, GaitSensitivity.TWITCHY)
        assertEquals(listOf(WALK, STOPPED, WALK), kinds(twitchy))
        assertEquals(100, twitchy[1].startSec)
        assertEquals(107, twitchy[1].endSec)
    }

    @Test
    fun stop_longer_than_minimum_is_kept_although_shorter_than_min_segment() {
        // RF-2.3/RF-2.4: una parada de 12 s (≥ 10) no se une aunque sea < 30 s
        val track = Track().walk(100).stop(12).walk(100)
        val segments = GaitSegmenter.segment(track.samples)
        assertEquals(listOf(WALK, STOPPED, WALK), kinds(segments))
        assertEquals(12, segments[1].durationSec)
    }

    @Test
    fun short_run_is_merged_into_previous_and_neighbours_join() {
        val track = Track().walk(100).run(20).walk(100)
        val raw = live(track.samples).map { it.second }
        assertEquals(listOf(WALK, RUN), kinds(raw))          // en bruto sí hubo cortes
        assertEquals(20, raw[1].durationSec)

        val segments = GaitSegmenter.segment(track.samples)  // 20 s < 30 s → se une y queda un solo tramo
        assertEquals(listOf(WALK), kinds(segments))
        assertEquals(0, segments[0].startSec)
        assertEquals(track.lastSec, segments[0].endSec)
    }

    @Test
    fun leading_short_segment_joins_the_next_one() {
        // Al empezar, 8 s parado (podómetro aún sin datos): < 10 s → forma parte del primer tramo andando
        val track = Track().stop(8).walk(200)
        val segments = GaitSegmenter.segment(track.samples)
        assertEquals(listOf(WALK), kinds(segments))
        assertEquals(0, segments[0].startSec)
        assertEquals(0f, segments[0].startM, 0f)
    }

    @Test
    fun sensitivity_changes_what_counts_as_a_segment() {
        val run40 = Track().walk(100).run(40).walk(100)
        assertEquals(listOf(WALK), kinds(GaitSegmenter.segment(run40.samples, GaitSensitivity.SOFT)))
        assertEquals(listOf(WALK, RUN, WALK), kinds(GaitSegmenter.segment(run40.samples, GaitSensitivity.NORMAL)))
        assertEquals(listOf(WALK, RUN, WALK), kinds(GaitSegmenter.segment(run40.samples, GaitSensitivity.TWITCHY)))

        val run20 = Track().walk(100).run(20).walk(100)
        assertEquals(listOf(WALK), kinds(GaitSegmenter.segment(run20.samples, GaitSensitivity.NORMAL)))
        assertEquals(listOf(WALK, RUN, WALK), kinds(GaitSegmenter.segment(run20.samples, GaitSensitivity.TWITCHY)))
    }

    @Test
    fun speed_only_session_is_also_segmented() {
        val track = Track().add(100, 5f, null).add(100, 10f, null).add(30, 0f, null)
        val segments = GaitSegmenter.segment(track.samples)
        assertEquals(listOf(WALK, RUN, STOPPED), kinds(segments))
        assertEquals(listOf(0, 100, 200), segments.map { it.startSec })
    }

    @Test
    fun all_short_session_gives_one_segment_of_the_dominant_kind() {
        val track = Track().walk(10).run(20)
        val segments = GaitSegmenter.segment(track.samples)
        assertEquals(1, segments.size)
        assertEquals(0, segments[0].startSec)
        assertEquals(track.lastSec, segments[0].endSec)
    }

    @Test
    fun empty_input() {
        assertTrue(GaitSegmenter.segment(emptyList()).isEmpty())
        assertNull(GaitSegmenter().finish(10, 100f))
        assertTrue(GaitSegmenter.mergeShort(emptyList(), GaitSensitivity.NORMAL).isEmpty())
    }

    // ------------------------------------------------------------------ propiedades

    /** Salida desordenada pero reproducible: tramos de 1–90 s de andar, correr, parar o zona dudosa */
    private fun messyTrack(seed: Int): Track {
        val rnd = Random(seed)
        val track = Track()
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

    @Test
    fun segments_are_contiguous_and_cover_the_whole_session() {
        for (seed in 1..20) {
            val track = messyTrack(seed)
            for (sensitivity in GaitSensitivity.values()) {
                val segments = GaitSegmenter.segment(track.samples, sensitivity)
                assertTrue(segments.isNotEmpty())
                assertEquals(0, segments.first().startSec)
                assertEquals(0f, segments.first().startM, 0f)
                assertEquals(track.lastSec, segments.last().endSec)
                assertEquals(track.samples.last().distanceM, segments.last().endM, 0f)
                segments.zipWithNext().forEach { (a, b) ->
                    assertEquals(a.endSec, b.startSec)
                    assertEquals(a.endM, b.startM, 0f)
                    assertTrue("tramos seguidos de la misma actividad", a.kind != b.kind)
                }
                // Todos cumplen su mínimo salvo, como mucho, el último (se cierra al parar)
                segments.dropLast(1).forEach { assertTrue(it.durationSec >= sensitivity.minDurationFor(it.kind)) }
            }
        }
    }

    @Test
    fun segment_equals_live_feed_plus_finish_plus_merge() {
        for (seed in 1..10) {
            val track = messyTrack(seed)
            val segmenter = GaitSegmenter(GaitSensitivity.NORMAL)
            val raw = mutableListOf<GaitSegment>()
            track.samples.forEach { raw += segmenter.onSample(it) }
            raw += segmenter.finish(track.lastSec, track.samples.last().distanceM)!!
            assertEquals(
                GaitSegmenter.mergeShort(raw, GaitSensitivity.NORMAL),
                GaitSegmenter.segment(track.samples, GaitSensitivity.NORMAL)
            )
        }
    }

    // ------------------------------------------------------------------ métricas del tramo

    @Test
    fun pace_is_null_for_stops_and_tiny_segments() {
        assertEquals(360, GaitSegment(RUN, 0, 360, 0f, 1000f).paceSecPerKm)
        assertNull(GaitSegment(STOPPED, 0, 60, 0f, 100f).paceSecPerKm)
        assertNull(GaitSegment(WALK, 0, 30, 0f, 49f).paceSecPerKm)
    }
}
