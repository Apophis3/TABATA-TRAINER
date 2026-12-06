package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport

/**
 * Criterio único de «Vueltas» para a pie y bici (spec 012, RF-5.2; `plan.md` §2 bis). Auto por defecto (RF-5.2 bis).
 * Auto = a pie Velocidad, en bici Pulso (sin zonas, Velocidad); Velocidad = solo GPS; Cadencia = pasos a pie,
 * pedaladas en bici; Pulso = zonas R0–R4 con HR1 o HR2 (T-02c, con el clasificador en directo de la spec 013).
 * Kotlin puro: las preferencias las guarda `ActivityLapSettings`.
 */
enum class LapCriterion(val label: String) {
    AUTO("Auto"),
    OFF("Apagado"),
    SPEED("Velocidad"),
    CADENCE("Cadencia"),
    PULSE("Pulso");

    /**
     * RF-5.2 bis: el criterio que se aplica con [sport]. Auto → a pie Velocidad; en bici Pulso, o Velocidad si el
     * Perfil no da zonas ([hasZones]). Los demás no cambian.
     */
    fun resolve(sport: RideSport, hasZones: Boolean): LapCriterion = when {
        this != AUTO -> this
        sport == RideSport.BIKE && hasZones -> PULSE
        else -> SPEED
    }

    /** Criterio y sensibilidad que salen de los ajustes viejos (RF-5.3) */
    data class Migrated(val criterion: LapCriterion, val sensitivity: GaitSensitivity)

    companion object {
        val DEFAULT = AUTO

        /** Valor guardado desconocido o ausente → null (entonces se migra de los ajustes viejos) */
        fun fromName(raw: String?): LapCriterion? = values().firstOrNull { it.name == raw }

        /**
         * RF-5.3: bici encendida → su criterio y su sensibilidad; si no, a pie encendido → Cadencia (o Pulso si iba por
         * zonas) con su sensibilidad; si no, [DEFAULT] (Auto) · Normal. Las zonas del 2026-12-04 se guardaron como
         * `bike_mode = ZONES` ([oldBikeZones]) y `foot_criterion = ZONES` ([oldFootZones]).
         */
        fun migrate(
            oldFoot: ActivityLapMode,
            oldBike: BikeLapMode,
            oldBikeSensitivity: GaitSensitivity,
            oldBikeZones: Boolean = false,
            oldFootZones: Boolean = false
        ): Migrated =
            when {
                oldBikeZones -> Migrated(PULSE, oldBikeSensitivity)
                oldBike == BikeLapMode.SPEED -> Migrated(SPEED, oldBikeSensitivity)
                oldBike == BikeLapMode.CADENCE -> Migrated(CADENCE, oldBikeSensitivity)
                oldFoot.sensitivity != null -> Migrated(if (oldFootZones) PULSE else CADENCE, oldFoot.sensitivity)
                else -> Migrated(DEFAULT, GaitSensitivity.NORMAL)
            }
    }
}
