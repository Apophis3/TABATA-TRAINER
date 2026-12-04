package com.tuapp.tabatatrainer.util.laps

import kotlin.math.roundToInt

/** Un tramo con el pulso medio (HR1) y los pasos/min medios de sus segundos; null si no hay dato (RF-4.4) */
data class GaitSegmentStats(
    val segment: GaitSegment,
    val avgHr: Int?,
    val avgSpm: Int?
)

/** Totales de una actividad para el resumen de la tarjeta (RF-4.3) */
data class GaitKindTotal(
    val kind: GaitKind,
    val count: Int,
    val durationSec: Int,
    val distanceM: Float
)

/**
 * Spec 010, fase A (R4): tramos de una sesión con sus métricas, listos para pintar.
 * [hasSteps] = false si ningún segundo tiene pasos/min (sesión antigua o sin podómetro): aviso de RF-4.5.
 */
data class GaitSummary(
    val segments: List<GaitSegmentStats>,
    val hasSteps: Boolean
) {
    /** Una entrada por actividad que aparece, en orden Corriendo, Andando, Parado (RF-4.3; el de [GaitKind]) */
    val totals: List<GaitKindTotal>
        get() = GaitKind.values().mapNotNull { kind ->
            val ofKind = segments.map { it.segment }.filter { it.kind == kind }
            if (ofKind.isEmpty()) null
            else GaitKindTotal(kind, ofKind.size, ofKind.sumOf { it.durationSec }, ofKind.sumOf { it.distanceM.toDouble() }.toFloat())
        }

    companion object {

        /** Trocea [samples] con [sensitivity] y calcula las medias de cada tramo; null si no hay muestras */
        fun build(samples: List<GaitSample>, sensitivity: GaitSensitivity): GaitSummary? {
            if (samples.isEmpty()) return null
            val segments = GaitSegmenter.segment(samples, sensitivity)
            val lastIndex = segments.lastIndex
            val stats = segments.mapIndexed { index, seg ->
                // Tramos contiguos [inicio, fin); el último incluye su segundo final
                val inside = samples.filter {
                    it.tSec >= seg.startSec && (it.tSec < seg.endSec || (index == lastIndex && it.tSec == seg.endSec))
                }
                GaitSegmentStats(
                    segment = seg,
                    avgHr = inside.mapNotNull { it.hr }.averageOrNull(),
                    avgSpm = inside.mapNotNull { it.spm }.averageOrNull()
                )
            }
            return GaitSummary(stats, hasSteps = samples.any { it.spm != null })
        }

        private fun List<Int>.averageOrNull(): Int? = if (isEmpty()) null else average().roundToInt()
    }
}
