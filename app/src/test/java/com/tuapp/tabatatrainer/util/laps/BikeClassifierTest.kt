package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.laps.GaitKind.INTERVAL
import com.tuapp.tabatatrainer.util.laps.GaitKind.RECOVERY
import com.tuapp.tabatatrainer.util.laps.GaitKind.RIDE
import com.tuapp.tabatatrainer.util.laps.GaitKind.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 011, T-08: clasificadores de bici (RF-7.2, RF-7.3), segmentador con clasificador (RF-8.1) y `BikeLapMode` (RF-7.1) */
class BikeClassifierTest {

    private fun s(speedKmh: Float, rpm: Float? = null) = GaitSample(0, 0f, speedKmh, bikeCadence = rpm)

    /** Salida sintética en bici: una muestra por segundo con velocidad y cadencia */
    private class Track {
        val samples = mutableListOf<GaitSample>()
        private var t = 0
        private var d = 0f

        fun add(seconds: Int, speedKmh: Float, rpm: Float?): Track {
            repeat(seconds) {
                samples += GaitSample(t, d, speedKmh, bikeCadence = rpm)
                d += speedKmh / 3.6f
                t++
            }
            return this
        }
    }

    // ------------------------------------------------------------------ por velocidad (RF-7.2)

    @Test
    fun speed_rides_from_5_kmh_whatever_came_before() {
        assertEquals(RIDE, BikeClassifier.bySpeed(s(5f), STOPPED))
        assertEquals(RIDE, BikeClassifier.bySpeed(s(24f), null))
    }

    @Test
    fun speed_stops_below_3_kmh_without_cadence() {
        assertEquals(STOPPED, BikeClassifier.bySpeed(s(2.9f), RIDE))
        assertEquals(STOPPED, BikeClassifier.bySpeed(s(0f, rpm = 0f), RIDE))
    }

    @Test
    fun speed_keeps_the_previous_between_3_and_5_or_pedaling_below_3() {
        assertEquals(STOPPED, BikeClassifier.bySpeed(s(4f), STOPPED))
        assertEquals(RIDE, BikeClassifier.bySpeed(s(3f), RIDE))
        assertEquals(STOPPED, BikeClassifier.bySpeed(s(1f, rpm = 40f), STOPPED))
        assertEquals(RIDE, BikeClassifier.bySpeed(s(1f, rpm = 40f), RIDE))
        // Sin clase anterior, lo prudente: Rodando (no crea paradas)
        assertEquals(RIDE, BikeClassifier.bySpeed(s(4f), null))
    }

    // ------------------------------------------------------------------ por cadencia (RF-7.3)

    @Test
    fun cadence_interval_from_75_rpm_with_or_without_gps() {
        assertEquals(INTERVAL, BikeClassifier.byCadence(s(25f, 75f), RECOVERY))
        assertEquals(INTERVAL, BikeClassifier.byCadence(s(0f, 110f), STOPPED))   // spinning
    }

