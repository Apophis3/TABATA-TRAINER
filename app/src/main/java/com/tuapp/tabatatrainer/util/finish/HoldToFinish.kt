package com.tuapp.tabatatrainer.util.finish

/**
 * Spec 019, D1 / P1: terminar se hace manteniendo pulsado [HOLD_MS].
 *
 * - [progress]: lo que se dibuja en el anillo (0 a 1) mientras se mantiene.
 * - [onRelease]: al soltar, si se llegó a [HOLD_MS] se abre la hoja de fin; si no, solo el aviso
 *   «Mantén pulsado para terminar».
 *
 * Kotlin puro (sin Android).
 */
object HoldToFinish {
    const val HOLD_MS = 2000L

    enum class Release { OPEN_SHEET, SHOW_HINT }

    fun progress(pressedAtMs: Long, nowMs: Long): Float =
        ((nowMs - pressedAtMs).coerceAtLeast(0L).toFloat() / HOLD_MS).coerceIn(0f, 1f)

    fun isComplete(pressedAtMs: Long, nowMs: Long): Boolean = nowMs - pressedAtMs >= HOLD_MS

    fun onRelease(pressedAtMs: Long, releasedAtMs: Long): Release =
        if (isComplete(pressedAtMs, releasedAtMs)) Release.OPEN_SHEET else Release.SHOW_HINT
}
