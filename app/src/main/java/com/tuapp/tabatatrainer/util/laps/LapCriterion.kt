package com.tuapp.tabatatrainer.util.laps

/**
 * Criterio único de «Vueltas» para a pie y bici (spec 012, RF-5.2; `plan.md` §2 bis). Apagado por defecto.
 * Velocidad = solo GPS; Cadencia = pasos a pie, pedaladas en bici. Pulso llega en la T-02c.
 * Kotlin puro: las preferencias las guarda `ActivityLapSettings`.
 */
enum class LapCriterion(val label: String) {
    OFF("Apagado"),
    SPEED("Velocidad"),
    CADENCE("Cadencia");

    /** Criterio y sensibilidad que salen de los ajustes viejos (RF-5.3) */
    data class Migrated(val criterion: LapCriterion, val sensitivity: GaitSensitivity)

    companion object {
        val DEFAULT = OFF

        /** Valor guardado desconocido o ausente → null (entonces se migra de los ajustes viejos) */
        fun fromName(raw: String?): LapCriterion? = values().firstOrNull { it.name == raw }

        /**
         * RF-5.3: bici encendida → su criterio y su sensibilidad; si no, a pie encendido → Cadencia con su
         * sensibilidad; si no, Apagado · Normal.
         */
        fun migrate(oldFoot: ActivityLapMode, oldBike: BikeLapMode, oldBikeSensitivity: GaitSensitivity): Migrated =
            when {
                oldBike == BikeLapMode.SPEED -> Migrated(SPEED, oldBikeSensitivity)
                oldBike == BikeLapMode.CADENCE -> Migrated(CADENCE, oldBikeSensitivity)
                oldFoot.sensitivity != null -> Migrated(CADENCE, oldFoot.sensitivity)
                else -> Migrated(OFF, GaitSensitivity.NORMAL)
            }
    }
}
