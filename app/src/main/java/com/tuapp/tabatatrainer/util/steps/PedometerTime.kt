package com.tuapp.tabatatrainer.util.steps

/**
 * Spec 021 (plan §3): hora del reloj de una lectura del sensor de pasos. Kotlin puro.
 *
 * `SensorEvent.timestamp` va en nanosegundos desde que se encendió el móvil (como `elapsedRealtimeNanos`). Con los
 * lotes de 60 s, cada lectura llega tarde: su hora real = ahora − (tiempo desde el encendido ahora − el de la lectura).
 * Si sale en el futuro o de hace más de [MAX_AGE_MS] (algún fabricante usa otro reloj), se toma la hora actual.
 */
object PedometerTime {
    const val MAX_AGE_MS = 86_400_000L

    fun eventWallTime(eventTimestampNs: Long, nowWallMs: Long, nowElapsedNs: Long): Long {
        val ageMs = (nowElapsedNs - eventTimestampNs) / 1_000_000L
        return if (ageMs < 0L || ageMs > MAX_AGE_MS) nowWallMs else nowWallMs - ageMs
    }
}