    @Test
    fun cadence_recovery_between_1_and_70_rpm() {
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(20f, 1f), INTERVAL))
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(20f, 70f), INTERVAL))
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(0f, 45f), STOPPED))    // spinning
    }

    @Test
    fun cadence_missing_is_recovery_rolling_and_stopped_below_3_kmh_or_without_gps() {
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(15f, null), INTERVAL))  // bajada sin pedalear
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(3f, 0f), INTERVAL))
        assertEquals(STOPPED, BikeClassifier.byCadence(s(2.9f, null), RECOVERY))
        assertEquals(STOPPED, BikeClassifier.byCadence(s(0f, 0f), INTERVAL))      // spinning sin pedalear
    }

    @Test
    fun cadence_between_70_and_75_keeps_the_interval_and_otherwise_is_recovery() {
        assertEquals(INTERVAL, BikeClassifier.byCadence(s(20f, 72f), INTERVAL))
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(20f, 72f), RECOVERY))
        // Pedaleando no puede seguir parado
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(0f, 74f), STOPPED))
        assertEquals(RECOVERY, BikeClassifier.byCadence(s(20f, 72f), null))
    }

    // ------------------------------------------------------------------ segmentador con clasificador (RF-8.1)

    @Test
    fun speed_criterion_cuts_a_stop_with_the_rules_of_spec_010() {
        val track = Track().add(120, 18f, 60f).add(60, 0f, null).add(120, 18f, 60f)
        val segments = GaitSegmenter.segment(track.samples, GaitSensitivity.NORMAL, BikeClassifier::bySpeed)
        assertEquals(listOf(RIDE, STOPPED, RIDE), segments.map { it.kind })
        // Corte retroactivo: la parada empieza en su primer segundo y acaba al volver a rodar
        assertEquals(120, segments[1].startSec)
        assertEquals(180, segments[1].endSec)
    }

    @Test
    fun cadence_criterion_cuts_an_interval_and_ignores_a_short_burst() {
        val track = Track().add(60, 20f, 60f).add(40, 28f, 95f).add(60, 20f, 60f)
            .add(8, 25f, 90f)     // arreón de 8 s: más corto que la ventana, no corta
            .add(60, 20f, 60f)
        val segments = GaitSegmenter.segment(track.samples, GaitSensitivity.NORMAL, BikeClassifier::byCadence)
        assertEquals(listOf(RECOVERY, INTERVAL, RECOVERY), segments.map { it.kind })
        assertEquals(60, segments[1].startSec)
        assertEquals(100, segments[1].endSec)
    }

    @Test
    fun cadence_criterion_works_without_gps_in_spinning() {
        // RF-9.4: sin GPS, velocidad 0 y distancia 0
        val track = Track().add(20, 0f, null).add(90, 0f, 50f).add(40, 0f, 95f).add(60, 0f, 55f)
        val segments = GaitSegmenter.segment(track.samples, GaitSensitivity.NORMAL, BikeClassifier::byCadence)
        assertEquals(listOf(STOPPED, RECOVERY, INTERVAL, RECOVERY), segments.map { it.kind })
        assertEquals(110, segments[2].startSec)
    }

    @Test
    fun default_classifier_is_still_the_walking_one() {
        // Sin pasos, 18 km/h es «correr» a pie (spec 010, RF-1.4): el clasificador por defecto no cambia
        val track = Track().add(120, 18f, 60f)
        assertEquals(listOf(GaitKind.RUN), GaitSegmenter.segment(track.samples).map { it.kind })
    }

    // ------------------------------------------------------------------ ajuste (RF-7.1)

    @Test
    fun bike_lap_mode_defaults_to_off_and_cycles() {
        assertEquals(BikeLapMode.OFF, BikeLapMode.DEFAULT)
        assertNull(BikeLapMode.OFF.classifier)
        val seen = generateSequence(BikeLapMode.OFF) { it.next() }.take(5).toList()
        assertEquals(
            listOf(BikeLapMode.OFF, BikeLapMode.SPEED, BikeLapMode.CADENCE, BikeLapMode.ZONES, BikeLapMode.OFF), seen
        )
        assertEquals(listOf("Apagado", "Velocidad", "Cadencia", "Zonas"), BikeLapMode.values().map { it.label })
        assertNull(BikeLapMode.ZONES.classifier)   // spec 013: lo pone ActivityLapSetup con la FC de R3+
    }

    @Test
    fun bike_lap_mode_maps_to_its_classifier_and_reads_saved_values() {
        val sample = s(20f, 90f)
        assertEquals(RIDE, BikeLapMode.SPEED.classifier!!(sample, null))
        assertEquals(INTERVAL, BikeLapMode.CADENCE.classifier!!(sample, null))
        assertEquals(BikeLapMode.OFF, BikeLapMode.fromName(null))
        assertEquals(BikeLapMode.OFF, BikeLapMode.fromName("RARO"))
        assertEquals(BikeLapMode.CADENCE, BikeLapMode.fromName("CADENCE"))
    }
}
