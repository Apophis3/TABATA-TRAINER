package com.tuapp.tabatatrainer.util.elevation

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Spec 009, R5: desnivel positivo a partir de la presión del barómetro.
 *
 * 1. Media de las lecturas de cada segundo → altitud (RF-5.2).
 * 2. Media de las últimas [windowSeconds] altitudes, para quitar el ruido.
 * 3. Solo suman las subidas de [thresholdM] o más, medidas de valle a cima; una bajada de [thresholdM] o más
 *    cierra la subida.
 *
 * La altitud absoluta no es fiable (depende del tiempo que haga), pero aquí solo importan las diferencias.
 * Kotlin puro (sin Android). No es seguro entre hilos.
 */
class BaroAscent(
    private val windowSeconds: Int = WINDOW_SECONDS,
    private val thresholdM: Double = THRESHOLD_M
) {
    companion object {
        const val WINDOW_SECONDS = 10
        const val THRESHOLD_M = 3.0
        private const val SEA_LEVEL_HPA = 1013.25
        private const val MIN_HPA = 300.0
        private const val MAX_HPA = 1100.0

        fun altitudeOf(hPa: Double): Double = 44330.0 * (1.0 - (hPa / SEA_LEVEL_HPA).pow(1.0 / 5.255))
    }

    private enum class Trend { UNKNOWN, UP, DOWN }

    private var second: Long? = null
    private var sumHPa = 0.0
    private var count = 0

    private val window = ArrayDeque<Double>()
    private var lastClosedSecond: Long? = null

    private var trend = Trend.UNKNOWN
    private var started = false
    private var low = 0.0
    private var high = 0.0
    private var closedGainM = 0.0

    /** Ya hay al menos un segundo completo de lecturas. */
    var hasData = false
        private set

    /** Desnivel acumulado (m), con la subida en curso incluida. Nunca baja. */
    val gainM: Double get() = closedGainM + if (trend == Trend.UP) high - low else 0.0

    /** @param elapsedMs reloj monótono de la lectura */
    fun onPressure(elapsedMs: Long, hPa: Double) {
        if (hPa.isNaN() || hPa < MIN_HPA || hPa > MAX_HPA) return
        val s = elapsedMs / 1000
        val open = second
        if (open != null && s < open) return   // lectura atrasada
        if (open != null && s > open) closeSecond(open)
        second = s
        sumHPa += hPa
        count++
    }

    /** RF-5.3, pausa: la subida en curso queda sumada y al reanudar se empieza de cero. */
    fun interrupt() {
        closedGainM = gainM
        trend = Trend.UNKNOWN
        started = false
        window.clear()
        lastClosedSecond = null
        second = null
        sumHPa = 0.0
        count = 0
    }

    fun reset() {
        interrupt()
        closedGainM = 0.0
        hasData = false
    }

    private fun closeSecond(s: Long) {
        val altitude = altitudeOf(sumHPa / count)
        sumHPa = 0.0
        count = 0
        // Tras un hueco largo sin lecturas, la media no debe mezclar valores viejos
        lastClosedSecond?.let { if (s - it > windowSeconds) window.clear() }
        lastClosedSecond = s
        window.addLast(altitude)
        if (window.size > windowSeconds) window.removeFirst()
        hasData = true
        onSmoothed(window.sum() / window.size)
    }

    private fun onSmoothed(x: Double) {
        if (!started) {
            started = true
            low = x
            high = x
            return
        }
        when (trend) {
            Trend.UNKNOWN -> {
                low = min(low, x)
                high = max(high, x)
                if (x - low >= thresholdM) {
                    trend = Trend.UP
                    high = x
                } else if (high - x >= thresholdM) {
                    trend = Trend.DOWN
                    low = x
                }
            }
            Trend.UP -> {
                if (x > high) {
                    high = x
                } else if (high - x >= thresholdM) {
                    closedGainM += high - low
                    trend = Trend.DOWN
                    low = x
                }
            }
            Trend.DOWN -> {
                if (x < low) {
                    low = x
                } else if (x - low >= thresholdM) {
                    trend = Trend.UP
                    high = x
                }
            }
        }
    }
}
