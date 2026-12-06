package com.tuapp.tabatatrainer.util.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 012, D7 y R2: zonas de Pallarés por % de la FC de R3+ (`plan.md` §1) */
class HrZonesTest {

    @Test
    fun user_zones_with_176_match_d7() {
        val z = HrZones.of(176)
        assertEquals(HrZone.values().toList(), z.map { it.zone })
        assertEquals(HrZoneRange(HrZone.REST, 0, 105), z[0])   // D7 bis: < 60 %
        assertEquals(HrZoneRange(HrZone.R0, 106, 122), z[1])
        assertEquals(HrZoneRange(HrZone.R1, 123, 140), z[2])
        assertEquals(HrZoneRange(HrZone.R2, 141, 157), z[3])
        assertEquals(HrZoneRange(HrZone.R3, 158, 171), z[4])
        assertEquals(HrZoneRange(HrZone.R3_PLUS, 172, 176), z[5])
        assertEquals(HrZoneRange(HrZone.R4, 177, null), z[6])
    }

    @Test
    fun range_texts() {
        val z = HrZones.of(176)
        assertEquals("< 106 lpm", z[0].rangeText())
        assertEquals("106–122 lpm", z[1].rangeText())
        assertEquals("123–140 lpm", z[2].rangeText())
        assertEquals("172–176 lpm", z[5].rangeText())
        assertEquals("≥ 177 lpm", z[6].rangeText())
    }

    @Test
    fun rest_zone_with_the_users_numbers_and_resting_hr_as_floor() {
        // D7 bis (2026-12-06): FC máx 185 y en reposo 60 → Reposo 60–110, R0 111–129
        val z = HrZones.of(185, hrRest = 60)
        assertEquals(HrZoneRange(HrZone.REST, 60, 110), z[0])
        assertEquals("60–110 lpm", z[0].rangeText())
        assertEquals(HrZoneRange(HrZone.R0, 111, 129), z[1])
        // Sin FC en reposo, o con una que no queda por debajo de R0: «< 111»
        assertEquals("< 111 lpm", HrZones.of(185).first().rangeText())
        assertEquals("< 111 lpm", HrZones.of(185, hrRest = 115).first().rangeText())
        // Por debajo de la FC en reposo también es Reposo
        assertEquals(HrZone.REST, HrZones.zoneOf(45, 185))
        assertEquals(HrZone.REST, HrZones.zoneOf(110, 185))
        assertEquals(HrZone.R0, HrZones.zoneOf(111, 185))
    }

    @Test
    fun zones_are_contiguous_for_every_valid_reference() {
        for (ref in ProfileRules.HR_R3_PLUS) {
            val z = HrZones.of(ref)
            for (i in 1 until z.size) assertEquals("ref $ref, zona $i", z[i - 1].toBpm!! + 1, z[i].fromBpm)
            assertEquals(ref, z[5].toBpm)
            assertNull(z[6].toBpm)
        }
    }

    @Test
    fun zone_of_bpm_at_the_edges() {
        assertEquals(HrZone.REST, HrZones.zoneOf(0, 176))
        assertEquals(HrZone.REST, HrZones.zoneOf(105, 176))
        assertEquals(HrZone.R0, HrZones.zoneOf(106, 176))
        assertEquals(HrZone.R0, HrZones.zoneOf(122, 176))
        assertEquals(HrZone.R1, HrZones.zoneOf(123, 176))
        assertEquals(HrZone.R1, HrZones.zoneOf(140, 176))
        assertEquals(HrZone.R2, HrZones.zoneOf(141, 176))
        assertEquals(HrZone.R3, HrZones.zoneOf(158, 176))
        assertEquals(HrZone.R3, HrZones.zoneOf(171, 176))
        assertEquals(HrZone.R3_PLUS, HrZones.zoneOf(172, 176))
        assertEquals(HrZone.R3_PLUS, HrZones.zoneOf(176, 176))
        assertEquals(HrZone.R4, HrZones.zoneOf(177, 176))
        assertEquals(HrZone.R4, HrZones.zoneOf(220, 176))
    }

    @Test
    fun labels_and_texts_present() {
        assertEquals(listOf("Rep", "R0", "R1", "R2", "R3", "R3+", "R4"), HrZone.values().map { it.label })
        for (zone in HrZone.values()) {
            assertTrue(zone.label, zone.title.isNotBlank() && zone.feel.isNotBlank() && zone.purpose.isNotBlank())
        }
    }

    @Test
    fun reference_is_hr_max_when_set() {
        val p = UserProfile(hrMax = 172, birthMonth = 9, birthYear = 1974)
        assertEquals(ZoneReference(172, ZoneSource.HR_MAX), HrZones.reference(p, 12, 2026))
        val z = HrZones.of(172)
        assertEquals(listOf(0, 103, 120, 138, 155, 169, 173), z.map { it.fromBpm })
        assertEquals(172, z[5].toBpm)
    }

    @Test
    fun reference_falls_back_to_age() {
        // 52 años: 208 − 0,7 × 52 = 171,6 → 172
        val p = UserProfile(birthMonth = 9, birthYear = 1974)
        assertEquals(ZoneReference(172, ZoneSource.AGE), HrZones.reference(p, 12, 2026))
    }

    @Test
    fun no_reference_without_hr_max_or_birth() {
        assertNull(HrZones.reference(UserProfile(hrRest = 60, hrR3Plus = 176), 12, 2026))
    }
}
