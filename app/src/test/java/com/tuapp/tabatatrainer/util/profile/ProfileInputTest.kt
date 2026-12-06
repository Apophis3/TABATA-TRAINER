package com.tuapp.tabatatrainer.util.profile

import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 012, plan §2: lectura de los campos del perfil */
class ProfileInputTest {

    @Test
    fun integers() {
        assertEquals(FieldInput.Value(176), ProfileInput.parseInt("176"))
        assertEquals(FieldInput.Value(176), ProfileInput.parseInt(" 176 "))
        assertEquals(FieldInput.Empty, ProfileInput.parseInt("  "))
        assertEquals(FieldInput.Invalid, ProfileInput.parseInt("17a"))
        assertEquals(FieldInput.Invalid, ProfileInput.parseInt("176,5"))
    }

    @Test
    fun decimals_with_comma_or_point() {
        assertEquals(FieldInput.Value(72.5f), ProfileInput.parseDecimal("72,5"))
        assertEquals(FieldInput.Value(72.5f), ProfileInput.parseDecimal("72.5"))
        assertEquals(FieldInput.Value(72f), ProfileInput.parseDecimal("72"))
        assertEquals(FieldInput.Empty, ProfileInput.parseDecimal(""))
        assertEquals(FieldInput.Invalid, ProfileInput.parseDecimal("7,2,5"))
        assertEquals(FieldInput.Invalid, ProfileInput.parseDecimal("NaN"))
    }

    @Test
    fun weight_text() {
        assertEquals("72,5", ProfileInput.formatWeight(72.5f))
        assertEquals("72", ProfileInput.formatWeight(72f))
        assertEquals("72,5", ProfileInput.formatWeight(72.46f))
        assertEquals("", ProfileInput.formatWeight(null))
        assertEquals("176", ProfileInput.formatInt(176))
        assertEquals("", ProfileInput.formatInt(null))
    }
}
