package com.tuapp.tabatatrainer.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Spec 021 (plan §3): vuelve a arrancar el podómetro al encender el móvil y al instalar una versión nueva de la app
 * (la instalación lo para). Solo si el interruptor «Contar pasos todo el día» está encendido.
 */
class PedometerBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> PedometerService.startIfAllowed(context, "móvil encendido")
            Intent.ACTION_MY_PACKAGE_REPLACED -> PedometerService.startIfAllowed(context, "versión nueva instalada")
        }
    }
}
