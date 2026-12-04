package com.tuapp.tabatatrainer.util.laps

/**
 * Clasificadores de un segundo en bici (spec 011, R7; `plan.md` §7). Sin estado: lo anterior entra por parámetro,
 * igual que [GaitClassifier]. Los dos encajan en [GaitClassify] para [GaitSegmenter] y [ActivityLapTracker].
 *
 * Umbrales de partida (D6, RF-7.4): comprobados con `specs/011-bike-mode/herramientas/bike_port.py` sobre las salidas
 * del 2026-12-03; se revisan en la T-10 con salidas anotadas. Cambiarlos también en el port.
 */
object BikeClassifier {
    /** RF-7.2: Rodando desde aquí */
    const val RIDE_MIN_SPEED_KMH = 5f
    /** RF-7.2 / RF-7.3: por debajo, sin cadencia, Parado */
    const val STOP_MAX_SPEED_KMH = 3f
    /** RF-7.3: Intervalo desde aquí */
    const val INTERVAL_MIN_RPM = 75f
    /** RF-7.3: Recuperación hasta aquí (con cadencia > 0) */
    const val RECOVERY_MAX_RPM = 70f

    /**
     * RF-7.2, por velocidad: **Rodando** si ≥ 5 km/h; **Parado** si < 3 km/h y sin cadencia > 0. Lo demás (entre 3 y
     * 5 km/h, o por debajo de 3 pedaleando) se mantiene; sin clase anterior, Rodando (lo prudente: no crea paradas).
     */
    fun bySpeed(sample: GaitSample, previous: GaitKind?): GaitKind {
        val speed = sample.speedKmh
        return when {
            speed >= RIDE_MIN_SPEED_KMH -> GaitKind.RIDE
            speed < STOP_MAX_SPEED_KMH && !sample.pedaling -> GaitKind.STOPPED
            else -> previous ?: GaitKind.RIDE
        }
    }

    /**
     * RF-7.3, por cadencia: **Intervalo** si ≥ 75 rpm; **Recuperación** si entre 1 y 70 rpm, o sin cadencia rodando a
     * ≥ 3 km/h; **Parado** si sin cadencia y < 3 km/h (sin GPS la velocidad es 0: spinning sin pedalear). Entre 70 y
     * 75 rpm se mantiene el Intervalo; si no venía de un Intervalo (Recuperación, Parado o nada), Recuperación: se
     * está pedaleando, así que no puede seguir parado.
     */
    fun byCadence(sample: GaitSample, previous: GaitKind?): GaitKind {
        val rpm = sample.bikeCadence?.takeIf { it > 0f }
        return when {
            rpm == null -> if (sample.speedKmh >= STOP_MAX_SPEED_KMH) GaitKind.RECOVERY else GaitKind.STOPPED
            rpm >= INTERVAL_MIN_RPM -> GaitKind.INTERVAL
            rpm <= RECOVERY_MAX_RPM -> GaitKind.RECOVERY
            previous == GaitKind.INTERVAL -> GaitKind.INTERVAL
            else -> GaitKind.RECOVERY
        }
    }

    private val GaitSample.pedaling: Boolean get() = (bikeCadence ?: 0f) > 0f
}
