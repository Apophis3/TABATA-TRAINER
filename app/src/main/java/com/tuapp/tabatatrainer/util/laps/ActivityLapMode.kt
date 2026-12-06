package com.tuapp.tabatatrainer.util.laps

/**
 * Ajuste «Vueltas por actividad» (spec 010, RF-6.1; `plan.md` §5.4): Apagado o una de las tres sensibilidades.
 * Apagado por defecto. Kotlin puro: las preferencias las guarda `ActivityLapSettings`.
 */
enum class ActivityLapMode(val sensitivity: GaitSensitivity?) {
    OFF(null),
    SOFT(GaitSensitivity.SOFT),
    NORMAL(GaitSensitivity.NORMAL),
    TWITCHY(GaitSensitivity.TWITCHY);

    /** Al tocar la pastilla: Apagado → Suave → Normal → Nerviosa → Apagado */
    fun next(): ActivityLapMode = values()[(ordinal + 1) % values().size]

    /** Nombre en pantalla (RF-3.1: nunca números) */
    val label: String get() = sensitivity?.let { GaitCardFormatter.label(it) } ?: "Apagado"

    companion object {
        val DEFAULT = OFF

        /** Valor guardado desconocido o ausente → Apagado */
        fun fromName(raw: String?): ActivityLapMode = values().firstOrNull { it.name == raw } ?: DEFAULT
    }
}

/**
 * Criterio de «Vueltas por actividad» a pie (spec 013, RF-3.1): andar / correr (spec 010) o zonas de pulso. Va aparte
 * de [ActivityLapMode] (encendido y sensibilidad), así lo guardado antes sigue valiendo igual. Por defecto, andar / correr.
 */
enum class FootLapCriterion(val label: String) {
    GAIT("Andar-correr"),
    ZONES("Zonas");

    companion object {
        val DEFAULT = GAIT

        fun fromName(raw: String?): FootLapCriterion = values().firstOrNull { it.name == raw } ?: DEFAULT
    }
}
