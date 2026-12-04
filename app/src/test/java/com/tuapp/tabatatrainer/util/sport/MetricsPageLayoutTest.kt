package com.tuapp.tabatatrainer.util.sport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 011, RF-3.8 y D20: con qué deporte se pinta la página 1 (`plan.md` §5 quater) */
class MetricsPageLayoutTest {

    @Test
    fun each_mode_starts_the_ride_with_its_sport_auto_on_foot() {
        assertEquals(RideSport.FOOT, RideSportMode.AUTO.startSport)
        assertEquals(RideSport.FOOT, RideSportMode.FOOT.startSport)
        assertEquals(RideSport.BIKE, RideSportMode.BIKE.startSport)
        for (mode in RideSportMode.values()) assertEquals(mode.startSport, RideSportDetector(mode).sport)
    }

    @Test
    fun running_or_paused_ride_uses_its_own_sport_whatever_the_setting() {
        for (ride in RideSport.values()) for (next in RideSportMode.values()) {
            assertEquals(ride, MetricsPageLayout.sport(isRunning = true, rideSport = ride, nextMode = next))
        }
    }

    @Test
    fun after_stopping_a_bike_ride_ready_screen_shows_the_next_ride_sport() {
        // Caso de la spinning c7344122: ruta en Bici detenida, pastilla en Auto → a pie
        assertEquals(RideSport.FOOT, MetricsPageLayout.sport(false, RideSport.BIKE, RideSportMode.AUTO))
        assertEquals(RideSport.FOOT, MetricsPageLayout.sport(false, RideSport.BIKE, RideSportMode.FOOT))
        assertEquals(RideSport.BIKE, MetricsPageLayout.sport(false, RideSport.BIKE, RideSportMode.BIKE))
    }

    @Test
    fun ready_screen_on_open_follows_the_setting() {
        // Al abrir la pantalla, FreeRideStats trae FOOT por defecto: con «Deporte» en Bici la página 1 ya es de bici
        assertEquals(RideSport.BIKE, MetricsPageLayout.sport(false, RideSport.FOOT, RideSportMode.BIKE))
        assertEquals(RideSport.FOOT, MetricsPageLayout.sport(false, RideSport.FOOT, RideSportMode.AUTO))
    }

    @Test
    fun steps_strip_always_on_foot_never_on_bike() {
        assertTrue(MetricsPageLayout.showsStepsStrip(RideSport.FOOT))
        assertFalse(MetricsPageLayout.showsStepsStrip(RideSport.BIKE))
    }

    @Test
    fun steps_of_a_bike_ride_are_not_shown_in_the_strip() {
        assertTrue(MetricsPageLayout.showsRideSteps(RideSport.FOOT))
        assertFalse(MetricsPageLayout.showsRideSteps(RideSport.BIKE))
    }
}
