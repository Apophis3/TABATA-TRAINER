package com.tuapp.tabatatrainer.util.finish

/**
 * Spec 019: plazos de la papelera (D4) y de «Seguir esta salida» (D5, P7).
 *
 * Kotlin puro (sin Android).
 */
object TrashPolicy {
    const val KEEP_DAYS = 30
    const val DAY_MS = 24L * 60 * 60 * 1000
    const val KEEP_MS = KEEP_DAYS * DAY_MS

    const val CONTINUE_HOURS = 6
    const val CONTINUE_MS = CONTINUE_HOURS * 60L * 60 * 1000

    /** Actividad de la Ruta libre en `workout_sessions.activityType`. */
    const val FREE_RIDE = "FREE_RIDE"

    /** D4: lleva más de 30 días en la papelera → se borra de verdad. */
    fun isExpired(deletedAtMs: Long, nowMs: Long): Boolean = nowMs - deletedAtMs > KEEP_MS

    /** Para la consulta de la purga: se borran las que tengan `deletedAt` menor que esto. */
    fun expiryLimit(nowMs: Long): Long = nowMs - KEEP_MS

    /** Días enteros que le quedan en la papelera (para «Se borra en N días»); 0 si ya ha caducado. */
    fun daysLeft(deletedAtMs: Long, nowMs: Long): Int {
        val leftMs = deletedAtMs + KEEP_MS - nowMs
        if (leftMs <= 0) return 0
        return ((leftMs + DAY_MS - 1) / DAY_MS).toInt()   // hacia arriba: 1 h que quede es «1 día»
    }

    /**
     * D5 / P7: se ofrece «Seguir esta salida» si es una Ruta libre, es la sesión más reciente de las visibles
     * ([isLatest]), no está en la papelera, no hay otra grabación en marcha y terminó hace 6 h o menos.
     */
    fun canContinue(
        activityType: String,
        endTimeMs: Long?,
        deletedAtMs: Long?,
        isLatest: Boolean,
        recordingRunning: Boolean,
        nowMs: Long
    ): Boolean {
        if (activityType != FREE_RIDE) return false
        if (!isLatest || deletedAtMs != null || recordingRunning) return false
        val end = endTimeMs ?: return false
        val since = nowMs - end
        return since in 0..CONTINUE_MS
    }
}
