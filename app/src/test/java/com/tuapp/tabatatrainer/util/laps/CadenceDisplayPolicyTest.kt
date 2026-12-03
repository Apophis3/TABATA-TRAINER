package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.util.Locale

class CadenceDisplayPolicyTest {

    private val now = 1_000_000L

    @Test
    fun paired_and_recent_sample_shows_cadence() {
        assertEquals(
            CadenceSlotMode.CADENCE,
            CadenceDisplayPolicy.mode(paired = true, lastSampleAtMs = now - 1_000, nowMs = now)
        )
    }

    @Test
    fun sample_exactly_at_threshold_is_still_cadence() {
        assertEquals(
            CadenceSlotMode.CADENCE,
            CadenceDisplayPolicy.mode(true, now - CadenceDisplayPolicy.CADENCE_STALE_MS, now)
        )
    }

    @Test
    fun sensor_silent_beyond_threshold_shows_pace() {
        assertEquals(
            CadenceSlotMode.PACE,
            CadenceDisplayPolicy.mode(true, now - CadenceDisplayPolicy.CADENCE_STALE_MS - 1, now)
        )
    }

    @Test
    fun no_paired_sensor_shows_pace() {
        assertEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.mode(false, null, now))
        assertEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.mode(false, now - 500, now))
    }

    @Test
    fun paired_but_never_emitted_shows_pace() {
        assertEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.mode(true, null, now))
    }

    @Test
    fun live_switch_both_ways() {
        // emitiendo -> cae -> vuelve
        assertEquals(CadenceSlotMode.CADENCE, CadenceDisplayPolicy.mode(true, now, now + 2_000))
        assertEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.mode(true, now, now + 6_000))
        assertEquals(CadenceSlotMode.CADENCE, CadenceDisplayPolicy.mode(true, now + 6_500, now + 7_000))
    }

    @Test
    fun slot_shows_cadence_in_rpm() {
        val slot = CadenceDisplayPolicy.slot(cadenceActive = true, cadenceRpm = 87.4f, paceSecPerKm = 330)
        assertEquals(CadenceSlotMode.CADENCE, slot.mode)
        assertEquals("Cadencia", slot.label)
        assertEquals("87", slot.value)
        assertEquals("rpm", slot.unit)
    }

    @Test
    fun slot_shows_pace_when_sensor_inactive() {
        val slot = CadenceDisplayPolicy.slot(cadenceActive = false, cadenceRpm = 87f, paceSecPerKm = 330)
        assertEquals(CadenceSlotMode.PACE, slot.mode)
        assertEquals("Ritmo", slot.label)
        assertEquals("5:30", slot.value)
        assertEquals("/km", slot.unit)
    }

    @Test
    fun slot_pace_without_data_is_dashes_not_zero() {
        val slot = CadenceDisplayPolicy.slot(cadenceActive = false, cadenceRpm = 0f, paceSecPerKm = null)
        assertEquals("--", slot.value)
    }

    @Test
    fun slot_active_sensor_with_zero_rpm_shows_zero() {
        val slot = CadenceDisplayPolicy.slot(cadenceActive = true, cadenceRpm = 0f, paceSecPerKm = 330)
        assertEquals("0", slot.value)
    }

    // --- Spec 011, RF-3.1 / RF-3.5: qué enseña el hueco según el deporte ---

    @Test
    fun on_foot_the_slot_is_cadence_only_while_a_sensor_emits_otherwise_pace() {
        assertEquals(CadenceSlotMode.CADENCE, CadenceDisplayPolicy.content(RideSport.FOOT, true, true))
        assertEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.content(RideSport.FOOT, false, true))
        assertEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.content(RideSport.FOOT, false, false))
    }

    @Test
    fun on_bike_the_slot_is_cadence_with_a_connected_sensor_even_without_pedalling_and_never_pace() {
        assertEquals(CadenceSlotMode.CADENCE, CadenceDisplayPolicy.content(RideSport.BIKE, true, true))
        assertEquals(CadenceSlotMode.CADENCE, CadenceDisplayPolicy.content(RideSport.BIKE, false, true))
        assertEquals(CadenceSlotMode.AVG_SPEED, CadenceDisplayPolicy.content(RideSport.BIKE, false, false))
        for (active in listOf(true, false)) for (connected in listOf(true, false)) {
            assertNotEquals(CadenceSlotMode.PACE, CadenceDisplayPolicy.content(RideSport.BIKE, active, connected))
        }
    }

    @Test
    fun bike_without_sensor_shows_the_ride_average_speed() {
        val slot = CadenceDisplayPolicy.avgSpeedSlot(18.37f, Locale.US)
        assertEquals(CadenceSlotMode.AVG_SPEED, slot.mode)
        assertEquals("Vel. media", slot.label)
        assertEquals("18.4", slot.value)
        assertEquals("km/h", slot.unit)
        assertEquals("--", CadenceDisplayPolicy.avgSpeedSlot(0f, Locale.US).value)
    }

    // --- Spec 011, RF-3.6: tarjeta única o partida ---

    @Test
    fun one_sensor_gives_a_single_card_and_both_give_a_split_one() {
        for (current in CadenceCardLayout.values()) {
            assertEquals(CadenceCardLayout.SINGLE_C1, CadenceDisplayPolicy.desiredLayout(true, false, current))
            assertEquals(CadenceCardLayout.SINGLE_C2, CadenceDisplayPolicy.desiredLayout(false, true, current))
            assertEquals(CadenceCardLayout.SPLIT, CadenceDisplayPolicy.desiredLayout(true, true, current))
        }
    }

    @Test
    fun no_sensor_emitting_keeps_the_current_card_and_starts_single_with_c1() {
        for (current in CadenceCardLayout.values()) {
            assertEquals(current, CadenceDisplayPolicy.desiredLayout(false, false, current))
        }
        assertEquals(CadenceCardLayout.SINGLE_C1, CadenceDisplayPolicy.INITIAL_LAYOUT)
        assertEquals(
            CadenceCardLayout.SINGLE_C1,
            CadenceDisplayPolicy.desiredLayout(false, false, CadenceDisplayPolicy.INITIAL_LAYOUT)
        )
    }

    @Test
    fun splitting_waits_eight_seconds_and_any_other_change_two() {
        assertEquals(8_000L, CadenceDisplayPolicy.layoutHoldMs(CadenceCardLayout.SINGLE_C1, CadenceCardLayout.SPLIT))
        assertEquals(8_000L, CadenceDisplayPolicy.layoutHoldMs(CadenceCardLayout.SINGLE_C2, CadenceCardLayout.SPLIT))
        assertEquals(2_000L, CadenceDisplayPolicy.layoutHoldMs(CadenceCardLayout.SPLIT, CadenceCardLayout.SINGLE_C1))
        assertEquals(2_000L, CadenceDisplayPolicy.layoutHoldMs(CadenceCardLayout.SINGLE_C1, CadenceCardLayout.SINGLE_C2))
        assertEquals(0L, CadenceDisplayPolicy.layoutHoldMs(CadenceCardLayout.SINGLE_C1, CadenceCardLayout.SINGLE_C1))
    }
}
