package com.tuapp.tabatatrainer.util.profile

import kotlin.math.roundToInt

/**
 * Zonas de pulso de Pallarés por % de una FC de referencia (spec 012, D7 y R2). Desde el 2026-12-06 la referencia es
 * la FC máx del perfil o, sin ella, la de la edad ([HrZones.reference]); R3+ acaba en ella y R4 es «por encima de tu
 * FC máx» (convenio de la app). Textos propios de la app.
 * D7 bis (2026-12-06): [REST] «Reposo» por debajo de R0 (< 60 %).
 */
enum class HrZone(val label: String, val title: String, val feel: String, val purpose: String) {
    REST(
        "Rep", "Reposo",
        "Parado o casi: sin esfuerzo, como sentado o andando despacio.",
        "Es donde vuelves al parar. Sirve para ver cuánto bajas en las paradas y las recuperaciones.",
    ),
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
        "R4", "Por encima de tu FC máx",
        "Al límite: solo aguantas un rato muy corto.",
        "Si llegas aquí, tu FC máx real es más alta: súbela en Perfil. Ojo: calor o cansancio también suben el pulso.",
    ),
}

/**
 * Zona con sus lpm: de [fromBpm] a [toBpm] incluidos; [toBpm] null = sin tope (R4). Reposo empieza en 0 o, con FC en
 * reposo, en ella (solo para mostrarla: por debajo también es Reposo).
 */
data class HrZoneRange(val zone: HrZone, val fromBpm: Int, val toBpm: Int?) {
    /** «< 123 lpm», «123–140 lpm», «≥ 177 lpm». */
    fun rangeText(): String = when {
        fromBpm <= 0 && toBpm != null -> "< ${toBpm + 1} lpm"
        toBpm == null -> "≥ $fromBpm lpm"
        else -> "$fromBpm–$toBpm lpm"
    }
}

/** De dónde sale la FC de referencia de las zonas. */
enum class ZoneSource { HR_MAX, AGE }

/** FC de referencia de las zonas ([bpm]) y de dónde sale. */
data class ZoneReference(val bpm: Int, val source: ZoneSource)

object HrZones {
    /**
     * Referencia de las zonas (D7): la FC máx del perfil; sin ella, la de la edad (Tanaka) en [currentMonth] /
     * [currentYear]; sin ninguna, null (la tabla no sale).
     */
    fun reference(profile: UserProfile, currentMonth: Int, currentYear: Int): ZoneReference? {
        profile.hrMax?.let { return ZoneReference(it, ZoneSource.HR_MAX) }
        val byAge = profile.ageAt(currentMonth, currentYear)?.let(HrMaxSuggestions::byAge) ?: return null
        return ZoneReference(byAge, ZoneSource.AGE)
    }

    /**
     * Límite inferior de R0, R1, R2, R3 y R3+ en tanto por uno de la referencia (Reposo < 60, R0 60–70, R1 70–80,
     * R2 80–90, R3 90–98, R3+ 98–100).
     */
    private val LOWER_FRACTIONS = doubleArrayOf(0.60, 0.70, 0.80, 0.90, 0.98)

    /**
     * Las siete zonas con la FC de referencia [hrR3Plus] (plan §1; hoy la FC máx, ver [reference]): límite inferior =
     * `round(p × ref)`, superior = el siguiente − 1; R3+ acaba en ref y R4 empieza en ref + 1. Con 176: < 106 ·
     * 106–122 · 123–140 · 141–157 · 158–171 · 172–176 · ≥ 177. [hrRest] (FC en reposo del Perfil) solo pone el suelo
     * que se muestra en Reposo, si queda por debajo de R0.
     */
    fun of(hrR3Plus: Int, hrRest: Int? = null): List<HrZoneRange> {
        require(hrR3Plus > 0) { "FC de R3+ no válida: $hrR3Plus" }
        val lows = LOWER_FRACTIONS.map { (it * hrR3Plus).roundToInt() }
        val restFloor = hrRest?.takeIf { it in 1 until lows[0] } ?: 0
        return listOf(
            HrZoneRange(HrZone.REST, restFloor, lows[0] - 1),
            HrZoneRange(HrZone.R0, lows[0], lows[1] - 1),
            HrZoneRange(HrZone.R1, lows[1], lows[2] - 1),
            HrZoneRange(HrZone.R2, lows[2], lows[3] - 1),
            HrZoneRange(HrZone.R3, lows[3], lows[4] - 1),
            HrZoneRange(HrZone.R3_PLUS, lows[4], hrR3Plus),
            HrZoneRange(HrZone.R4, hrR3Plus + 1, null),
        )
    }

    /** Zona de [bpm] con la FC de R3+ [hrR3Plus]; por debajo de todo, Reposo. */
    fun zoneOf(bpm: Int, hrR3Plus: Int): HrZone =
        of(hrR3Plus).lastOrNull { bpm >= it.fromBpm }?.zone ?: HrZone.REST
}
