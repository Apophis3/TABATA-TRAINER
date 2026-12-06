package com.tuapp.tabatatrainer.util.profile

import kotlin.math.roundToInt

/**
 * Zonas de pulso de Pallarés por % de la FC de R3+ (spec 012, D7 y R2; spec 013, D1). R4 por encima de la FC de
 * R3+ es un convenio de la app. Textos propios de la app.
 */
enum class HrZone(val label: String, val title: String, val feel: String, val purpose: String) {
    R0(
        "R0", "Regenerativo",
        "Muy cómodo: respiras por la nariz y puedes hablar sin parar.",
        "Calentar, soltar piernas y recuperar entre días duros.",
    ),
    R1(
        "R1", "Umbral aeróbico",
        "Cómodo: hablas con frases largas.",
        "Base aeróbica: salidas largas que se aguantan horas.",
    ),
    R2(
        "R2", "Umbral anaeróbico",
        "Exigente pero controlado: hablas con frases cortas.",
        "Ritmo sostenido; sube el ritmo que aguantas sin acumular cansancio.",
    ),
    R3(
        "R3", "VO2máx",
        "Duro: respiras fuerte y solo dices palabras sueltas.",
        "Series de varios minutos para subir el umbral y la potencia aeróbica.",
    ),
    R3_PLUS(
        "R3+", "VO2máx",
        "Muy duro: no puedes hablar; aguantas pocos minutos.",
        "Series cortas al máximo aeróbico para subir el VO2máx.",
    ),
    R4(
        "R4", "Por encima de R3+",
        "Al límite: solo aguantas un rato muy corto.",
        "Repeticiones cortas muy intensas. Ojo: calor, cansancio o deriva también suben el pulso.",
    ),
}

/** Zona con sus lpm: de [fromBpm] a [toBpm] incluidos; [toBpm] null = sin tope (R4). R0 empieza en 0. */
data class HrZoneRange(val zone: HrZone, val fromBpm: Int, val toBpm: Int?) {
    /** «< 123 lpm», «123–140 lpm», «≥ 177 lpm». */
    fun rangeText(): String = when {
        fromBpm <= 0 && toBpm != null -> "< ${toBpm + 1} lpm"
        toBpm == null -> "≥ $fromBpm lpm"
        else -> "$fromBpm–$toBpm lpm"
    }
}

object HrZones {
    /** Límite inferior de R1, R2, R3 y R3+ en tanto por uno de la FC de R3+ (< 70, 70–80, 80–90, 90–98, 98–100). */
    private val LOWER_FRACTIONS = doubleArrayOf(0.70, 0.80, 0.90, 0.98)

    /**
     * Las seis zonas con la FC de R3+ [hrR3Plus] (plan §1): límite inferior = `round(p × ref)`, superior = el
     * siguiente − 1; R3+ acaba en ref y R4 empieza en ref + 1. Con 176: < 123 · 123–140 · 141–157 · 158–171 ·
     * 172–176 · ≥ 177.
     */
    fun of(hrR3Plus: Int): List<HrZoneRange> {
        require(hrR3Plus > 0) { "FC de R3+ no válida: $hrR3Plus" }
        val lows = LOWER_FRACTIONS.map { (it * hrR3Plus).roundToInt() }
        return listOf(
            HrZoneRange(HrZone.R0, 0, lows[0] - 1),
            HrZoneRange(HrZone.R1, lows[0], lows[1] - 1),
            HrZoneRange(HrZone.R2, lows[1], lows[2] - 1),
            HrZoneRange(HrZone.R3, lows[2], lows[3] - 1),
            HrZoneRange(HrZone.R3_PLUS, lows[3], hrR3Plus),
            HrZoneRange(HrZone.R4, hrR3Plus + 1, null),
        )
    }

    /** Zona de [bpm] con la FC de R3+ [hrR3Plus]. */
    fun zoneOf(bpm: Int, hrR3Plus: Int): HrZone =
        of(hrR3Plus).lastOrNull { bpm >= it.fromBpm }?.zone ?: HrZone.R0
}
