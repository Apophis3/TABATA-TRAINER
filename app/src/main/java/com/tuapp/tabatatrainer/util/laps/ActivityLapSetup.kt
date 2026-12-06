package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport

/**
 * Qué vueltas por actividad lleva la ruta con su deporte actual (spec 011, RF-7.1, RF-9.3, RF-9.4; `plan.md` §8 bis).
 * Kotlin puro: el servicio crea el [ActivityLapTracker] con [sensitivity] y [classifier].
 *
 * [needsGps] = por Velocidad: no se le manda nada hasta el primer punto GPS de la ruta (RF-9.4, D17).
 * [needsHr] = por Pulso (spec 013, RF-2.2): no se le manda nada hasta el primer pulso de la ruta.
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
         * Spec 012, RF-5.2: un solo criterio para a pie y bici. null = Apagado.
         * A pie: Velocidad → solo GPS; Cadencia → pasos (con la velocidad si no hay podómetro).
         * Bici: Velocidad → rodando / parado; Cadencia → intervalo / recuperación / parado.
         * Pulso, a pie y en bici: zonas R0–R4 con [zones] (spec 013); sin zonas (Perfil sin FC máx ni fecha de
         * nacimiento), null.
         * Auto (RF-5.2 bis): a pie Velocidad, en bici Pulso (sin zonas, Velocidad); la etiqueta dice «Auto: Pulso».
         */
        fun of(
            sport: RideSport,
            criterion: LapCriterion,
            sensitivity: GaitSensitivity,
            zones: PulseZones? = null
        ): ActivityLapSetup? {
            val applied = criterion.resolve(sport, zones != null)
            val name = if (criterion == LapCriterion.AUTO) "${criterion.label}: ${applied.label}" else applied.label
            val classifier: GaitClassify = when (applied) {
                LapCriterion.OFF, LapCriterion.AUTO -> return null   // AUTO no sale de resolve
                LapCriterion.PULSE -> return zones?.let {
                    ActivityLapSetup(
                        sport, sensitivity, HrZoneClassifier(it), needsGps = false,
                        label = "${sport.label} · $name · ${GaitCardFormatter.label(sensitivity)} " +
                            "(FC ref. ${it.refHr})",
                        needsHr = true
                    )
                }
                LapCriterion.SPEED -> if (sport == RideSport.FOOT) GaitClassifier::bySpeedOnly else BikeClassifier::bySpeed
                LapCriterion.CADENCE -> if (sport == RideSport.FOOT) GaitClassifier::classify else BikeClassifier::byCadence
            }
            return ActivityLapSetup(
                sport, sensitivity, classifier,
                needsGps = applied == LapCriterion.SPEED,
                label = "${sport.label} · $name · ${GaitCardFormatter.label(sensitivity)}"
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
        LapCriterion.AUTO -> "A pie, por Velocidad (GPS). En bici, por Pulso (zonas R0–R4; sin FC máx ni fecha de " +
            "nacimiento en el Perfil, por Velocidad)."
        LapCriterion.OFF -> "Sin vueltas por actividad."
        LapCriterion.SPEED -> "Solo GPS. A pie: correr, andar y parado. En bici: rodando y parado."
        LapCriterion.CADENCE -> "A pie: por los pasos. En bici: intervalo, recuperación y parado (cadenciómetro)."
        LapCriterion.PULSE -> "Por zonas de pulso R0–R4 (HR1 o HR2), a pie y en bici. Avisa con 1 a 6 vibraciones."
    }

    /** Pulso sin zonas: falta la FC máx o la fecha de nacimiento en el Perfil (spec 013, RF-3.3) */
    const val PULSE_NEEDS_PROFILE = "Para usar Pulso, pon tu FC máx o tu fecha de nacimiento en Ajustes → Perfil."

    const val TITLE = "Vueltas por actividad"
    const val CRITERION = "Criterio"
    const val SENSITIVITY = "Sensibilidad"
    const val AUTO_NOTE = "Deporte Auto: al pasar a bici empieza vuelta nueva (con el criterio Auto, de Velocidad a Pulso)."
}
