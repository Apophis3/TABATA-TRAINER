package com.tuapp.tabatatrainer

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.tuapp.tabatatrainer.data.local.SessionTrash
import com.tuapp.tabatatrainer.rawlog.AppVisibilityTracker
import com.tuapp.tabatatrainer.widget.DailyStepsWidget
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class TabataApp : Application() {

    /** Primer/segundo plano para el registro en bruto (spec 008). Solo cuenta actividades visibles. */
    @Inject lateinit var appVisibilityTracker: AppVisibilityTracker

    /** Spec 019, D4: papelera de 30 días */
    @Inject lateinit var sessionTrash: SessionTrash

    /** Tareas de fondo de la app (viven con el proceso) */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Logs de Timber solo en compilaciones de depuración
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Timber.plant(Timber.DebugTree())
        }
        registerActivityLifecycleCallbacks(appVisibilityTracker)
        // Spec 019, D4 / plan §2: al abrir la app se borran de verdad las que llevan más de 30 días en la papelera
        appScope.launch {
            runCatching { sessionTrash.purgeExpired() }
                .onFailure { Log.e("SessionTrash", "🧹 Purga de la papelera fallida", it) }
        }
        // Spec 020, plan §4: al abrir la app se pone al día el widget de pasos
        DailyStepsWidget.refresh(this)
    }
}
