package com.tuapp.tabatatrainer.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Spec 019, P6: botón de la notificación. Nunca hay Parar (D1). */
enum class NotificationPauseAction { PAUSE, RESUME }

/** Lógica pura: Pausa grabando, Seguir en pausa, nada si no hay grabación en marcha */
fun notificationPauseAction(isRunning: Boolean, isPaused: Boolean): NotificationPauseAction? = when {
    !isRunning -> null
    isPaused -> NotificationPauseAction.RESUME
    else -> NotificationPauseAction.PAUSE
}

/**
 * Spec 019, plan §4: Pausa y Seguir desde la notificación de un servicio. El receptor vive mientras el servicio
 * (se registra en `onCreate` y se quita en `onDestroy`): la notificación manda un aviso interno de la app, no arranca
 * el servicio, así que una notificación vieja no puede revivir uno muerto.
 */
class NotificationPause(
    private val context: Context,
    private val tag: String,
    /** Distinto por servicio, para que la Pausa de uno no llegue al otro */
    private val prefix: String,
    private val onPause: () -> Unit,
    private val onResume: () -> Unit
) {
    private val pauseAction = "${context.packageName}.$prefix.PAUSE"
    private val resumeAction = "${context.packageName}.$prefix.RESUME"
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.action) {
                pauseAction -> {
                    Log.d(tag, "🔔 Pausa desde la notificación")
                    onPause()
                }
                resumeAction -> {
                    Log.d(tag, "🔔 Seguir desde la notificación")
                    onResume()
                }
            }
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(pauseAction)
            addAction(resumeAction)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
    }

    fun unregister() {
        if (!registered) return
        runCatching { context.unregisterReceiver(receiver) }
        registered = false
    }

    /** Añade el botón que toca según el estado (o ninguno) */
    fun addTo(builder: NotificationCompat.Builder, action: NotificationPauseAction?): NotificationCompat.Builder {
        when (action) {
            NotificationPauseAction.PAUSE ->
                builder.addAction(android.R.drawable.ic_media_pause, "Pausa", pending(pauseAction, 1))
            NotificationPauseAction.RESUME ->
                builder.addAction(android.R.drawable.ic_media_play, "Seguir", pending(resumeAction, 2))
            null -> Unit
        }
        return builder
    }

    private fun pending(action: String, requestCode: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(action).setPackage(context.packageName),   // solo llega a esta app
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
