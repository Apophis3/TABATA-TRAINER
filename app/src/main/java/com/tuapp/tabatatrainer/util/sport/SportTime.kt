package com.tuapp.tabatatrainer.util.sport

/**
 * Segundos de ruta en marcha por deporte (spec 012, D5 / RF-6.5; `plan.md` §4). El deporte que se guarda en
 * `workout_sessions.sport` es el de más tiempo. Kotlin puro. El servicio suma desde su tic de 1 s y lo lee al Detener
 * desde otro hilo: los métodos van sincronizados.
 */
class SportTime {

    private val seconds = IntArray(RideSport.values().size)

    @Synchronized
    fun add(sport: RideSport) {
        seconds[sport.ordinal]++
    }

    @Synchronized
    fun secondsOf(sport: RideSport): Int = seconds[sport.ordinal]

    /** El de más segundos; sin segundos o con empate, [current] (el de la ruta al Detener) */
    @Synchronized
    fun mostTime(current: RideSport): RideSport {
        val best = seconds.maxOrNull() ?: 0
        if (best == 0 || seconds.count { it == best } > 1) return current
        return RideSport.values()[seconds.indexOf(best)]
    }

    @Synchronized
    fun reset() {
        seconds.fill(0)
    }
}
