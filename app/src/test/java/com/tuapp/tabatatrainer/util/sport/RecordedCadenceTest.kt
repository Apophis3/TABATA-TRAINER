package com.tuapp.tabatatrainer.util.sport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 011, RF-2.4: cadencia por segundo de C1 o, si no emite, de C2 (`plan.md` §6 bis) */
class RecordedCadenceTest {

    @Test
    fun only_c1_emitting_records_c1() {
        assertEquals(82f, RecordedCadence.of(c1Active = true, c1Rpm = 82f, c2Active = false, c2Rpm = 0f)!!, 0.001f)
    }

    @Test
    fun only_c2_emitting_records_c2() {
        assertEquals(74f, RecordedCadence.of(c1Active = false, c1Rpm = 0f, c2Active = true, c2Rpm = 74f)!!, 0.001f)
    }

    @Test
    fun both_emitting_c1_wins() {
        assertEquals(90f, RecordedCadence.of(c1Active = true, c1Rpm = 90f, c2Active = true, c2Rpm = 60f)!!, 0.001f)
    }

    @Test
    fun c1_connected_but_silent_and_c2_emitting_records_c2() {
        // C1 conserva un valor viejo, pero no emite (sin dato en los últimos 5 s): no se graba
        assertEquals(65f, RecordedCadence.of(c1Active = false, c1Rpm = 88f, c2Active = true, c2Rpm = 65f)!!, 0.001f)
    }

    @Test
    fun none_emitting_records_nothing() {
        assertNull(RecordedCadence.of(c1Active = false, c1Rpm = 88f, c2Active = false, c2Rpm = 70f))
    }

    @Test
    fun zero_rpm_records_nothing() {
        assertNull(RecordedCadence.of(c1Active = true, c1Rpm = 0f, c2Active = false, c2Rpm = 0f))
        assertNull(RecordedCadence.of(c1Active = false, c1Rpm = 0f, c2Active = true, c2Rpm = 0f))
    }

    @Test
    fun c1_at_zero_and_c2_pedalling_records_c2() {
        assertEquals(71f, RecordedCadence.of(c1Active = true, c1Rpm = 0f, c2Active = true, c2Rpm = 71f)!!, 0.001f)
    }
}
