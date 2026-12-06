package com.tuapp.tabatatrainer.util.laps

/** Cruce de una vuelta automática: [km] es el kilómetro total donde cae (1, 2, 3… o 2, 4…) y [timeSeconds] el instante interpolado */
data class AutoLapCrossing(val km: Int, val timeSeconds: Double) {
    val distanceMeters: Float get() = km * AutoLapTracker.LAP_METERS
}

/**
 * Detecta los cruces de cada vuelta automática sobre la distancia total acumulada.
 *
 * - Cada [intervalKm] km (1 por defecto; spec 012, RF-5.4: 1, 2 o 5; null = apagada). La primera vuelta se cuenta
 *   desde el inicio y cada una desde el final de la anterior, así que todos los cruces caen en km enteros.
 * - El instante del cruce se interpola entre la muestra anterior y la actual, así que el tiempo de la vuelta no
 *   depende de cuándo llegó el fix GPS.
 * - Si una muestra salta varias marcas (hueco de GPS), devuelve todos los cruces intermedios.
 * - Aquí solo existen cruces completos; el tramo final a medias lo cierra [LapBook.addAutoPartial] al parar.
 * - Sin reloj propio: el tiempo entra por parámetro (testeable con JUnit puro). Un solo hilo: el del GPS.
 */
class AutoLapTracker(intervalKm: Int? = DEFAULT_INTERVAL_KM) {

    companion object {
        const val LAP_METERS = 1000f
        const val DEFAULT_INTERVAL_KM = 1
    }

    /** Intervalo en vigor (km); null = apagada. Se lee también desde otros hilos (al Detener) */
    @Volatile
    var intervalKm: Int? = checked(intervalKm)
        private set

    private var lastDistance = 0f
    private var lastTime = 0.0
    /** Km donde acabó la última vuelta automática (0 = ninguna: se cuenta desde el inicio) */
    var lastLapKm = 0
        private set
    /** Km de la siguiente marca (solo cuenta con [intervalKm] encendido) */
    var nextKm = intervalKm ?: 0
        private set

    fun reset(intervalKm: Int? = this.intervalKm) {
        this.intervalKm = checked(intervalKm)
        lastDistance = 0f
        lastTime = 0.0
        lastLapKm = 0
        nextKm = intervalKm ?: 0
    }

    /**
     * Spec 012, RF-5.4: cambia el intervalo en marcha. La siguiente vuelta se cuenta desde el final de la última (o
     * desde el inicio); si esa marca ya quedó atrás, la primera marca por delante, sin crear vueltas de golpe.
     */
    fun setInterval(intervalKm: Int?) {
        this.intervalKm = checked(intervalKm)
        val step = intervalKm ?: return
        nextKm = lastLapKm + step
        while (nextKm * LAP_METERS <= lastDistance) nextKm += step
    }

    /** @return los cruces ocurridos entre la muestra anterior y ésta (vacío casi siempre) */
    fun onSample(timeSeconds: Double, distanceMeters: Float): List<AutoLapCrossing> {
        if (distanceMeters <= lastDistance) {
            // Sin avance (parado, ruido): solo se adelanta el reloj para interpolar bien después
            if (timeSeconds > lastTime) lastTime = timeSeconds
            return emptyList()
        }

        val crossings = mutableListOf<AutoLapCrossing>()
        val step = intervalKm
        if (step != null) {
            while (nextKm * LAP_METERS <= distanceMeters) {
                val target = nextKm * LAP_METERS
                val fraction = (target - lastDistance) / (distanceMeters - lastDistance)
                val crossTime = lastTime + (timeSeconds - lastTime).coerceAtLeast(0.0) * fraction
                crossings += AutoLapCrossing(nextKm, crossTime)
                lastLapKm = nextKm
                nextKm += step
            }
        }

        // Apagada también sigue la distancia y el tiempo: al encenderla se interpola bien
        lastDistance = distanceMeters
        if (timeSeconds > lastTime) lastTime = timeSeconds
        return crossings
    }

    private fun checked(km: Int?): Int? {
        require(km == null || km > 0) { "Intervalo de vuelta automática no válido: $km" }
        return km
    }
}
