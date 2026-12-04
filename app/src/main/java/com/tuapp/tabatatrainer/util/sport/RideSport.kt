package com.tuapp.tabatatrainer.util.sport

/**
 * Deporte de una ruta (spec 011, RF-1.1; `plan.md` §1): A pie o Bici. Kotlin puro, sin Android.
 * Se guarda en `workout_sessions.sport` con su [name] (RF-2.1).
 */
enum class RideSport(val label: String) {
    FOOT("A pie"),
    BIKE("Bici");

    /** En bici los pasos no se enseñan (RF-3.4, RF-6.1); se siguen grabando */
    val showsSteps: Boolean get() = this == FOOT

    companion object {
        /** `activityType` de las rutas (el mismo texto que escribe `FreeRideService`) */
        const val ACTIVITY_FREE_RIDE = "FREE_RIDE"

        /** Valor guardado → deporte; ausente o desconocido → null */
        fun fromName(raw: String?): RideSport? = values().firstOrNull { it.name == raw }

        /**
         * Deporte de una sesión guardada (RF-2.2, D9). Con deporte guardado, ese. Una ruta antigua sin deporte es Bici si
         * tiene cadencia media de bici > 0, y A pie si no. Las sesiones que no son rutas (Tabata) no tienen deporte: null.
         */
        fun ofLegacy(activityType: String, sport: String?, avgCadence: Float?): RideSport? {
            if (activityType != ACTIVITY_FREE_RIDE) return null
            return fromName(sport) ?: if (avgCadence != null && avgCadence > 0f) BIKE else FOOT
        }
    }
}

/**
 * Ajuste «Deporte» de Ruta Libre (spec 011, RF-1.2): Auto (por defecto), A pie o Bici. Kotlin puro: las preferencias
 * las guarda `RideSportSettings` (T-03).
 */
enum class RideSportMode(val label: String) {
    AUTO("Auto"),
    FOOT("A pie"),
    BIKE("Bici");

    /** Al tocar la pastilla: Auto → A pie → Bici → Auto */
    fun next(): RideSportMode = values()[(ordinal + 1) % values().size]

    /** Deporte con el que empieza una ruta con este ajuste: Auto empieza A pie (RF-1.3) */
    val startSport: RideSport get() = if (this == BIKE) RideSport.BIKE else RideSport.FOOT

    companion object {
        val DEFAULT = AUTO

        /** Valor guardado desconocido o ausente → Auto */
        fun fromName(raw: String?): RideSportMode = values().firstOrNull { it.name == raw } ?: DEFAULT
    }
}
