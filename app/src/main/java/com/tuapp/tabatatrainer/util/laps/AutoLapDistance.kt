package com.tuapp.tabatatrainer.util.laps

import com.tuapp.tabatatrainer.util.sport.RideSport

/**
 * Ajuste «Vuelta automática por distancia» (spec 012, RF-5.4): uno para a pie y otro para bici. [km] = null es
 * Apagada (ni vueltas automáticas ni aviso del km). Kotlin puro: lo guarda `ActivityLapSettings`.
 */
enum class AutoLapDistance(val km: Int?, val label: String) {
    OFF(null, "Apagada"),
    KM_1(1, "1 km"),
    KM_2(2, "2 km"),
    KM_5(5, "5 km");

    companion object {
        /** Lo de siempre: una vuelta cada km */
        val DEFAULT = KM_1

        /** Valor guardado → ajuste; ausente o desconocido → null */
        fun fromName(raw: String?): AutoLapDistance? = values().firstOrNull { it.name == raw }

        /** El ajuste que vale con el deporte en curso */
        fun forSport(sport: RideSport, foot: AutoLapDistance, bike: AutoLapDistance): AutoLapDistance =
            if (sport == RideSport.BIKE) bike else foot
    }
}
