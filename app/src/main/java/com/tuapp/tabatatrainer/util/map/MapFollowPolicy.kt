package com.tuapp.tabatatrainer.util.map

import kotlin.math.abs

/**
 * R9 (spec 006): decide qué hace la cámara del mapa en vivo con cada fix GPS.
 *
 * - RF-9.1: mientras el usuario toca el mapa y durante [USER_IDLE_MS] después, no se sigue.
 * - RF-9.2: pasado ese tiempo se sigue con el zoom que eligió el usuario.
 * - RF-9.3: si la cámara está en otro zoom que no eligió el usuario (p. ej. escala mundial),
 *   se restaura su zoom elegido o, si nunca eligió, [FOLLOW_ZOOM].
 */
object MapFollowPolicy {

    const val USER_IDLE_MS = 10_000L
    const val FOLLOW_ZOOM = 16f
    const val ZOOM_TOLERANCE = 0.1f

    /** RF-7.1 (spec 009): tiempo con el dedo quieto para «coger» el mapa y poder desplazarlo. */
    const val HOLD_TO_PAN_MS = 300L

    enum class Action { NONE, CENTER, CENTER_AND_ZOOM }

    /** Zoom al que debe seguir la cámara: el elegido por el usuario o el de calle. */
    fun targetZoom(userZoom: Float?): Float = userZoom ?: FOLLOW_ZOOM

    /**
     * @param lastUserInteractionMs instante (reloj monótono) del último gesto del usuario; null = nunca.
     * @param isUserGestureActive el usuario está moviendo el mapa ahora mismo.
     * @param userZoom último zoom en que el usuario dejó el mapa; null = nunca lo tocó.
     * @param isOverview el usuario pulsó «Ver todo» (spec 009, R2): no se sigue.
     */
    fun decide(
        isTracking: Boolean,
        hasLocation: Boolean,
        isUserGestureActive: Boolean,
        lastUserInteractionMs: Long?,
        nowMs: Long,
        currentZoom: Float,
        userZoom: Float?,
        isOverview: Boolean = false
    ): Action {
        // R2 (spec 009): en «Ver todo» la cámara no sigue la posición hasta que se sale del modo
        if (isOverview) return Action.NONE
        if (!isTracking || !hasLocation || isUserGestureActive) return Action.NONE
        if (lastUserInteractionMs != null && nowMs - lastUserInteractionMs < USER_IDLE_MS) return Action.NONE
        return if (abs(currentZoom - targetZoom(userZoom)) > ZOOM_TOLERANCE) Action.CENTER_AND_ZOOM else Action.CENTER
    }

    /** RF-2.3: el zoom de «Ver todo» no cuenta como zoom elegido por el usuario. */
    fun shouldRecordUserZoom(isOverview: Boolean): Boolean = !isOverview

    /**
     * RF-7.2 (spec 009): ventana a la que lleva deslizar el dedo [dragPx] px en horizontal, o null si es corto o no hay
     * ventana a ese lado. Hacia la izquierda (negativo) = siguiente, igual que al deslizar entre ventanas.
     */
    fun swipeTarget(currentPage: Int, pageCount: Int, dragPx: Float, thresholdPx: Float): Int? {
        if (abs(dragPx) < thresholdPx) return null
        val target = if (dragPx < 0) currentPage + 1 else currentPage - 1
        return target.takeIf { it in 0 until pageCount }
    }

    /** RF-7.1: ms que faltan para «coger» el mapa, con el dedo puesto desde hace [pressedMs]. Mínimo 1. */
    fun holdRemainingMs(pressedMs: Long): Long = (HOLD_TO_PAN_MS - pressedMs).coerceAtLeast(1L)

    /** RF-7.2: el dedo se ha ido [movedPx] antes de tiempo → es un deslizamiento, ya no se puede coger el mapa. */
    fun breaksHold(movedPx: Float, touchSlopPx: Float): Boolean = movedPx > touchSlopPx

    /** RF-2.4: «Ver todo» necesita al menos 2 puntos distintos para encuadrar algo. */
    fun canShowOverview(points: List<Pair<Double, Double>>): Boolean {
        val first = points.firstOrNull() ?: return false
        return points.any { it.first != first.first || it.second != first.second }
    }
}
