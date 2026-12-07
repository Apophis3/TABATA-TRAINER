package com.tuapp.tabatatrainer.data.steps

import android.content.Context
import com.tuapp.tabatatrainer.util.steps.StepMinuteAccumulator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec 021 (plan §3): interruptor «Contar pasos todo el día» (P3, encendido de serie) y la última lectura del
 * contador del móvil, para seguir contando tras un cierre del proceso. SharedPreferences `pedometer`.
 */
@Singleton
class PedometerSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    /** Al apagarlo se borra la base: al volver a encenderlo no se suman los pasos dados mientras tanto (P2) */
    fun setEnabled(on: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, on).apply()
        _enabled.value = on
        if (!on) clearBase()
    }

    fun loadBase(): StepMinuteAccumulator.Base? {
        if (!prefs.contains(KEY_COUNTER)) return null
        return StepMinuteAccumulator.Base(prefs.getLong(KEY_COUNTER, 0L), prefs.getInt(KEY_BOOT, 0))
    }

    /** No guarda nada con el interruptor apagado (el servicio puede escribir al pararse) */
    fun saveBase(base: StepMinuteAccumulator.Base) {
        if (!prefs.getBoolean(KEY_ENABLED, true)) return
        prefs.edit().putLong(KEY_COUNTER, base.counter).putInt(KEY_BOOT, base.bootCount).apply()
    }

    fun clearBase() {
        prefs.edit().remove(KEY_COUNTER).remove(KEY_BOOT).apply()
    }

    companion object {
        private const val PREFS = "pedometer"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_COUNTER = "base_counter"
        private const val KEY_BOOT = "base_boot_count"

        /** Para el arranque al encender el móvil (sin Hilt) */
        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)
    }
}
