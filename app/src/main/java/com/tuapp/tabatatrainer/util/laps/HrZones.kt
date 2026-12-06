package com.tuapp.tabatatrainer.util.laps

import kotlin.math.roundToInt

/**
 * Zonas de pulso de Pallarés por % de la FC de R3+ (spec 013, D1): R0 < 70 %, R1 70–80 %, R2 80–90 %, R3 90–98 %,
 * R3+ 98–100 % y, por encima de la FC de R3+, R4 (convenio de la app). Kotlin puro.
 *
 * Histéresis (D7): para subir de zona basta llegar a su límite; para bajar hay que quedar [HYSTERESIS_BPM] por
 * debajo del límite inferior de la zona en la que se estaba.
 */
class HrZones(val r3PlusHr: Int) {

    /** Primer lpm de R1, R2, R3, R3+ y R4 (en ese orden) */
    val bounds: List<Int> = PERCENTS.map { (r3PlusHr * it).roundToInt() } + (r3PlusHr + 1)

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

    /** Primer lpm de la zona; R0 no tiene (null) */
    fun lowerBound(zone: GaitKind): Int? = ZONES.indexOf(zone).takeIf { it > 0 }?.let { bounds[it - 1] }

    /** Último lpm de la zona; R4 no tiene (null) */
    fun upperBound(zone: GaitKind): Int? = ZONES.indexOf(zone).takeIf { it in 0 until ZONES.lastIndex }?.let { bounds[it] - 1 }

    /** RF-1.3: «R1 · Umbral aeróbico · 123–140 lpm» */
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
        /** D7: lpm por debajo del límite para bajar de zona (provisional hasta el port, T-01) */
        const val HYSTERESIS_BPM = 3
        /** RF-1.1 */
        const val MIN_R3_PLUS_HR = 120
        const val MAX_R3_PLUS_HR = 230

        private val PERCENTS = listOf(0.70, 0.80, 0.90, 0.98)

        /** De menos a más intensa */
        val ZONES = listOf(GaitKind.R0, GaitKind.R1, GaitKind.R2, GaitKind.R3, GaitKind.R3_PLUS, GaitKind.R4)

        fun isZone(kind: GaitKind?): Boolean = kind != null && kind in ZONES

        /** Puesto de la zona: R0 = 1 … R4 = 6 (pulsos de vibración, RF-4.2); 0 si no es zona */
        fun rank(kind: GaitKind): Int = ZONES.indexOf(kind) + 1

        fun isValid(hr: Int): Boolean = hr in MIN_R3_PLUS_HR..MAX_R3_PLUS_HR

        fun longName(zone: GaitKind): String = when (zone) {
            GaitKind.R0 -> "Regenerativo"
            GaitKind.R1 -> "Umbral aeróbico"
            GaitKind.R2 -> "Umbral anaeróbico"
            GaitKind.R3 -> "VO2máx"
            GaitKind.R3_PLUS -> "VO2máx"
            GaitKind.R4 -> "Por encima de R3+"
            else -> ""
        }
    }
}

/**
 * Clasificador por zonas de pulso (spec 013, RF-2.1, RF-2.2, D4): encaja en [GaitClassify]. Sin pulso ese segundo,
 * se mantiene la zona anterior (o R0 si aún no hay ninguna). Nunca Parado.
 */
class HrZoneClassifier(private val zones: HrZones) : (GaitSample, GaitKind?) -> GaitKind {
    override fun invoke(sample: GaitSample, previous: GaitKind?): GaitKind {
        val hr = sample.hr?.takeIf { it > 0 }
        val prev = previous?.takeIf { HrZones.isZone(it) }
        return if (hr == null) prev ?: GaitKind.R0 else zones.zoneOf(hr, prev)
    }
}
