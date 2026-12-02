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
