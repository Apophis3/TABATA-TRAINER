package com.tuapp.tabatatrainer.util

/** Paso del aviso antes de Iniciar (spec 014, D3 y D7) */
enum class RadioWarningStep { NONE, GPS, FIRST, SECOND }

/** Lo que elige el usuario en un aviso (spec 014, D3 y D7) */
enum class RadioWarningChoice { ENABLE_GPS, START_WITHOUT_GPS, ENABLE_BLUETOOTH, START_WITHOUT_SENSORS, CANCEL }

/** Qué hacer tras una elección: el paso siguiente, si la sesión empieza ya y qué hay que pedir al sistema */
data class RadioWarningOutcome(
    val step: RadioWarningStep,
    val startNow: Boolean,
    val requestBluetooth: Boolean,
    val requestGps: Boolean = false
)

/**
 * Aviso antes de Iniciar sin Bluetooth ni pincho ANT+ (spec 014) y, en Ruta Libre, sin GPS (D7). Kotlin puro: la
 * pantalla lee la ubicación, el Bluetooth y los USB y pinta lo que sale de aquí.
 */
object RadioWarning {

    /** D2: fabricante USB de los pinchos ANT+ (Dynastream / Garmin) */
    const val ANT_USB_VENDOR_ID = 0x0FCF

    /** D1: solo sin ninguna vía para los sensores */
    fun needsWarning(bluetoothOn: Boolean, antStickPlugged: Boolean): Boolean = !bluetoothOn && !antStickPlugged

    fun isAntStick(usbVendorId: Int): Boolean = usbVendorId == ANT_USB_VENDOR_ID

    /** D7: el GPS solo se pide en Ruta Libre ([gpsRequired]) y con la ubicación apagada */
    fun needsGpsWarning(gpsRequired: Boolean, locationOn: Boolean): Boolean = gpsRequired && !locationOn

    /** Al pulsar Iniciar (RF-1.1, RF-2.1): primero el GPS, luego los sensores; sin nada que avisar, empieza */
    fun onStartPressed(
        gpsRequired: Boolean,
        locationOn: Boolean,
        bluetoothOn: Boolean,
        antStickPlugged: Boolean
    ): RadioWarningOutcome =
        if (needsGpsWarning(gpsRequired, locationOn)) {
            RadioWarningOutcome(RadioWarningStep.GPS, startNow = false, requestBluetooth = false)
        } else {
            afterGps(bluetoothOn, antStickPlugged)
        }

    /** D7: con el GPS resuelto (activado o «Iniciar sin GPS») toca el aviso de sensores, si hace falta */
    fun afterGps(bluetoothOn: Boolean, antStickPlugged: Boolean): RadioWarningOutcome =
        if (needsWarning(bluetoothOn, antStickPlugged)) {
            RadioWarningOutcome(RadioWarningStep.FIRST, startNow = false, requestBluetooth = false)
        } else {
            RadioWarningOutcome(RadioWarningStep.NONE, startNow = true, requestBluetooth = false)
        }

    /**
     * D3 / D4 / D7: del aviso 1 al 2 con «Iniciar sin sensores»; del 2, empieza. «Activar Bluetooth» / «Activar GPS»
     * cierran y lo piden. «Iniciar sin GPS» pasa a los sensores, por eso necesita [bluetoothOn] y [antStickPlugged].
     */
    fun next(
        step: RadioWarningStep,
        choice: RadioWarningChoice,
        bluetoothOn: Boolean = false,
        antStickPlugged: Boolean = false
    ): RadioWarningOutcome = when (choice) {
        RadioWarningChoice.CANCEL -> RadioWarningOutcome(RadioWarningStep.NONE, startNow = false, requestBluetooth = false)
        RadioWarningChoice.ENABLE_BLUETOOTH -> RadioWarningOutcome(RadioWarningStep.NONE, startNow = false, requestBluetooth = true)
        RadioWarningChoice.ENABLE_GPS ->
            RadioWarningOutcome(RadioWarningStep.NONE, startNow = false, requestBluetooth = false, requestGps = true)
        RadioWarningChoice.START_WITHOUT_GPS -> afterGps(bluetoothOn, antStickPlugged)
        RadioWarningChoice.START_WITHOUT_SENSORS -> when (step) {
            RadioWarningStep.FIRST -> RadioWarningOutcome(RadioWarningStep.SECOND, startNow = false, requestBluetooth = false)
            else -> RadioWarningOutcome(RadioWarningStep.NONE, startNow = true, requestBluetooth = false)
        }
    }

    // RF-1.2
    const val FIRST_TITLE = "Sin Bluetooth ni ANT+"   // pedido por el usuario (2026-12-04)
    const val FIRST_TEXT =
        "No vas a tener pulso ni cadencia (ni vueltas por zonas). Enciende el Bluetooth o enchufa el pincho."
    const val SECOND_TITLE = "¿Iniciar sin sensores?"
    const val SECOND_TEXT = "Esta sesión se grabará sin pulso ni cadencia."
    const val ENABLE_BLUETOOTH = "Activar Bluetooth"
    const val START_WITHOUT_SENSORS = "Iniciar sin sensores"
    const val START_ANYWAY = "Iniciar igualmente"
    const val CANCEL = "Cancelar"

    // RF-2.2
    const val GPS_TITLE = "Sin GPS"
    const val GPS_TEXT =
        "Sin ubicación no hay distancia, velocidad, mapa ni vueltas por kilómetro. Activa el GPS antes de salir."
    const val ENABLE_GPS = "Activar GPS"
    const val START_WITHOUT_GPS = "Iniciar sin GPS"
}
