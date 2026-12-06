package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport
import com.tuapp.tabatatrainer.util.sport.RideSportMode

/**
 * Ajustes de Ruta Libre que pueden cambiar con la ruta en marcha (spec 012, R6; `plan.md` §4): Deporte, Vueltas y
 * Vuelta automática por distancia (RF-5.4, T-04b; no cuenta para [ActivityLapReconfig]).
 */
data class RideLiveSettings(
    val mode: RideSportMode,
    val criterion: LapCriterion,
    val sensitivity: GaitSensitivity,
    val footAutoLap: AutoLapDistance = AutoLapDistance.DEFAULT,
    val bikeAutoLap: AutoLapDistance = AutoLapDistance.DEFAULT
) {
    /** La vuelta automática que vale con [sport] */
    fun autoLapFor(sport: RideSport): AutoLapDistance = AutoLapDistance.forSport(sport, footAutoLap, bikeAutoLap)
}

/**
 * Decide si un cambio de ajustes en marcha cierra el tramo de actividad en curso y empieza un tracker nuevo
 * (spec 012, RF-6.1 a RF-6.3; `plan.md` §4). Kotlin puro.
 *
 * Se compara lo que **de verdad** se aplica en el deporte de antes y en el de ahora: el criterio resuelto (Auto →
 * Velocidad a pie, Pulso en bici, RF-5.2 bis; Pulso sin zonas = Apagado) y la sensibilidad (solo si hay vueltas).
 * Así, pasar de Auto a Pulso yendo en bici no corta nada, y cambiar la sensibilidad con las vueltas apagadas tampoco.
 */
object ActivityLapReconfig {

    /** El criterio que funciona de verdad con [sport]: resuelto, y Apagado si es Pulso sin zonas */
    fun effective(criterion: LapCriterion, sport: RideSport, hasZones: Boolean): LapCriterion {
        val applied = criterion.resolve(sport, hasZones)
        return if (applied == LapCriterion.PULSE && !hasZones) LapCriterion.OFF else applied
    }

    /**
     * true = cerrar el tramo en curso (si dura ≥ 5 s queda como vuelta) y empezar el tracker del deporte nuevo con los
     * ajustes nuevos (o ninguno, si queda Apagado).
     */
    fun restarts(
        oldSport: RideSport,
        old: RideLiveSettings,
        newSport: RideSport,
        new: RideLiveSettings,
        hasZones: Boolean
    ): Boolean {
        if (oldSport != newSport) return true
        val before = effective(old.criterion, oldSport, hasZones)
        val after = effective(new.criterion, newSport, hasZones)
        if (before != after) return true
        return after != LapCriterion.OFF && old.sensitivity != new.sensitivity
    }
}
