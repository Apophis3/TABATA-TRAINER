package com.tuapp.tabatatrainer.util.finish

import com.tuapp.tabatatrainer.util.finish.HoldToFinish.Release
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 019, D1 / P1: mantener pulsado 2 s para terminar */
class HoldToFinishTest {

    @Test
    fun progress_fills_in_two_seconds() {
        assertEquals(0f, HoldToFinish.progress(1000, 1000), 0.0001f)
        assertEquals(0.5f, HoldToFinish.progress(1000, 2000), 0.0001f)
        assertEquals(1f, HoldToFinish.progress(1000, 3000), 0.0001f)
        assertEquals(1f, HoldToFinish.progress(1000, 9000), 0.0001f)   // no pasa de 1
        assertEquals(0f, HoldToFinish.progress(1000, 500), 0.0001f)    // reloj hacia atrás: 0
    }

    @Test
    fun complete_only_from_two_seconds() {
        assertFalse(HoldToFinish.isComplete(0, 1999))
        assertTrue(HoldToFinish.isComplete(0, 2000))
    }

    @Test
    fun short_touch_shows_hint_and_long_one_opens_sheet() {
        assertEquals(Release.SHOW_HINT, HoldToFinish.onRelease(0, 150))     // un toque sin querer
        assertEquals(Release.SHOW_HINT, HoldToFinish.onRelease(0, 1999))
        assertEquals(Release.OPEN_SHEET, HoldToFinish.onRelease(0, 2000))
        assertEquals(Release.OPEN_SHEET, HoldToFinish.onRelease(0, 5000))
    }
}
