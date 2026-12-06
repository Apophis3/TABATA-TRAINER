package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.profile.HrZone
import com.tuapp.tabatatrainer.util.profile.HrZones
import com.tuapp.tabatatrainer.util.profile.UserProfile

/**
 * Zonas de pulso para las vueltas por «Pulso» en directo (spec 013, D1, D7; unión del 2026-12-06 con la spec 012).
 * Los límites salen de las zonas del Perfil ([HrZones.of], una sola fuente): Reposo < 60 % (spec 012, D7 bis),
 * R0 60–70 %, R1 70–80 %, R2 80–90 %, R3 90–98 %, R3+ 98–100 % y R4 por encima de [refHr] (la FC máx del Perfil o,
 * sin ella, la de la edad). [restHr] (FC en reposo del Perfil) solo se usa para mostrar el suelo de Reposo.
 * Kotlin puro.
 *
 * Histéresis (D7): para subir de zona basta llegar a su límite; para bajar hay que quedar [HYSTERESIS_BPM] por
 * debajo del límite inferior de la zona en la que se estaba.
 */
class PulseZones(val refHr: Int, val restHr: Int? = null) {

    private val ranges = HrZones.of(refHr, restHr)

    /** Primer lpm de R0, R1, R2, R3, R3+ y R4 (en ese orden) */
    val bounds: List<Int> = ranges.drop(1).map { it.fromBpm }

    /** Zona de [hr] sin histéresis (para el tiempo en zona) */
    fun rawZoneOf(hr: Int): GaitKind = ZONES[bounds.count { hr >= it }]

    /** Zona de [hr] viniendo de [previous] (D7); [previous] que no sea una zona no cuenta */
    fun zoneOf(hr: Int, previous: GaitKind?): GaitKind {
        val raw = rawZoneOf(hr)
        if (previous == null) return raw
        val prevIndex = ZONES.indexOf(previous)
        if (prevIndex <= 0 || ZONES.indexOf(raw) >= prevIndex) return raw
        // Bajando: se sigue en la anterior hasta quedar HYSTERESIS_BPM por debajo de su límite inferior
        return if (hr > bounds[prevIndex - 1] - HYSTERESIS_BPM) previous else raw
    }

    /** Primer lpm de la zona; Reposo solo con FC en reposo (si no, null) */
    fun lowerBound(zone: GaitKind): Int? = when (val i = ZONES.indexOf(zone)) {
        -1 -> null
        0 -> ranges[0].fromBpm.takeIf { it > 0 }
        else -> bounds[i - 1]
    }

    /** Último lpm de la zona; R4 no tiene (null) */
    fun upperBound(zone: GaitKind): Int? = ZONES.indexOf(zone).takeIf { it in 0 until ZONES.lastIndex }?.let { bounds[it] - 1 }

    /** «R1 · Umbral aeróbico · 123–140 lpm» */
    fun rangeLabel(zone: GaitKind): String {
        val low = lowerBound(zone)
        val high = upperBound(zone)
        val range = when {
            low == null -> "< ${high!! + 1} lpm"
            high == null -> "≥ $low lpm"
            else -> "$low–$high lpm"
        }
        return "${GaitCardFormatter.name(zone)} · ${longName(zone)} · $range"
    }

    companion object {
        /** D7: lpm por debajo del límite para bajar de zona (provisional hasta el port, T-01 de la 013) */
        const val HYSTERESIS_BPM = 3

        /** De menos a más intensa */
        val ZONES = listOf(
            GaitKind.REST, GaitKind.R0, GaitKind.R1, GaitKind.R2, GaitKind.R3, GaitKind.R3_PLUS, GaitKind.R4
        )

        /** Las zonas del Perfil en el mes [month] del año [year]; null si no hay FC máx ni fecha de nacimiento */
        fun of(profile: UserProfile, month: Int, year: Int): PulseZones? =
            HrZones.reference(profile, month, year)?.let { PulseZones(it.bpm, profile.hrRest) }

        fun isZone(kind: GaitKind?): Boolean = kind != null && kind in ZONES

        /**
         * Pulsos cortos de vibración (013 RF-4.2): R0 = 1 … R4 = 6. Reposo = 0 (lleva una vibración larga propia,
         * spec 012 D7 bis) y lo que no es zona, también 0.
         */
        fun rank(kind: GaitKind): Int = ZONES.indexOf(kind).coerceAtLeast(0)

        /** El mismo nombre que en Ajustes → Zonas */
        fun longName(zone: GaitKind): String = profileZone(zone)?.title ?: ""

        private fun profileZone(zone: GaitKind): HrZone? = when (zone) {
            GaitKind.REST -> HrZone.REST
            GaitKind.R0 -> HrZone.R0
            GaitKind.R1 -> HrZone.R1
            GaitKind.R2 -> HrZone.R2
            GaitKind.R3 -> HrZone.R3
            GaitKind.R3_PLUS -> HrZone.R3_PLUS
            GaitKind.R4 -> HrZone.R4
            else -> null
        }
    }
}

/**
 * Clasificador por zonas de pulso (spec 013, RF-2.1, RF-2.2, D4): encaja en [GaitClassify]. Sin pulso ese segundo,
 * se mantiene la zona anterior (o R0 si aún no hay ninguna). Nunca Parado.
 */
class HrZoneClassifier(private val zones: PulseZones) : (GaitSample, GaitKind?) -> GaitKind {
    override fun invoke(sample: GaitSample, previous: GaitKind?): GaitKind {
        val hr = sample.hr?.takeIf { it > 0 }
        val prev = previous?.takeIf { PulseZones.isZone(it) }
        return if (hr == null) prev ?: GaitKind.R0 else zones.zoneOf(hr, prev)
    }
}
