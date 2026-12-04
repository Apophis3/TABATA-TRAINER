package com.tuapp.tabatatrainer.util.laps

/**
 * Criterio de «Vueltas por actividad» en bici (spec 011, RF-7.1): Apagado, Velocidad o Cadencia. Va aparte del de a
 * pie ([ActivityLapMode]); la sensibilidad (Suave / Normal / Nerviosa) se guarda aparte (T-09). Por defecto, Apagado.
 */
enum class BikeLapMode(val label: String, val classifier: GaitClassify?) {
    OFF("Apagado", null),
    SPEED("Velocidad", BikeClassifier::bySpeed),
    CADENCE("Cadencia", BikeClassifier::byCadence);

    /** Al tocar: Apagado → Velocidad → Cadencia → Apagado */
    fun next(): BikeLapMode = values()[(ordinal + 1) % values().size]

    companion object {
        val DEFAULT = OFF

        /** Valor guardado desconocido o ausente → Apagado */
        fun fromName(raw: String?): BikeLapMode = values().firstOrNull { it.name == raw } ?: DEFAULT
    }
}
