package com.tuapp.tabatatrainer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 014, T-01: aviso antes de Iniciar sin Bluetooth ni pincho ANT+ (D1–D4) */
class RadioWarningTest {

    @Test
    fun warns_only_without_bluetooth_and_without_ant_stick() {
        assertTrue(RadioWarning.needsWarning(bluetoothOn = false, antStickPlugged = false))
        assertFalse(RadioWarning.needsWarning(bluetoothOn = true, antStickPlugged = false))
        assertFalse(RadioWarning.needsWarning(bluetoothOn = false, antStickPlugged = true))
        assertFalse(RadioWarning.needsWarning(bluetoothOn = true, antStickPlugged = true))
    }

    @Test
    fun ant_stick_is_recognised_by_its_usb_vendor() {
        assertTrue(RadioWarning.isAntStick(0x0FCF))
        assertFalse(RadioWarning.isAntStick(0x04E8))   // Samsung
    }

    @Test
    fun two_warnings_before_starting_without_sensors() {
        val afterFirst = RadioWarning.next(RadioWarningStep.FIRST, RadioWarningChoice.START_WITHOUT_SENSORS)
        assertEquals(RadioWarningOutcome(RadioWarningStep.SECOND, startNow = false, requestBluetooth = false), afterFirst)
        val afterSecond = RadioWarning.next(RadioWarningStep.SECOND, RadioWarningChoice.START_WITHOUT_SENSORS)
        assertEquals(RadioWarningOutcome(RadioWarningStep.NONE, startNow = true, requestBluetooth = false), afterSecond)
    }

    @Test
    fun enable_bluetooth_and_cancel_never_start_directly() {
        for (step in listOf(RadioWarningStep.FIRST, RadioWarningStep.SECOND)) {
            assertEquals(
                RadioWarningOutcome(RadioWarningStep.NONE, startNow = false, requestBluetooth = true),
                RadioWarning.next(step, RadioWarningChoice.ENABLE_BLUETOOTH)
            )
            assertEquals(
                RadioWarningOutcome(RadioWarningStep.NONE, startNow = false, requestBluetooth = false),
                RadioWarning.next(step, RadioWarningChoice.CANCEL)
            )
        }
    }

    // --- D7: aviso de GPS, solo en Ruta Libre ---

    @Test
    fun gps_warning_comes_first_and_only_when_gps_is_required() {
        val off = RadioWarningOutcome(RadioWarningStep.GPS, startNow = false, requestBluetooth = false)
        assertEquals(off, RadioWarning.onStartPressed(gpsRequired = true, locationOn = false, bluetoothOn = false, antStickPlugged = false))
        assertEquals(off, RadioWarning.onStartPressed(gpsRequired = true, locationOn = false, bluetoothOn = true, antStickPlugged = false))
        // Tabata: nunca el de GPS; solo el de sensores si falta
        assertEquals(
            RadioWarningStep.FIRST,
            RadioWarning.onStartPressed(gpsRequired = false, locationOn = false, bluetoothOn = false, antStickPlugged = false).step
        )
        // Todo listo: empieza
        assertEquals(
            RadioWarningOutcome(RadioWarningStep.NONE, startNow = true, requestBluetooth = false),
            RadioWarning.onStartPressed(gpsRequired = true, locationOn = true, bluetoothOn = true, antStickPlugged = false)
        )
    }

    @Test
    fun start_without_gps_goes_on_to_the_sensor_warning_or_starts() {
        assertEquals(
            RadioWarningOutcome(RadioWarningStep.FIRST, startNow = false, requestBluetooth = false),
            RadioWarning.next(RadioWarningStep.GPS, RadioWarningChoice.START_WITHOUT_GPS, bluetoothOn = false, antStickPlugged = false)
        )
        assertEquals(
            RadioWarningOutcome(RadioWarningStep.NONE, startNow = true, requestBluetooth = false),
            RadioWarning.next(RadioWarningStep.GPS, RadioWarningChoice.START_WITHOUT_GPS, bluetoothOn = false, antStickPlugged = true)
        )
    }

    @Test
    fun enable_gps_asks_the_system_and_does_not_start() {
        assertEquals(
            RadioWarningOutcome(RadioWarningStep.NONE, startNow = false, requestBluetooth = false, requestGps = true),
            RadioWarning.next(RadioWarningStep.GPS, RadioWarningChoice.ENABLE_GPS)
        )
        // Con el GPS ya activado, sigue con los sensores (D7)
        assertEquals(RadioWarningStep.FIRST, RadioWarning.afterGps(bluetoothOn = false, antStickPlugged = false).step)
        assertEquals(true, RadioWarning.afterGps(bluetoothOn = true, antStickPlugged = false).startNow)
    }
}
