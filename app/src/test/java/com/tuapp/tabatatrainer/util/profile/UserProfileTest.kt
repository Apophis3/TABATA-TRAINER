package com.tuapp.tabatatrainer.util.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 012, RF-1.3: edad a partir del mes y año de nacimiento (`plan.md` §1) */
class UserProfileTest {

    @Test
    fun empty_profile_has_no_age() {
        assertNull(UserProfile().ageAt(12, 2026))
    }

    @Test
    fun birthday_month_counts_as_reached() {
        val p = UserProfile(birthMonth = 12, birthYear = 1980)
        assertEquals(46, p.ageAt(12, 2026))
        assertEquals(45, p.ageAt(11, 2026))
    }

    @Test
    fun before_and_after_birthday() {
        val p = UserProfile(birthMonth = 6, birthYear = 1975)
        assertEquals(50, p.ageAt(5, 2026))
        assertEquals(51, p.ageAt(7, 2026))
    }

    @Test
    fun without_month_uses_only_the_year() {
        assertEquals(46, UserProfile(birthYear = 1980).ageAt(1, 2026))
    }

    @Test
    fun future_birth_gives_no_age() {
        assertNull(UserProfile(birthMonth = 1, birthYear = 2027).ageAt(12, 2026))
        assertEquals(0, UserProfile(birthMonth = 12, birthYear = 2026).ageAt(12, 2026))
    }
}
