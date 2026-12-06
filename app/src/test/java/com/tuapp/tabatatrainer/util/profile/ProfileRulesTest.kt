package com.tuapp.tabatatrainer.util.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 012, RF-1.1 y RF-1.3: rangos del perfil y aviso de FC de R3+ (`plan.md` §1) */
class ProfileRulesTest {

    @Test
    fun weight_range_and_one_decimal() {
        assertTrue(ProfileRules.isValidWeight(30f))
        assertTrue(ProfileRules.isValidWeight(200f))
        assertTrue(ProfileRules.isValidWeight(72.5f))
        assertFalse(ProfileRules.isValidWeight(29.9f))
        assertFalse(ProfileRules.isValidWeight(200.1f))
        assertEquals(72.5f, ProfileRules.roundWeight(72.46f), 0.0001f)
        assertEquals(72.4f, ProfileRules.roundWeight(72.44f), 0.0001f)
    }

    @Test
    fun height_range() {
        assertTrue(ProfileRules.isValidHeight(120))
        assertTrue(ProfileRules.isValidHeight(220))
        assertFalse(ProfileRules.isValidHeight(119))
        assertFalse(ProfileRules.isValidHeight(221))
    }

    @Test
    fun heart_rate_ranges() {
        assertTrue(ProfileRules.isValidHrMax(120)); assertTrue(ProfileRules.isValidHrMax(230))
        assertFalse(ProfileRules.isValidHrMax(119)); assertFalse(ProfileRules.isValidHrMax(231))
        assertTrue(ProfileRules.isValidHrR3Plus(176))
        assertFalse(ProfileRules.isValidHrR3Plus(119)); assertFalse(ProfileRules.isValidHrR3Plus(231))
        assertTrue(ProfileRules.isValidHrRest(30)); assertTrue(ProfileRules.isValidHrRest(100))
        assertFalse(ProfileRules.isValidHrRest(29)); assertFalse(ProfileRules.isValidHrRest(101))
    }

    @Test
    fun birth_between_1930_and_now() {
        assertTrue(ProfileRules.isValidBirth(6, 1930, 12, 2026))
        assertTrue(ProfileRules.isValidBirth(null, 1980, 12, 2026))
        assertTrue(ProfileRules.isValidBirth(12, 2026, 12, 2026))
        assertFalse(ProfileRules.isValidBirth(6, 1929, 12, 2026))
        assertFalse(ProfileRules.isValidBirth(1, 2027, 12, 2026))
        assertFalse(ProfileRules.isValidBirth(7, 2026, 6, 2026))
        assertFalse(ProfileRules.isValidBirth(0, 1980, 12, 2026))
        assertFalse(ProfileRules.isValidBirth(13, 1980, 12, 2026))
    }

    @Test
    fun r3_plus_above_max_only_with_both_values() {
        assertTrue(ProfileRules.r3PlusAboveMax(UserProfile(hrMax = 175, hrR3Plus = 176)))
        assertFalse(ProfileRules.r3PlusAboveMax(UserProfile(hrMax = 176, hrR3Plus = 176)))
        assertFalse(ProfileRules.r3PlusAboveMax(UserProfile(hrMax = 185, hrR3Plus = 176)))
        assertFalse(ProfileRules.r3PlusAboveMax(UserProfile(hrR3Plus = 176)))
        assertFalse(ProfileRules.r3PlusAboveMax(UserProfile(hrMax = 150)))
    }
}
