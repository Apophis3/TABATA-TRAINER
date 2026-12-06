package com.tuapp.tabatatrainer.util.laps

import java.util.Locale

/** Una fila de la tarjeta de tramos, ya con los textos (RF-4.4). [spm] es null si la sesión no tiene pasos. */
data class GaitRowModel(
    val icon: String,
    val duration: String,
    val distance: String,
    val pace: String,
    val hr: String,
    val spm: String?
)

/**
 * Spec 010, fase A (R4): textos de la tarjeta «Tramos andando / corriendo». Sin Android: la pantalla solo pinta
 * lo que sale de aquí (constitución, punto 2).
 */
object GaitCardFormatter {

    const val TITLE = "Tramos andando / corriendo"
    const val NO_STEPS_WARNING = "Sin pasos guardados: tramos calculados solo por la velocidad"

    fun icon(kind: GaitKind): String = when (kind) {
        GaitKind.RUN -> "🏃"
        GaitKind.WALK -> "🚶"
        GaitKind.RIDE -> "🚴"            // spec 011, RF-9.2
        GaitKind.INTERVAL -> "🔥"
        GaitKind.RECOVERY -> "😮‍💨"
        GaitKind.REST, GaitKind.R0, GaitKind.R1, GaitKind.R2, GaitKind.R3, GaitKind.R3_PLUS, GaitKind.R4 ->
            "❤️"   // spec 013, RF-4.2
        GaitKind.STOPPED -> "⏸"
    }

    fun name(kind: GaitKind): String = when (kind) {
        GaitKind.RUN -> "Corriendo"
        GaitKind.WALK -> "Andando"
        GaitKind.RIDE -> "Rodando"       // spec 011, RF-9.2
        GaitKind.INTERVAL -> "Intervalo"
        GaitKind.RECOVERY -> "Recuperación"
        GaitKind.REST -> "Rep"           // spec 012, D7 bis (Reposo, por debajo de R0)
        GaitKind.R0 -> "R0"              // spec 013, RF-4.1 (Pallarés)
        GaitKind.R1 -> "R1"
        GaitKind.R2 -> "R2"
        GaitKind.R3 -> "R3"
        GaitKind.R3_PLUS -> "R3+"
        GaitKind.R4 -> "R4"
        GaitKind.STOPPED -> "Parado"
    }

    /** Nombre del nivel para el selector (RF-3.1: nunca números) */
    fun label(sensitivity: GaitSensitivity): String = when (sensitivity) {
        GaitSensitivity.SOFT -> "Suave"
        GaitSensitivity.NORMAL -> "Normal"
        GaitSensitivity.TWITCHY -> "Nerviosa"
    }

    /**
     * RF-4.3: «🏃 Corriendo · 5 tramos · 22:10 · 4,12 km» y, para las paradas, sin distancia:
     * «⏸ Parado · 3 · 1:40».
     */
    fun summaryLine(total: GaitKindTotal, locale: Locale = Locale.getDefault()): String {
        val head = "${icon(total.kind)} ${name(total.kind)}"
        val time = duration(total.durationSec)
        return if (total.kind == GaitKind.STOPPED) "$head · ${total.count} · $time"
        else "$head · ${total.count} ${if (total.count == 1) "tramo" else "tramos"} · $time · ${km(total.distanceM, locale)}"
    }

    /** RF-4.4: icono, duración, distancia, ritmo, pulso medio y pasos/min medios (solo si la sesión tiene pasos) */
    fun row(stats: GaitSegmentStats, hasSteps: Boolean, locale: Locale = Locale.getDefault()): GaitRowModel {
        val seg = stats.segment
        return GaitRowModel(
            icon = icon(seg.kind),
            duration = duration(seg.durationSec),
            distance = km(seg.distanceM, locale),
            pace = PaceCalculator.format(seg.paceSecPerKm),
            hr = stats.avgHr?.toString() ?: "--",
            spm = if (hasSteps) stats.avgSpm?.toString() ?: "--" else null
        )
    }

    /** «m:ss», o «h:mm:ss» desde una hora */
    fun duration(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    fun km(meters: Float, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.2f km", meters.coerceAtLeast(0f) / 1000f)
}
