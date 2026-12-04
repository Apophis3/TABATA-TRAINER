package com.tuapp.tabatatrainer.util.sport

/**
 * Con qué deporte se pinta la página 1 de Ruta Libre (spec 011, RF-3.8, D20; `plan.md` §5 quater). Kotlin puro.
 *
 * Con la ruta en marcha o en pausa, el de la ruta. Sin ruta en marcha («PREPARADO», al abrir la pantalla o tras
 * Detener), el de la siguiente ruta según la pastilla «Deporte»: la página 1 no se queda con la disposición de bici de
 * la ruta terminada. Las páginas 3 y 4 no usan esto: siguen con el deporte de la ruta terminada.
 */
object MetricsPageLayout {

    fun sport(isRunning: Boolean, rideSport: RideSport, nextMode: RideSportMode): RideSport =
        if (isRunning) rideSport else nextMode.startSport

    /** Franja «Pasos · Pasos/min · Zancada»: a pie siempre, también con 0 pasos (RF-3.5); en bici, no (RF-3.4) */
    fun showsStepsStrip(pageSport: RideSport): Boolean = pageSport.showsSteps

    /**
     * ¿La franja enseña los pasos de la ruta? Solo si la ruta es a pie: tras una ruta en bici, «PREPARADO» la saca con
     * 0 pasos y «--», sin los pasos que contó el podómetro pedaleando (RF-3.8, RF-6.1).
     */
    fun showsRideSteps(rideSport: RideSport): Boolean = rideSport.showsSteps
}
