package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import com.tuapp.tabatatrainer.util.sport.RideSportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 012, RF-5.4 (T-04b): ajuste «Vuelta automática por distancia» */
class AutoLapDistanceTest {

    @Test
    fun default_is_1_km_and_options_are_off_1_2_5() {
        assertEquals(AutoLapDistance.KM_1, AutoLapDistance.DEFAULT)
        assertEquals(listOf("Apagada", "1 km", "2 km", "5 km"), AutoLapDistance.values().map { it.label })
        assertEquals(listOf(null, 1, 2, 5), AutoLapDistance.values().map { it.km })
    }

    @Test
    fun from_name_reads_saved_values_and_ignores_unknown_ones() {
        assertEquals(AutoLapDistance.KM_2, AutoLapDistance.fromName("KM_2"))
        assertEquals(AutoLapDistance.OFF, AutoLapDistance.fromName("OFF"))
        assertNull(AutoLapDistance.fromName(null))
        assertNull(AutoLapDistance.fromName("KM_3"))
    }

    @Test
    fun the_setting_of_the_current_sport_applies() {
        assertEquals(AutoLapDistance.KM_1,
            AutoLapDistance.forSport(RideSport.FOOT, AutoLapDistance.KM_1, AutoLapDistance.KM_5))
        assertEquals(AutoLapDistance.KM_5,
            AutoLapDistance.forSport(RideSport.BIKE, AutoLapDistance.KM_1, AutoLapDistance.KM_5))
        val live = RideLiveSettings(RideSportMode.AUTO, LapCriterion.AUTO, GaitSensitivity.NORMAL,
            footAutoLap = AutoLapDistance.OFF, bikeAutoLap = AutoLapDistance.KM_2)
        assertEquals(AutoLapDistance.OFF, live.autoLapFor(RideSport.FOOT))
        assertEquals(AutoLapDistance.KM_2, live.autoLapFor(RideSport.BIKE))
        // Sin decir nada, 1 km en los dos (lo de siempre)
        val plain = RideLiveSettings(RideSportMode.AUTO, LapCriterion.AUTO, GaitSensitivity.NORMAL)
        assertEquals(AutoLapDistance.KM_1, plain.autoLapFor(RideSport.BIKE))
    }
}
