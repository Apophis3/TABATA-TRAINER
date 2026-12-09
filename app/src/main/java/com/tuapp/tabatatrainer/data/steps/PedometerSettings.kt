package com.tuapp.tabatatrainer.data.steps

import android.content.Context
import com.tuapp.tabatatrainer.util.steps.CrankRevolutionCounter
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
 * Spec 023 (P7): interruptor «Contar la bici sin abrir sesión» y la base del contador de vueltas de cada cadenciómetro.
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

    // ------------------------------------------------------------------------
    // Spec 023: bici sin sesión
    // ------------------------------------------------------------------------

    private val _bikeEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIKE, true))
    /** Interruptor «Contar la bici sin abrir sesión» (P7, encendido de serie) */
    val bikeEnabled: StateFlow<Boolean> = _bikeEnabled.asStateFlow()

    /** Al apagarlo se olvidan las bases: al volver a encenderlo no se suman las vueltas dadas mientras tanto */
    fun setBikeEnabled(on: Boolean) {
        prefs.edit().putBoolean(KEY_BIKE, on).apply()
        _bikeEnabled.value = on
        if (!on) clearBikeBases()
    }

    /** Última lectura del contador de vueltas de un cadenciómetro ([bleId] = "BLE:<dirección>"), para P3 */
    fun loadBikeBase(bleId: String): CrankRevolutionCounter.Base? {
        val key = KEY_BIKE_BASE + bleId
        if (!prefs.contains(key + REVS)) return null
        return CrankRevolutionCounter.Base(prefs.getInt(key + REVS, 0), prefs.getLong(key + AT, 0L))
    }

    /** No guarda nada con el interruptor apagado (la escucha puede escribir al pararse) */
    fun saveBikeBases(bases: Map<String, CrankRevolutionCounter.Base?>) {
        if (!prefs.getBoolean(KEY_BIKE, true)) return
        val edit = prefs.edit()
        for ((bleId, base) in bases) {
            val key = KEY_BIKE_BASE + bleId
            if (base == null) edit.remove(key + REVS).remove(key + AT)
            else edit.putInt(key + REVS, base.revolutions).putLong(key + AT, base.atMs)
        }
        edit.apply()
    }

    fun clearBikeBases() {
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith(KEY_BIKE_BASE) }.forEach { edit.remove(it) }
        edit.apply()
    }

    companion object {
        private const val PREFS = "pedometer"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_COUNTER = "base_counter"
        private const val KEY_BOOT = "base_boot_count"
        private const val KEY_BIKE = "bike_enabled"
        private const val KEY_BIKE_BASE = "bike_base_"
        private const val REVS = "_revs"
        private const val AT = "_at"

        /** Para el arranque al encender el móvil (sin Hilt) */
        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

        fun isBikeEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_BIKE, true)
    }
}
