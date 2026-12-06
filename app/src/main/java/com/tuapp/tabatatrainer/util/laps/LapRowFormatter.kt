package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.service.LapData
import java.util.Locale

/**
 * Estilo visual de una fila de vuelta. Sale SOLO del [LapType] (RF-5.2), nunca de la posición ni de la distancia.
 * Los colores son ARGB (Long) para poder verificar el contraste en tests JVM sin Compose.
 */
data class LapRowStyle(
    val bold: Boolean,
    val textColorArgb: Long,
    val rowBackgroundArgb: Long,   // 0x00000000 = sin fondo
    val showFlag: Boolean          // refuerzo no cromático: bandera en las manuales
)

/** Fila lista para pintar: `etiqueta+nº · distancia · tiempo · ritmo` (R6) */
data class LapRowModel(
    val tag: String,          // "A" | "M" | "🏃" / "🚶" / "⏸" (spec 010, actividad)
    val label: String,        // "A3", "M2", "🏃2" (etiqueta + número dentro de su serie)
    val distanceKm: String,   // "1.00"
    val time: String,         // "05:30" | "1:02:03"
    val pace: String,         // "5:30" | "--"
    val style: LapRowStyle
)

/**
 * Formatea una vuelta para la lista (portrait y landscape comparten esto).
 *
 * - AUTO: tenue, color secundario, peso normal, etiqueta "A".
 * - MANUAL: negrita, color de acento, etiqueta "M", bandera y fondo tintado.
 * - ACTIVITY (spec 010, RF-6.7): color propio (cian), peso normal, fondo tintado y, como etiqueta, el icono de su
 *   actividad ("🏃2", "🚶3", "⏸1").
 * - Ritmo = tiempo de ESA vuelta / distancia de ESA vuelta; distancia 0 → "--" (nunca "0:00").
 */
object LapRowFormatter {

    /** Contra el fondo más claro de la pantalla (CoolGray 0xFF36454F) los tres colores superan 4.5:1 */
    const val AUTO_COLOR = 0xFFB0BEC5L
    const val MANUAL_COLOR = 0xFFFFB74DL
    const val MANUAL_ROW_BACKGROUND = 0x1FFFB74DL
    const val ACTIVITY_COLOR = 0xFF80DEEAL
    const val ACTIVITY_ROW_BACKGROUND = 0x1F80DEEAL

    const val NO_DATA = "--"

    /** Etiqueta de una vuelta ACTIVITY sin actividad guardada (fila corrupta o de una versión futura) */
    const val ACTIVITY_UNKNOWN_TAG = "Ac"

    /** Por encima de 60:00 /km la vuelta es en la práctica "parado": se muestra "--" */
    const val MAX_LAP_PACE_SEC_PER_KM = 3600

    val AUTO_STYLE = LapRowStyle(bold = false, textColorArgb = AUTO_COLOR, rowBackgroundArgb = 0x00000000L, showFlag = false)
    val MANUAL_STYLE = LapRowStyle(bold = true, textColorArgb = MANUAL_COLOR, rowBackgroundArgb = MANUAL_ROW_BACKGROUND, showFlag = true)
    val ACTIVITY_STYLE = LapRowStyle(bold = false, textColorArgb = ACTIVITY_COLOR, rowBackgroundArgb = ACTIVITY_ROW_BACKGROUND, showFlag = false)

    fun styleOf(type: LapType): LapRowStyle = when (type) {
        LapType.AUTO -> AUTO_STYLE
        LapType.MANUAL -> MANUAL_STYLE
        LapType.ACTIVITY -> ACTIVITY_STYLE
    }

    /** [kind] solo cuenta en las ACTIVITY: su icono es la etiqueta */
    fun tagOf(type: LapType, kind: GaitKind? = null): String = when (type) {
        LapType.AUTO -> "A"
        LapType.MANUAL -> "M"
        // Spec 013, RF-4.3: una vuelta por zonas lleva su zona («R2»), no el corazón, para distinguirlas
        LapType.ACTIVITY -> kind?.let { if (PulseZones.isZone(it)) GaitCardFormatter.name(it) else GaitCardFormatter.icon(it) }
            ?: ACTIVITY_UNKNOWN_TAG
    }

    /** Spec 010, RF-6.4: texto del aviso al confirmarse un cambio de actividad («🏃 Corriendo») */
    fun activityBanner(kind: GaitKind): String = "${GaitCardFormatter.icon(kind)} ${GaitCardFormatter.name(kind)}"

    fun format(
        type: LapType,
        typeNumber: Int,
        distanceMeters: Float,
        durationSeconds: Int,
        locale: Locale = Locale.getDefault(),
        kind: GaitKind? = null
    ): LapRowModel {
        val tag = tagOf(type, kind)
        val paceSec = PaceCalculator.secPerKm(durationSeconds, distanceMeters)
            ?.takeIf { it <= MAX_LAP_PACE_SEC_PER_KM }
        return LapRowModel(
            tag = tag,
            label = if (PulseZones.isZone(kind)) "$tag·$typeNumber" else "$tag$typeNumber",   // «R2·3»
            distanceKm = String.format(locale, "%.2f", distanceMeters.coerceAtLeast(0f) / 1000f),
            time = formatTime(durationSeconds),
            pace = PaceCalculator.format(paceSec),
            style = styleOf(type)
        )
    }

    /** Velocidad media de un tramo en km/h; sin tiempo o sin distancia, null (spec 011, RF-3.2, RF-3.3) */
    fun speedKmh(distanceMeters: Float, durationSeconds: Int): Float? =
        if (durationSeconds > 0 && distanceMeters > 0f) distanceMeters / durationSeconds * 3.6f else null

    /** «24.3»; null → "--" */
    fun formatSpeed(kmh: Float?, locale: Locale = Locale.getDefault()): String =
        kmh?.let { String.format(locale, "%.1f", it) } ?: NO_DATA

    /** Cadencia del cadenciómetro de una vuelta, en rpm sin unidad («78»); sin sensor o sin dato, "--" */
    fun bikeCadence(lap: LapData): String =
        if (lap.cadenceSource == CadenceSource.BIKE_SENSOR && lap.avgCadence > 0f) "${Math.round(lap.avgCadence)}"
        else NO_DATA

    fun formatTime(totalSeconds: Int): String {
        val s = totalSeconds.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }

    /** Contraste WCAG entre dos colores ARGB opacos (se ignora el alfa) */
    fun contrastRatio(foregroundArgb: Long, backgroundArgb: Long): Double {
        val l1 = relativeLuminance(foregroundArgb)
        val l2 = relativeLuminance(backgroundArgb)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private fun relativeLuminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
