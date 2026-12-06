package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Qué vueltas por actividad lleva la ruta con su deporte actual (spec 011, RF-7.1, RF-9.3, RF-9.4; `plan.md` §8 bis).
 * Kotlin puro: el servicio crea el [ActivityLapTracker] con [sensitivity] y [classifier].
 *
 * [needsGps] = por Velocidad: no se le manda nada hasta el primer punto GPS de la ruta (RF-9.4, D17).
 * [needsHr] = por Zonas (spec 013, RF-2.2): no se le manda nada hasta el primer pulso de la ruta.
 */
data class ActivityLapSetup(
    val sport: RideSport,
    val sensitivity: GaitSensitivity,
    val classifier: GaitClassify,
    val needsGps: Boolean,
    val label: String,
    val needsHr: Boolean = false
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

        /**
         * null = apagadas para ese deporte. Con Zonas y sin FC de R3+ ([hrZones] null), apagadas (spec 013, RF-3.3).
         */
        fun of(
            sport: RideSport,
            footMode: ActivityLapMode,
            bikeMode: BikeLapMode,
            bikeSensitivity: GaitSensitivity,
            footCriterion: FootLapCriterion = FootLapCriterion.GAIT,
            hrZones: HrZones? = null
        ): ActivityLapSetup? = when (sport) {
            RideSport.FOOT -> footMode.sensitivity?.let { sensitivity ->
                if (footCriterion == FootLapCriterion.ZONES) hrZones?.let { zones ->
                    ActivityLapSetup(
                        sport, sensitivity, HrZoneClassifier(zones), needsGps = false,
                        label = "A pie · Zonas · ${footMode.label} (R3+ ${zones.r3PlusHr})", needsHr = true
                    )
                }
                else ActivityLapSetup(sport, sensitivity, GaitClassifier::classify, needsGps = false, label = "A pie · ${footMode.label}")
            }
            RideSport.BIKE -> if (bikeMode == BikeLapMode.ZONES) hrZones?.let { zones ->
                ActivityLapSetup(
                    sport, bikeSensitivity, HrZoneClassifier(zones), needsGps = false,
                    label = "Bici · Zonas · ${GaitCardFormatter.label(bikeSensitivity)} (R3+ ${zones.r3PlusHr})",
                    needsHr = true
                )
            } else bikeMode.classifier?.let {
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

    /**
     * A pie: el de a pie (con Zonas, «Zonas»); Bici: el criterio; Auto: cuáles están encendidas, o «Zonas» si las dos
     * van por zonas (spec 013, RF-3.2)
     */
    fun value(
        sportMode: RideSportMode,
        footMode: ActivityLapMode,
        bikeMode: BikeLapMode,
        footCriterion: FootLapCriterion = FootLapCriterion.GAIT
    ): String {
        val foot = footMode != ActivityLapMode.OFF
        val bike = bikeMode != BikeLapMode.OFF
        val footZones = foot && footCriterion == FootLapCriterion.ZONES
        return when (sportMode) {
            RideSportMode.FOOT -> if (footZones) ZONES_LABEL else footMode.label
            RideSportMode.BIKE -> bikeMode.label
            RideSportMode.AUTO -> when {
                footZones && bikeMode == BikeLapMode.ZONES -> ZONES_LABEL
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
    // Spec 013 (RF-1.1, RF-1.3, RF-3.3)
    const val FOOT_CRITERION = "Criterio"
    const val FOOT_SENSITIVITY = "Sensibilidad"
    const val HR_SECTION = "Pulso (para Zonas)"
    const val R3_PLUS_FIELD = "FC de R3+ (VO2máx)"
    const val R3_PLUS_HELP = "El pulso en tu VO2máx; por ejemplo, el de tu prueba de esfuerzo."
    const val ZONES_NEED_HR = "Para usar Zonas, escribe tu FC de R3+."
    private const val ZONES_LABEL = "Zonas"
    private const val OFF_LABEL = "Apagado"
}
