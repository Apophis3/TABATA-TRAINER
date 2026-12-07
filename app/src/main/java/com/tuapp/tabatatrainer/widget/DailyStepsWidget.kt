package com.tuapp.tabatatrainer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import android.widget.RemoteViews
import com.tuapp.tabatatrainer.MainActivity
import com.tuapp.tabatatrainer.R
import com.tuapp.tabatatrainer.data.steps.DailyStepsRepository
import com.tuapp.tabatatrainer.data.steps.DailyStepsSnapshot
import com.tuapp.tabatatrainer.util.steps.DailySteps
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Spec 020, plan §4: widget «Pasos del día» (móvil + bici), con el aspecto del de pasos de Samsung Health:
 * anillo verde de la meta, la cifra en el centro y debajo el reparto 👣 móvil · 🚴 bici. Toque = abre la app.
 */
class DailyStepsWidget : AppWidgetProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun dailyStepsRepository(): DailyStepsRepository
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                val repo = EntryPointAccessors.fromApplication(app, Deps::class.java).dailyStepsRepository()
                val views = render(app, repo.today())
                appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
            } catch (e: Exception) {
                Log.e(TAG, "👣 Widget: no se pudo actualizar", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "DailySteps"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private const val RING_PX = 300
        private const val RING_STROKE_PX = 26f
        private const val COLOR_TRACK = 0xFF3A3B3E.toInt()
        private const val COLOR_PROGRESS = 0xFF3FC060.toInt()

        /** Pide actualizar los widgets que haya puestos (no hace nada si no hay ninguno) */
        fun refresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, DailyStepsWidget::class.java))
                if (ids.isEmpty()) return
                context.sendBroadcast(
                    Intent(context, DailyStepsWidget::class.java)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                )
            }.onFailure { Log.w(TAG, "👣 Widget: refresh fallido: ${it.message}") }
        }

        /** Cuántos widgets hay puestos en la pantalla de inicio */
        fun placedCount(context: Context): Int = runCatching {
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, DailyStepsWidget::class.java)).size
        }.getOrDefault(0)

        /**
         * Plan §5: pide al lanzador poner el widget en la pantalla de inicio (el usuario lo confirma en su diálogo).
         * Devuelve false si el lanzador no lo admite.
         */
        fun requestPin(context: Context): Boolean = runCatching {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            manager.requestPinAppWidget(ComponentName(context, DailyStepsWidget::class.java), null, null)
        }.getOrDefault(false)

        fun render(context: Context, snapshot: DailyStepsSnapshot): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_steps)
            views.setImageViewBitmap(R.id.widget_ring, ringBitmap(snapshot.progress))
            views.setTextViewText(R.id.widget_total, DailySteps.format(snapshot.total))
            views.setTextViewText(R.id.widget_goal, "de ${DailySteps.format(snapshot.goal.toLong())}")
            val phone = snapshot.phoneSteps?.let { DailySteps.format(it) } ?: "—"
            views.setTextViewText(R.id.widget_detail, "👣 $phone · 🚴 ${DailySteps.format(snapshot.bikeSteps)}")

            // Igual que tocar el icono: si la app ya está abierta (p. ej. grabando), la trae al frente sin reiniciarla
            val open = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            return views
        }

        private fun ringBitmap(progress: Float): Bitmap {
            val bitmap = Bitmap.createBitmap(RING_PX, RING_PX, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val half = RING_STROKE_PX / 2f
            val oval = RectF(half, half, RING_PX - half, RING_PX - half)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = RING_STROKE_PX
                strokeCap = Paint.Cap.ROUND
            }
            paint.color = COLOR_TRACK
            canvas.drawArc(oval, 0f, 360f, false, paint)
            if (progress > 0f) {
                paint.color = COLOR_PROGRESS
                canvas.drawArc(oval, -90f, 360f * progress.coerceIn(0f, 1f), false, paint)
            }
            return bitmap
        }
    }
}
