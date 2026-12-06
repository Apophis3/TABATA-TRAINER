package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport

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

        /**
         * Spec 012, RF-5.2: un solo criterio para a pie y bici. null = Apagado.
         * A pie: Velocidad → solo GPS; Cadencia → pasos (con la velocidad si no hay podómetro).
         * Bici: Velocidad → rodando / parado; Cadencia → intervalo / recuperación / parado.
         */
        fun of(sport: RideSport, criterion: LapCriterion, sensitivity: GaitSensitivity): ActivityLapSetup? {
            val classifier: GaitClassify = when (criterion) {
                LapCriterion.OFF -> return null
                LapCriterion.SPEED -> if (sport == RideSport.FOOT) GaitClassifier::bySpeedOnly else BikeClassifier::bySpeed
                LapCriterion.CADENCE -> if (sport == RideSport.FOOT) GaitClassifier::classify else BikeClassifier::byCadence
            }
            return ActivityLapSetup(
                sport, sensitivity, classifier,
                needsGps = criterion == LapCriterion.SPEED,
                label = "${sport.label} · ${criterion.label} · ${GaitCardFormatter.label(sensitivity)}"
            )
        }
    }
}

/**
 * Pastilla «Vueltas» de Ruta Libre (spec 012, RF-5.2): el criterio, en verde si no es Apagado. Kotlin puro.
 * La sensibilidad no cabe en la pastilla: se ve en la ventana.
 */
object ActivityLapChip {

    fun value(criterion: LapCriterion): String = criterion.label

    fun isOn(criterion: LapCriterion): Boolean = criterion != LapCriterion.OFF

    /** Qué hace el criterio a pie y en bici (ventana y Ajustes) */
    fun help(criterion: LapCriterion): String = when (criterion) {
        LapCriterion.OFF -> "Sin vueltas por actividad."
        LapCriterion.SPEED -> "Solo GPS. A pie: correr, andar y parado. En bici: rodando y parado."
        LapCriterion.CADENCE -> "A pie: por los pasos. En bici: intervalo, recuperación y parado (cadenciómetro)."
    }

    const val TITLE = "Vueltas por actividad"
    const val CRITERION = "Criterio"
    const val SENSITIVITY = "Sensibilidad"
    const val AUTO_NOTE = "En Auto, el mismo criterio a pie y en bici: al cambiar de deporte empieza vuelta nueva."
}
