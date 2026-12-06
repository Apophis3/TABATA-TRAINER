package com.tuapp.tabatatrainer.util.sport

/**
 * Decide el deporte de la ruta en marcha (spec 011, R1; `plan.md` §1). Kotlin puro, sin Android.
 *
 * - [RideSportMode.FOOT] / [RideSportMode.BIKE]: el deporte es fijo desde el principio; la cadencia no lo cambia
 *   (RF-1.5).
 * - [RideSportMode.AUTO]: empieza A pie. [onSecond] se llama una vez por tic de 1 s con la ruta en marcha (en pausa no
 *   hay tic, así que no cuenta). Con cadencia de bici > 0 en al menos [MIN_ACTIVE_SEC] de los últimos [WINDOW_SEC]
 *   segundos pasa a Bici (RF-1.3) y ya no vuelve a A pie hasta Detener (RF-1.4).
 *
 * - Spec 012, RF-6.3 ([setMode]): el ajuste cambia con la ruta en marcha. A pie / Bici → ese deporte desde ya, fijo;
 *   Auto → sigue con el deporte actual y vuelve a detectar desde cero.
 *
 * No es seguro entre hilos: el servicio lo usa desde su tic de 1 s.
 */
class RideSportDetector(initialMode: RideSportMode) {

    /** Ajuste «Deporte» en vigor */
    var mode: RideSportMode = initialMode
        private set

    /** Deporte actual de la ruta */
    var sport: RideSport = initialMode.startSport
        private set

    /**
     * Spec 012, RF-6.3: cambio del ajuste en marcha. A pie / Bici fijan el deporte; Auto lo deja como está y empieza
     * una ventana nueva. No marca [switchedThisSecond] (ese es solo el paso automático de Auto a Bici).
     * @return true si cambia el deporte de la ruta
     */
    fun setMode(newMode: RideSportMode): Boolean {
        val before = sport
        mode = newMode
        switchedThisSecond = false
        window.clear()
        activeInWindow = 0
        if (newMode != RideSportMode.AUTO) sport = newMode.startSport
        return sport != before
    }

    /** true solo tras el [onSecond] en el que Auto pasa a Bici (para RF-9.3 en la fase B) */
    var switchedThisSecond: Boolean = false
        private set

    /** Últimos [WINDOW_SEC] segundos: ¿hubo cadencia > 0? (solo en Auto mientras va A pie) */
    private val window = ArrayDeque<Boolean>(WINDOW_SEC)
    private var activeInWindow = 0

    /**
     * Un segundo de ruta en marcha. [bikeCadenceRpm] = cadencia del cadenciómetro (C1 o C2) si emite; null o 0 si no
     * se pedalea o no llega dato. Devuelve el deporte tras este segundo.
     */
    fun onSecond(bikeCadenceRpm: Float?): RideSport {
        switchedThisSecond = false
        if (mode != RideSportMode.AUTO || sport == RideSport.BIKE) return sport

        val active = bikeCadenceRpm != null && bikeCadenceRpm > 0f
        window.addLast(active)
        if (active) activeInWindow++
        if (window.size > WINDOW_SEC && window.removeFirst()) activeInWindow--

        if (activeInWindow >= MIN_ACTIVE_SEC) {
            sport = RideSport.BIKE
            switchedThisSecond = true
            window.clear()
            activeInWindow = 0
        }
        return sport
    }

    companion object {
        /** Ventana de Auto (RF-1.3) */
        const val WINDOW_SEC = 10

        /** Segundos con cadencia > 0 dentro de la ventana para pasar a Bici (RF-1.3) */
        const val MIN_ACTIVE_SEC = 3
    }
}
