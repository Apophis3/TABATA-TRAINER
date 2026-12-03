package com.tuapp.tabatatrainer.util.sport

/**
 * Cadencia que se graba en cada lectura segundo a segundo de la ruta (spec 011, RF-2.4, D12; `plan.md` §6 bis).
 * Kotlin puro, sin Android.
 *
 * Regla por segundo: C1 si emite y marca > 0; si no, C2 si emite y marca > 0; si no, null (sin cadencia). Si emiten
 * los dos, C1. «Emite» es el `cadenceActive` / `cadence2Active` de `FreeRideStats` (dato en los últimos 5 s).
 */
object RecordedCadence {

    fun of(c1Active: Boolean, c1Rpm: Float, c2Active: Boolean, c2Rpm: Float): Float? = when {
        c1Active && c1Rpm > 0f -> c1Rpm
        c2Active && c2Rpm > 0f -> c2Rpm
        else -> null
    }
}
