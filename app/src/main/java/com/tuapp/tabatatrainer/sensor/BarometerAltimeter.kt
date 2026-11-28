package com.tuapp.tabatatrainer.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager as AndroidSensorManager
import com.tuapp.tabatatrainer.util.elevation.BaroAscent
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec 009, R5: desnivel de la ruta con el barómetro del móvil (Sensor.TYPE_PRESSURE).
 * Independiente del registro bruto, que tiene su propia escucha.
 */
@Singleton
class BarometerAltimeter @Inject constructor(
    @ApplicationContext context: Context
) : SensorEventListener {

    private companion object {
        const val SAMPLING_PERIOD_US = 200_000
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as AndroidSensorManager
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE)

    // Las lecturas llegan por el hilo principal y el servicio consulta desde otro: todo con este cerrojo
    private val lock = Any()
    private val ascent = BaroAscent()
    private var listening = false
    private var paused = false

    /** Empieza de cero. @return false si el móvil no tiene barómetro (o no deja escucharlo) */
    fun start(): Boolean {
        if (sensor == null) return false
        synchronized(lock) {
            ascent.reset()
            paused = false
            if (!listening) listening = sensorManager.registerListener(this, sensor, SAMPLING_PERIOD_US)
            Timber.d("⛰️ Barómetro iniciado: $listening")
            return listening
        }
    }

    /** RF-5.3: lo que cambie la presión durante la pausa no cuenta */
    fun pause() {
        synchronized(lock) {
            paused = true
            ascent.interrupt()
        }
    }

    fun resume() {
        synchronized(lock) { paused = false }
    }

    /** Deja de escuchar; el desnivel acumulado se conserva hasta el siguiente [start] */
    fun stop() {
        synchronized(lock) {
            if (listening) {
                sensorManager.unregisterListener(this)
                listening = false
            }
        }
    }

    /** Desnivel positivo acumulado (m), o null si aún no hay lecturas */
    fun gainM(): Float? = synchronized(lock) { if (ascent.hasData) ascent.gainM.toFloat() else null }

    override fun onSensorChanged(event: SensorEvent) {
        synchronized(lock) {
            if (listening && !paused) ascent.onPressure(event.timestamp / 1_000_000, event.values[0].toDouble())
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
