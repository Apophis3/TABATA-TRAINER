package com.tuapp.tabatatrainer.util.sport

/**
 * Decide el deporte de la ruta en marcha (spec 011, R1; `plan.md` §1). Kotlin puro, sin Android.
 *
 * - [RideSportMode.FOOT] / [RideSportMode.BIKE]: el deporte es fijo desde el principio; la cadencia no lo cambia
 *   (RF-1.5; spec 012, RF-7.4).
 * - [RideSportMode.AUTO]: empieza A pie. [onSecond] se llama una vez por tic de 1 s con la ruta en marcha (en pausa no
 *   hay tic, así que no cuenta). Con cadencia de bici > 0 en al menos [MIN_ACTIVE_SEC] de los últimos [WINDOW_SEC]
 *   segundos pasa a Bici (RF-1.3).
 * - Spec 012, R7 (Auto «abierto», T-05): en Bici, si en los últimos [BACK_WINDOW_SEC] s no hubo cadencia de bici y hubo
 *   pasos/min > 0 en al menos [BACK_MIN_STEP_SEC] de ellos, vuelve a A pie (RF-7.2). Parado sin pasos (semáforo) sigue
 *   en Bici. Desde A pie puede volver a Bici con la regla de siempre (RF-7.3). W y P salen del port con las rutas
 *   reales (`specs/012-settings/herramientas/auto_back_port.py`).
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
     * una ventana nueva. No marca [switchedThisSecond] (ese es solo el paso automático de Auto).
     * @return true si cambia el deporte de la ruta
     */
    fun setMode(newMode: RideSportMode): Boolean {
        val before = sport
        mode = newMode
        switchedThisSecond = false
        clearWindows()
        if (newMode != RideSportMode.AUTO) sport = newMode.startSport
        return sport != before
    }

    /**
     * true solo tras el [onSecond] en el que Auto cambia de deporte solo: a Bici (011 RF-9.3) o, desde la spec 012
     * (RF-7.2), de vuelta a A pie. El deporte nuevo está en [sport].
     */
    var switchedThisSecond: Boolean = false
        private set

    /** Últimos [WINDOW_SEC] segundos: ¿hubo cadencia > 0? (solo en Auto mientras va A pie) */
    private val window = ArrayDeque<Boolean>(WINDOW_SEC)
    private var activeInWindow = 0

    /** Últimos [BACK_WINDOW_SEC] segundos en Bici: [PEDAL] y [STEPS] por segundo (solo en Auto mientras va en Bici) */
    private val backWindow = ArrayDeque<Int>(BACK_WINDOW_SEC)
    private var pedalInBack = 0
    private var stepsInBack = 0

    /**
     * Un segundo de ruta en marcha. [bikeCadenceRpm] = cadencia del cadenciómetro (C1 o C2) si emite; null o 0 si no
     * se pedalea o no llega dato. [stepsPerMin] = pasos/min del podómetro (media de 10 s); null o 0 sin pasos.
     * Devuelve el deporte tras este segundo.
     */
    fun onSecond(bikeCadenceRpm: Float?, stepsPerMin: Int? = null): RideSport {
        switchedThisSecond = false
        if (mode != RideSportMode.AUTO) return sport
        val pedalling = bikeCadenceRpm != null && bikeCadenceRpm > 0f
        if (sport == RideSport.FOOT) onFootSecond(pedalling) else onBikeSecond(pedalling, stepsPerMin)
        return sport
    }

    /** RF-1.3: A pie → Bici */
    private fun onFootSecond(pedalling: Boolean) {
        window.addLast(pedalling)
        if (pedalling) activeInWindow++
        if (window.size > WINDOW_SEC && window.removeFirst()) activeInWindow--
        if (activeInWindow >= MIN_ACTIVE_SEC) switchTo(RideSport.BIKE)
    }

    /** Spec 012, RF-7.2: Bici → A pie */
    private fun onBikeSecond(pedalling: Boolean, stepsPerMin: Int?) {
        val walking = stepsPerMin != null && stepsPerMin > 0
        val bits = (if (pedalling) PEDAL else 0) or (if (walking) STEPS else 0)
        backWindow.addLast(bits)
        if (pedalling) pedalInBack++
        if (walking) stepsInBack++
        if (backWindow.size > BACK_WINDOW_SEC) {
            val old = backWindow.removeFirst()
            if ((old and PEDAL) != 0) pedalInBack--
            if ((old and STEPS) != 0) stepsInBack--
        }
        if (backWindow.size == BACK_WINDOW_SEC && pedalInBack == 0 && stepsInBack >= BACK_MIN_STEP_SEC) {
            switchTo(RideSport.FOOT)
        }
    }

    private fun switchTo(newSport: RideSport) {
        sport = newSport
        switchedThisSecond = true
        clearWindows()
    }

    private fun clearWindows() {
        window.clear()
        activeInWindow = 0
        backWindow.clear()
        pedalInBack = 0
        stepsInBack = 0
    }

    companion object {
        /** Ventana de Auto (RF-1.3) */
        const val WINDOW_SEC = 10

        /** Segundos con cadencia > 0 dentro de la ventana para pasar a Bici (RF-1.3) */
        const val MIN_ACTIVE_SEC = 3

        /** Spec 012, RF-7.2: ventana W (s) para volver de Bici a A pie (port de la T-05) */
        const val BACK_WINDOW_SEC = 30

        /** Spec 012, RF-7.2: segundos P con pasos/min > 0 dentro de la ventana, sin cadencia de bici (port de la T-05) */
        const val BACK_MIN_STEP_SEC = 20

        private const val PEDAL = 1
        private const val STEPS = 2
    }
}
