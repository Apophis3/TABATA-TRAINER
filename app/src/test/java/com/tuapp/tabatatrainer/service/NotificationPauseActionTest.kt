package com.tuapp.tabatatrainer.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 019, P6 y D1: la notificación ofrece Pausa grabando, Seguir en pausa y nada sin grabación; nunca Parar */
class NotificationPauseActionTest {

    @Test
    fun recording_offersPause() {
        assertEquals(NotificationPauseAction.PAUSE, notificationPauseAction(isRunning = true, isPaused = false))
    }

    @Test
    fun paused_offersResume() {
        assertEquals(NotificationPauseAction.RESUME, notificationPauseAction(isRunning = true, isPaused = true))
    }

    @Test
    fun notRecording_offersNothing() {
        assertNull(notificationPauseAction(isRunning = false, isPaused = false))
        assertNull(notificationPauseAction(isRunning = false, isPaused = true))
    }
}
