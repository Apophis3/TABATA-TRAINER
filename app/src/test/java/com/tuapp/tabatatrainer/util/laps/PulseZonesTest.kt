package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.laps.GaitKind.R0
import com.tuapp.tabatatrainer.util.laps.GaitKind.R1
import com.tuapp.tabatatrainer.util.laps.GaitKind.R2
import com.tuapp.tabatatrainer.util.laps.GaitKind.R3
import com.tuapp.tabatatrainer.util.laps.GaitKind.R3_PLUS
import com.tuapp.tabatatrainer.util.laps.GaitKind.R4
import com.tuapp.tabatatrainer.util.profile.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 013, T-02 (unida a la 012): zonas de Pallarés por % de la FC de referencia del Perfil (D1), histéresis (D7) y clasificador (RF-2.1, RF-2.2, D4) */
class PulseZonesTest {

    private val zones = PulseZones(176)

    @Test
    fun bounds_with_r3_plus_176_match_the_spec_table() {
        assertEquals(listOf(123, 141, 158, 172, 177), zones.bounds)
        assertEquals(R0, zones.rawZoneOf(122))
        assertEquals(R1, zones.rawZoneOf(123))
        assertEquals(R1, zones.rawZoneOf(140))
        assertEquals(R2, zones.rawZoneOf(141))
        assertEquals(R3, zones.rawZoneOf(158))
        assertEquals(R3, zones.rawZoneOf(171))
        assertEquals(R3_PLUS, zones.rawZoneOf(172))
        assertEquals(R3_PLUS, zones.rawZoneOf(176))
        assertEquals(R4, zones.rawZoneOf(177))
        assertEquals(R4, zones.rawZoneOf(196))
        assertEquals(R0, zones.rawZoneOf(60))
    }

    @Test
    fun going_up_needs_the_bound_going_down_needs_three_below() {
        assertEquals(R2, zones.zoneOf(141, R1))          // sube al llegar al límite
        assertEquals(R4, zones.zoneOf(177, R1))          // puede saltar varias
        assertEquals(R2, zones.zoneOf(140, R2))          // 1 por debajo: sigue en R2
        assertEquals(R2, zones.zoneOf(139, R2))
        assertEquals(R1, zones.zoneOf(138, R2))          // 3 por debajo de 141: baja
        assertEquals(R4, zones.zoneOf(175, R4))          // R4 empieza en 177: baja en 174
        assertEquals(R3_PLUS, zones.zoneOf(174, R4))
        assertEquals(R0, zones.zoneOf(100, R3))          // muy abajo baja del todo
        assertEquals(R1, zones.zoneOf(139, null))        // sin zona anterior, sin histéresis
        assertEquals(R1, zones.zoneOf(139, GaitKind.RIDE))
    }

    @Test
    fun range_labels_show_the_bpm_of_each_zone() {
        assertEquals("R0 · Regenerativo · < 123 lpm", zones.rangeLabel(R0))
        assertEquals("R1 · Umbral aeróbico · 123–140 lpm", zones.rangeLabel(R1))
        assertEquals("R3+ · VO2máx · 172–176 lpm", zones.rangeLabel(R3_PLUS))
        assertEquals("R4 · Por encima de tu FC máx · ≥ 177 lpm", zones.rangeLabel(R4))
    }

    @Test
    fun rank_and_names() {
        assertEquals((1..6).toList(), PulseZones.ZONES.map { PulseZones.rank(it) })
        assertFalse(PulseZones.isZone(GaitKind.STOPPED))
        assertEquals("R3+", GaitCardFormatter.name(R3_PLUS))
        assertEquals("Actividad · R2", LapExportRows.typeLabel(LapType.ACTIVITY, "R2"))
        assertEquals("Actividad · R3+", LapExportRows.typeLabel(LapType.ACTIVITY, "R3_PLUS"))
    }

    @Test
    fun classifier_keeps_the_zone_without_pulse_and_never_stops() {
        val classify = HrZoneClassifier(zones)
        fun sample(hr: Int?) = GaitSample(tSec = 0, distanceM = 0f, speedKmh = 0f, hr = hr)
        assertEquals(R2, classify(sample(150), null))
        assertEquals(R2, classify(sample(null), R2))
        assertEquals(R2, classify(sample(0), R2))
        assertEquals(R0, classify(sample(null), null))
        assertEquals(R1, classify(sample(139), GaitKind.STOPPED))
        for (hr in listOf(null, 0, 40, 120, 150, 200)) {
            assertNotEquals(GaitKind.STOPPED, classify(sample(hr), GaitKind.STOPPED))
        }
    }

    @Test
    fun zone_laps_are_tagged_with_their_zone_in_the_lap_list() {
        val row = LapRowFormatter.format(LapType.ACTIVITY, 3, 1000f, 300, kind = R2)
        assertEquals("R2", row.tag)
        assertEquals("R2·3", row.label)
        assertEquals("❤️ R2", LapRowFormatter.activityBanner(R2))
        assertEquals("🏃3", LapRowFormatter.format(LapType.ACTIVITY, 3, 1000f, 300, kind = GaitKind.RUN).label)
    }

    @Test
    fun zones_come_from_the_profile_hr_max_or_the_age() {
        // FC máx del Perfil (185, la del usuario el 2026-12-06)
        val byMax = PulseZones.of(UserProfile(hrMax = 185), 12, 2026)!!
        assertEquals(185, byMax.refHr)
        assertEquals(listOf(130, 148, 167, 181, 186), byMax.bounds)
        // Sin FC máx, la de la edad (Tanaka: 208 − 0,7 × 51 = 172)
        assertEquals(172, PulseZones.of(UserProfile(birthYear = 1975), 12, 2026)!!.refHr)
        // Sin FC máx ni nacimiento: sin zonas (Pulso queda apagado)
        assertNull(PulseZones.of(UserProfile(hrR3Plus = 176), 12, 2026))
    }
}
