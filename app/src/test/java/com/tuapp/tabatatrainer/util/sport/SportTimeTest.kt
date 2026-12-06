package com.tuapp.tabatatrainer.util.sport

import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 012, D5 / RF-6.5 (T-04): el deporte guardado es el de más tiempo */
class SportTimeTest {

    @Test
    fun most_time_wins() {
        val t = SportTime()
        repeat(40) { t.add(RideSport.FOOT) }
        repeat(41) { t.add(RideSport.BIKE) }
        assertEquals(41, t.secondsOf(RideSport.BIKE))
        assertEquals(RideSport.BIKE, t.mostTime(current = RideSport.FOOT))
    }

    @Test
    fun no_time_or_tie_keeps_the_current_sport() {
        val t = SportTime()
        assertEquals(RideSport.FOOT, t.mostTime(current = RideSport.FOOT))
        repeat(10) { t.add(RideSport.FOOT); t.add(RideSport.BIKE) }
        assertEquals(RideSport.BIKE, t.mostTime(current = RideSport.BIKE))
        assertEquals(RideSport.FOOT, t.mostTime(current = RideSport.FOOT))
    }

    @Test
    fun reset_starts_from_zero() {
        val t = SportTime()
        repeat(5) { t.add(RideSport.BIKE) }
        t.reset()
        assertEquals(0, t.secondsOf(RideSport.BIKE))
        assertEquals(RideSport.FOOT, t.mostTime(current = RideSport.FOOT))
    }
}
