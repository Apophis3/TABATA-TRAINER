package com.tuapp.tabatatrainer.data.steps

import android.content.Context
import com.tuapp.tabatatrainer.util.steps.DailySteps
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec 020, plan §3: SharedPreferences `daily_steps`. Meta del día y la última cifra del móvil leída (con su día),
 * para que el widget la use si en segundo plano no puede leer Health Connect.
 */
@Singleton
class DailyStepsSettings @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _goal = MutableStateFlow(prefs.getInt(KEY_GOAL, DailySteps.DEFAULT_GOAL))
    val goal: StateFlow<Int> = _goal.asStateFlow()

    /** Guarda la meta si es válida (1.000–100.000) */
    fun setGoal(goal: Int): Boolean {
        if (!DailySteps.isValidGoal(goal)) return false
        prefs.edit().putInt(KEY_GOAL, goal).apply()
        _goal.value = goal
        return true
    }

    /** Última cifra del móvil leída el día que empieza en [dayStartMs], o null si es de otro día */
    fun cachedPhoneSteps(dayStartMs: Long): Long? =
        if (prefs.getLong(KEY_PHONE_DAY, -1L) == dayStartMs) prefs.getLong(KEY_PHONE_STEPS, 0L) else null

    fun savePhoneSteps(dayStartMs: Long, steps: Long) {
        prefs.edit().putLong(KEY_PHONE_DAY, dayStartMs).putLong(KEY_PHONE_STEPS, steps).apply()
    }

    private companion object {
        const val PREFS = "daily_steps"
        const val KEY_GOAL = "goal"
        const val KEY_PHONE_DAY = "phone_day_start"
        const val KEY_PHONE_STEPS = "phone_steps"
    }
}
