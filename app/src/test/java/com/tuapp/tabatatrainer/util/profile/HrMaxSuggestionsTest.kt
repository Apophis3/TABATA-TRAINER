package com.tuapp.tabatatrainer.util.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 012, RF-2.3: sugerencias de FC máx (`plan.md` §1) */
class HrMaxSuggestionsTest {

    @Test
    fun tanaka_by_age() {
        assertEquals(180, HrMaxSuggestions.byAge(40))   // 208 − 28
        assertEquals(176, HrMaxSuggestions.byAge(46))   // 175,8
        assertEquals(173, HrMaxSuggestions.byAge(50))   // 173
        assertEquals(194, HrMaxSuggestions.byAge(20))
    }

    @Test
    fun tanaka_outside_reasonable_ages_gives_nothing() {
        assertNull(HrMaxSuggestions.byAge(4))
        assertNull(HrMaxSuggestions.byAge(111))
    }

    @Test
    fun highest_recorded_needs_pulse_and_date() {
        assertEquals(HighestRecordedHr(181, 1_000L), HrMaxSuggestions.highestRecorded(181, 1_000L))
        assertNull(HrMaxSuggestions.highestRecorded(null, 1_000L))
        assertNull(HrMaxSuggestions.highestRecorded(181, null))
        assertNull(HrMaxSuggestions.highestRecorded(0, 1_000L))
        assertNull(HrMaxSuggestions.highestRecorded(251, 1_000L))
    }
}
