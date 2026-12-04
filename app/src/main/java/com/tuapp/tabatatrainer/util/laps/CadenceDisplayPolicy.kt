package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport

/** Qué enseña el hueco "Cadencia / Ritmo": cadencia del sensor o ritmo (spec 011, D19: nunca velocidad media) */
enum class CadenceSlotMode { CADENCE, PACE }

/** Lo que se pinta en el hueco "Cadencia / Ritmo" de la pantalla */
data class CadenceSlot(val mode: CadenceSlotMode, val label: String, val value: String, val unit: String)

/** Tarjeta de cadencia única (un cadenciómetro) o partida C1 | C2 (los dos) (spec 011, RF-3.6) */
enum class CadenceCardLayout { SPLIT, SINGLE_C1, SINGLE_C2 }

/**
 * Decide si el hueco muestra cadencia de sensor (bici, rpm) o ritmo (min/km), y si la tarjeta de cadencia va única
 * o partida. Lógica pura: el instante actual entra por parámetro.
 */
object CadenceDisplayPolicy {

    /** Sin datos del sensor durante este tiempo se considera que no está emitiendo */
    const val CADENCE_STALE_MS = 5_000L

    /** RF-3.6: pasar de única a partida exige que el segundo cadenciómetro siga emitiendo esto (como el pulso) */
    const val SINGLE_TO_SPLIT_HOLD_MS = 8_000L

    /** RF-3.6: cualquier otro cambio de tarjeta */
    const val DEFAULT_HOLD_MS = 2_000L

    /** La tarjeta al abrir la pantalla sin dato de ningún cadenciómetro (RF-3.6) */
    val INITIAL_LAYOUT = CadenceCardLayout.SINGLE_C1

    fun mode(
        paired: Boolean,
        lastSampleAtMs: Long?,
        nowMs: Long,
        staleMs: Long = CADENCE_STALE_MS
    ): CadenceSlotMode =
        if (paired && lastSampleAtMs != null && nowMs - lastSampleAtMs <= staleMs) {
            CadenceSlotMode.CADENCE
        } else {
            CadenceSlotMode.PACE
        }

    /**
     * Qué enseña el hueco según el deporte (spec 011, RF-3.1, RF-3.5, D19): o cadencia o ritmo, nunca «Vel. media».
     * - A pie: siempre ritmo, aunque un cadenciómetro emita.
     * - Bici: cadencia mientras haya algún cadenciómetro conectado (aunque no emita: «--»); sin ninguno conectado,
     *   ritmo, como a pie.
     */
    fun content(sport: RideSport, anyCadenceActive: Boolean, anyCadenceConnected: Boolean): CadenceSlotMode =
        when (sport) {
            RideSport.FOOT -> CadenceSlotMode.PACE
            RideSport.BIKE ->
                if (anyCadenceActive || anyCadenceConnected) CadenceSlotMode.CADENCE else CadenceSlotMode.PACE
        }

    fun slot(cadenceActive: Boolean, cadenceRpm: Float, paceSecPerKm: Int?): CadenceSlot =
        if (cadenceActive) {
            CadenceSlot(CadenceSlotMode.CADENCE, "Cadencia", "%.0f".format(cadenceRpm), "rpm")
        } else {
            CadenceSlot(CadenceSlotMode.PACE, "Ritmo", PaceCalculator.format(paceSecPerKm), "/km")
        }

    /**
     * Tarjeta deseada (RF-3.6), con la regla de `HeartRateCardPolicy`: un solo cadenciómetro emitiendo → única de
     * ese; los dos → partida; ninguno → la que hay ([current]).
     */
    fun desiredLayout(c1Active: Boolean, c2Active: Boolean, current: CadenceCardLayout): CadenceCardLayout = when {
        c1Active && c2Active -> CadenceCardLayout.SPLIT
        c1Active -> CadenceCardLayout.SINGLE_C1
        c2Active -> CadenceCardLayout.SINGLE_C2
        else -> current
    }

    /** Tiempo que [to] debe seguir siendo la deseada antes de sustituir a [from] (RF-3.6) */
    fun layoutHoldMs(from: CadenceCardLayout, to: CadenceCardLayout): Long = when {
        from == to -> 0L
        from != CadenceCardLayout.SPLIT && to == CadenceCardLayout.SPLIT -> SINGLE_TO_SPLIT_HOLD_MS
        else -> DEFAULT_HOLD_MS
    }
}
