package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Qué vueltas por actividad lleva la ruta con su deporte actual (spec 011, RF-7.1, RF-9.3, RF-9.4; `plan.md` §8 bis).
 * Kotlin puro: el servicio crea el [ActivityLapTracker] con [sensitivity] y [classifier].
 *
 * [needsGps] = por Velocidad: no se le manda nada hasta el primer punto GPS de la ruta (RF-9.4, D17).
 */
data class ActivityLapSetup(
    val sport: RideSport,
    val sensitivity: GaitSensitivity,
    val classifier: GaitClassify,
    val needsGps: Boolean,
    val label: String
) {
    fun newTracker(): ActivityLapTracker = ActivityLapTracker(sensitivity, classifier)

    /** Dónde empieza la primera vuelta de un tracker nuevo: segundo, metros y hora de reloj */
    data class Anchor(val sec: Int, val meters: Float, val wallMs: Long)

    companion object {
        /**
         * RF-9.3 (D17): la primera vuelta de un tracker nuevo empieza donde acabó la última vuelta de actividad ya
         * creada (sin huecos ni solapes) o, si no hay ninguna, en 0 (plan 010 §5.10).
         */
        fun anchorOf(laps: List<LapRecord>, rideStartWallMs: Long): Anchor =
            laps.lastOrNull { it.type == LapType.ACTIVITY }
                ?.let { Anchor(it.endSeconds, it.endMeters, it.endWallMs) }
                ?: Anchor(0, 0f, rideStartWallMs)

        /** null = apagadas para ese deporte */
        fun of(
            sport: RideSport,
            footMode: ActivityLapMode,
            bikeMode: BikeLapMode,
            bikeSensitivity: GaitSensitivity
        ): ActivityLapSetup? = when (sport) {
            RideSport.FOOT -> footMode.sensitivity?.let {
                ActivityLapSetup(sport, it, GaitClassifier::classify, needsGps = false, label = "A pie · ${footMode.label}")
            }
            RideSport.BIKE -> bikeMode.classifier?.let {
                ActivityLapSetup(
                    sport, bikeSensitivity, it,
                    needsGps = bikeMode == BikeLapMode.SPEED,
                    label = "Bici · ${bikeMode.label} · ${GaitCardFormatter.label(bikeSensitivity)}"
                )
            }
        }
    }
}

/**
 * Pastilla «Vueltas» de Ruta Libre (spec 011, RF-7.5, D16): texto y color según el deporte elegido. Kotlin puro.
 */
object ActivityLapChip {

    /** A pie: el de a pie; Bici: el criterio; Auto: cuáles están encendidas */
    fun value(sportMode: RideSportMode, footMode: ActivityLapMode, bikeMode: BikeLapMode): String {
        val foot = footMode != ActivityLapMode.OFF
        val bike = bikeMode != BikeLapMode.OFF
        return when (sportMode) {
            RideSportMode.FOOT -> footMode.label
            RideSportMode.BIKE -> bikeMode.label
            RideSportMode.AUTO -> when {
                foot && bike -> "Pie y bici"
                foot -> "Solo a pie"
                bike -> "Solo bici"
                else -> OFF_LABEL
            }
        }
    }

    /** En verde si hay alguna encendida para el deporte elegido */
    fun isOn(sportMode: RideSportMode, footMode: ActivityLapMode, bikeMode: BikeLapMode): Boolean {
        val foot = footMode != ActivityLapMode.OFF
        val bike = bikeMode != BikeLapMode.OFF
        return when (sportMode) {
            RideSportMode.FOOT -> foot
            RideSportMode.BIKE -> bike
            RideSportMode.AUTO -> foot || bike
        }
    }

    /** Qué secciones enseña la ventana: a pie con A pie y Auto; en bici con Bici y Auto */
    fun showsFoot(sportMode: RideSportMode): Boolean = sportMode != RideSportMode.BIKE
    fun showsBike(sportMode: RideSportMode): Boolean = sportMode != RideSportMode.FOOT

    const val TITLE = "Vueltas por actividad"
    const val FOOT_SECTION = "A pie"
    const val BIKE_SECTION = "En bici"
    const val BIKE_CRITERION = "Criterio"
    const val BIKE_SENSITIVITY = "Sensibilidad"
    const val AUTO_NOTE = "En Auto, las de bici empiezan al pasar a Bici."
    private const val OFF_LABEL = "Apagado"
}
