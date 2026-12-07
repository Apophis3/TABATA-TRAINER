package com.tuapp.tabatatrainer.util.finish

/**
 * Spec 019, D3 / P3 / P4: cómo sale la hoja de fin.
 *
 * - [ASK_DISCARD]: la grabación dura menos de [MIN_SECONDS] o, solo en Ruta libre, mide menos de
 *   [MIN_DISTANCE_M]. La hoja pregunta «¿Descartar?» y Descartar pasa a ser la opción principal.
 * - [NORMAL]: Guardar es la principal; Descartar, pequeña y aparte.
 *
 * Se decide **al soltar** el botón y no cambia aunque la grabación siga con la hoja abierta (P2).
 * En Ruta libre sin distancia (sin GPS) cuenta como 0 m.
 *
 * Kotlin puro (sin Android).
 */
enum class FinishSheetMode {
    NORMAL,
    ASK_DISCARD;

    companion object {
        const val MIN_SECONDS = 60
        const val MIN_DISTANCE_M = 100f

        fun of(isFreeRide: Boolean, totalSeconds: Int, distanceMeters: Float?): FinishSheetMode {
            if (totalSeconds < MIN_SECONDS) return ASK_DISCARD
            if (isFreeRide && (distanceMeters ?: 0f) < MIN_DISTANCE_M) return ASK_DISCARD
            return NORMAL
        }
    }
}
