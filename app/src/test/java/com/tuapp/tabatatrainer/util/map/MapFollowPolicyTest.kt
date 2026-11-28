package com.tuapp.tabatatrainer.util.map

import com.tuapp.tabatatrainer.util.map.MapFollowPolicy.Action
import com.tuapp.tabatatrainer.util.map.MapFollowPolicy.FOLLOW_ZOOM
import com.tuapp.tabatatrainer.util.map.MapFollowPolicy.USER_IDLE_MS
import org.junit.Assert.assertEquals
import org.junit.Test

class MapFollowPolicyTest {

    private val now = 100_000L

    private fun decide(
        isTracking: Boolean = true,
        hasLocation: Boolean = true,
        gesture: Boolean = false,
        lastTouch: Long? = null,
        zoom: Float = FOLLOW_ZOOM,
        userZoom: Float? = null
    ) = MapFollowPolicy.decide(isTracking, hasLocation, gesture, lastTouch, now, zoom, userZoom)

    @Test
    fun not_tracking_never_moves_camera() {
        assertEquals(Action.NONE, decide(isTracking = false))
        assertEquals(Action.NONE, decide(isTracking = false, zoom = 3f))
    }

    @Test
    fun without_location_does_nothing() {
        assertEquals(Action.NONE, decide(hasLocation = false))
    }

    @Test
    fun never_touched_at_street_zoom_only_centers() {
        assertEquals(Action.CENTER, decide(zoom = 16f))
        assertEquals(Action.CENTER, decide(zoom = 16.05f))
    }

    @Test
    fun never_touched_world_zoom_is_restored_to_street_zoom() {
        // Regresión de la captura 1: cámara a escala mundial durante la actividad
        assertEquals(Action.CENTER_AND_ZOOM, decide(zoom = 3f))
        assertEquals(FOLLOW_ZOOM, MapFollowPolicy.targetZoom(null))
    }

    @Test
    fun active_gesture_is_never_interrupted() {
        assertEquals(Action.NONE, decide(gesture = true))
        assertEquals(Action.NONE, decide(gesture = true, zoom = 3f))
    }

    @Test
    fun no_follow_during_idle_window_after_touch() {
        assertEquals(Action.NONE, decide(lastTouch = now, userZoom = 18f, zoom = 18f))
        assertEquals(Action.NONE, decide(lastTouch = now - USER_IDLE_MS + 1, userZoom = 18f, zoom = 18f))
    }

    @Test
    fun follow_resumes_after_idle_window_keeping_user_zoom() {
        assertEquals(Action.CENTER, decide(lastTouch = now - USER_IDLE_MS, userZoom = 18f, zoom = 18f))
    }

    @Test
    fun deliberate_wide_user_zoom_is_kept() {
        // El usuario se alejó a propósito: no se le fuerza el zoom de calle
        assertEquals(Action.CENTER, decide(lastTouch = now - USER_IDLE_MS, userZoom = 5f, zoom = 5f))
        assertEquals(5f, MapFollowPolicy.targetZoom(5f))
    }

    @Test
    fun zoom_drift_not_made_by_user_restores_user_zoom() {
        // Eligió 18 y la cámara acabó en 3 sin gesto suyo (mapa recreado, etc.) → vuelve a 18
        assertEquals(Action.CENTER_AND_ZOOM, decide(lastTouch = now - USER_IDLE_MS, userZoom = 18f, zoom = 3f))
        assertEquals(18f, MapFollowPolicy.targetZoom(18f))
    }

    // --- Spec 009, R2: «Ver todo» ---

    @Test
    fun overview_blocks_following_even_after_idle_window() {
        assertEquals(Action.NONE, MapFollowPolicy.decide(true, true, false, null, now, 3f, null, isOverview = true))
        assertEquals(Action.NONE,
            MapFollowPolicy.decide(true, true, false, now - USER_IDLE_MS * 10, now, 12f, 18f, isOverview = true))
    }

    @Test
    fun leaving_overview_follows_again_with_user_zoom() {
        assertEquals(Action.CENTER_AND_ZOOM,
            MapFollowPolicy.decide(true, true, false, null, now, 12f, 18f, isOverview = false))
    }

    @Test
    fun overview_zoom_is_not_recorded_as_user_zoom() {
        assertEquals(false, MapFollowPolicy.shouldRecordUserZoom(isOverview = true))
        assertEquals(true, MapFollowPolicy.shouldRecordUserZoom(isOverview = false))
    }

    @Test
    fun overview_needs_two_distinct_points() {
        assertEquals(false, MapFollowPolicy.canShowOverview(emptyList()))
        assertEquals(false, MapFollowPolicy.canShowOverview(listOf(28.0 to -16.0)))
        assertEquals(false, MapFollowPolicy.canShowOverview(listOf(28.0 to -16.0, 28.0 to -16.0)))
        assertEquals(true, MapFollowPolicy.canShowOverview(listOf(28.0 to -16.0, 28.0001 to -16.0)))
    }

    // --- Spec 009, R7: cambiar de ventana desde el Mapa ---

    @Test
    fun swipe_left_goes_to_next_page_and_right_to_previous() {
        assertEquals(2, MapFollowPolicy.swipeTarget(currentPage = 1, pageCount = 4, dragPx = -200f, thresholdPx = 100f))
        assertEquals(0, MapFollowPolicy.swipeTarget(currentPage = 1, pageCount = 4, dragPx = 200f, thresholdPx = 100f))
    }

    @Test
    fun short_swipe_does_not_change_page() {
        assertEquals(null, MapFollowPolicy.swipeTarget(1, 4, -99f, 100f))
        assertEquals(null, MapFollowPolicy.swipeTarget(1, 4, 99f, 100f))
        assertEquals(null, MapFollowPolicy.swipeTarget(1, 4, 0f, 100f))
    }

    @Test
    fun hold_time_counts_down_and_never_reaches_zero() {
        assertEquals(MapFollowPolicy.HOLD_TO_PAN_MS, MapFollowPolicy.holdRemainingMs(0))
        assertEquals(MapFollowPolicy.HOLD_TO_PAN_MS - 120, MapFollowPolicy.holdRemainingMs(120))
        assertEquals(1L, MapFollowPolicy.holdRemainingMs(MapFollowPolicy.HOLD_TO_PAN_MS))
        assertEquals(1L, MapFollowPolicy.holdRemainingMs(5_000))
    }

    @Test
    fun moving_the_finger_early_is_a_swipe_not_a_hold() {
        assertEquals(false, MapFollowPolicy.breaksHold(0f, 24f))
        assertEquals(false, MapFollowPolicy.breaksHold(24f, 24f))
        assertEquals(true, MapFollowPolicy.breaksHold(24.1f, 24f))
    }

    @Test
    fun swipe_never_leaves_the_page_range() {
        assertEquals(null, MapFollowPolicy.swipeTarget(0, 4, 200f, 100f))
        assertEquals(null, MapFollowPolicy.swipeTarget(3, 4, -200f, 100f))
    }
}
