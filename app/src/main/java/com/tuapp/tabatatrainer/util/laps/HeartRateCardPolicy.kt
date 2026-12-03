package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.sensor.HeartRateHub
import com.tuapp.tabatatrainer.sensor.SlotStatus

/** Cómo se pinta la tarjeta de pulso de la página 1 de Ruta (spec 007, R7.1) */
enum class HeartRateCardLayout { SPLIT, SINGLE_HR1, SINGLE_HR2 }

/**
 * Tarjeta de pulso de Ruta (spec 007, R7.1, plan §9). Sin Android.
 * - Un solo hueco con señal reciente → tarjeta única de ese hueco; los dos → partida HR1 | HR2.
 * - Ninguno → se queda como estaba: una caída corta de la única banda no cambia la tarjeta.
 * - Un cambio solo se aplica si se mantiene [holdMs]: pasar de única a partida exige más que [STALE_MS] para que
 *   un dato suelto de la banda quitada (al reconectarse sola) no parta la tarjeta un momento.
 */
object HeartRateCardPolicy {

    /** Lo que tarda una señal en dejar de ser reciente (`HeartRateHub.STALE_MS`) */
    const val STALE_MS = HeartRateHub.STALE_MS
    const val SINGLE_TO_SPLIT_HOLD_MS = 8_000L
    const val DEFAULT_HOLD_MS = 2_000L

    fun desired(hr1Fresh: Boolean, hr2Fresh: Boolean, current: HeartRateCardLayout): HeartRateCardLayout = when {
        hr1Fresh && hr2Fresh -> HeartRateCardLayout.SPLIT
        hr1Fresh -> HeartRateCardLayout.SINGLE_HR1
        hr2Fresh -> HeartRateCardLayout.SINGLE_HR2
        else -> current
    }

    /**
     * Spec 007, R7.3: el detalle de la sesión enseña HR2 solo si hubo segunda persona, es decir, algún pulso de HR2
     * mayor que 0 en las lecturas ([hr2Readings]) o en las medias guardadas de la sesión ([avgHr2], [maxHr2]).
     */
    fun hasHr2(hr2Readings: List<Int?>, avgHr2: Int?, maxHr2: Int?): Boolean =
        hr2Readings.any { it != null && it > 0 } || (avgHr2 ?: 0) > 0 || (maxHr2 ?: 0) > 0

    /**
     * Spec 011, RF-3.7 (D14): la casilla HR2 de la vuelta en curso (página 3) solo sale si el hueco HR2 tiene un
     * pulsómetro asignado. El asignador solo da hueco a un aparato guardado o aceptado en el aviso de aparato nuevo y
     * lo conserva aunque deje de emitir, así que basta con mirar si el hueco tiene aparato.
     */
    fun showsHr2LapCell(hr2Slot: SlotStatus?): Boolean = hr2Slot?.deviceKey != null

    /** Tiempo que [to] debe seguir siendo la deseada antes de sustituir a [from] */
    fun holdMs(from: HeartRateCardLayout, to: HeartRateCardLayout): Long = when {
        from == to -> 0L
        from != HeartRateCardLayout.SPLIT && to == HeartRateCardLayout.SPLIT -> SINGLE_TO_SPLIT_HOLD_MS
        else -> DEFAULT_HOLD_MS
    }
}
