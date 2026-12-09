package com.tuapp.tabatatrainer.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tuapp.tabatatrainer.MainActivity
import com.tuapp.tabatatrainer.R
import com.tuapp.tabatatrainer.data.local.StepMinuteDao
import com.tuapp.tabatatrainer.data.steps.DailyStepsRepository
import com.tuapp.tabatatrainer.data.steps.PedometerSettings
import com.tuapp.tabatatrainer.sensor.IdleCadenceListener
import com.tuapp.tabatatrainer.util.steps.DailySteps
import com.tuapp.tabatatrainer.util.steps.PedometerTime
import com.tuapp.tabatatrainer.util.steps.StepMinuteAccumulator
import com.tuapp.tabatatrainer.widget.DailyStepsWidget
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Spec 021 (plan §3): podómetro propio todo el día. Servicio en primer plano tipo `health` con aviso fijo de
 * prioridad mínima «Contando pasos · N hoy». Lee `TYPE_STEP_COUNTER` en lotes de 60 s, pasa cada lectura (con su
 * propia hora) por [StepMinuteAccumulator] y guarda los pasos por minuto en `step_minutes`.
 *
 * No toca `WorkoutService` ni `FreeRideService`: tiene su propio listener (el `StepCounter` de la Ruta libre se
 * para al acabar la ruta).
 *
 * Spec 023 (plan §3): con «Contar la bici sin abrir sesión» y permiso de Bluetooth también escucha el cadenciómetro
 * memorizado ([IdleCadenceListener]; tipo `connectedDevice` además de `health`). Cada minuto en que la bici del día
 * sube (con o sin sesión) se refrescan el aviso y el widget (P6).
 */
@AndroidEntryPoint
class PedometerService : Service(), SensorEventListener {

    @Inject lateinit var stepMinuteDao: StepMinuteDao
    @Inject lateinit var settings: PedometerSettings
    @Inject lateinit var repository: DailyStepsRepository
    @Inject lateinit var idleCadence: IdleCadenceListener

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val writeMutex = Mutex()

    private var sensorManager: SensorManager? = null
    private var listening = false
    private var accumulator = StepMinuteAccumulator()
    private var bootCount = 0
    private var bikeListening = false

    /** Pasos leídos aún sin escribir (minuto → pasos). Solo en el hilo principal. */
    private val pending = LinkedHashMap<Long, Long>()
    private var flushScheduled = false
    @Volatile private var lastWidgetRefreshMs = 0L
    @Volatile private var lastShownTotal: Long? = null

    private val flushRunnable = Runnable { flushScheduled = false; flush() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Lo primero, el aviso fijo: tras startForegroundService hay unos segundos para llamarlo o Android cierra la app
        if (!goForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!settings.enabled.value || !hasPermission(this)) {
            Log.i(TAG, "👣 Podómetro: apagado o sin permiso de actividad física → se para")
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        startListening()
        if (listening) applyBike()   // también al volver a pedir el arranque (p. ej. permiso de Bluetooth recién dado)
        return START_STICKY
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(flushRunnable)
        if (bikeListening) idleCadence.stop()
        bikeListening = false
        if (listening) sensorManager?.unregisterListener(this)
        listening = false
        // Lo que quede por escribir, antes de cerrar
        val batch = takePending()
        val base = accumulator.base
        runCatching { runBlocking(Dispatchers.IO) { write(batch, base) } }
            .onFailure { Log.e(TAG, "👣 Podómetro: no se pudieron guardar los últimos pasos", it) }
        if (!settings.enabled.value) settings.clearBase()
        scope.cancel()
        Log.i(TAG, "👣 Podómetro parado")
        super.onDestroy()
    }

    // ============================================================================
    // SENSOR
    // ============================================================================

    private fun startListening() {
        if (listening) return
        val sm = getSystemService(SensorManager::class.java)
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) {
            Log.w(TAG, "👣 Podómetro: este móvil no tiene sensor de pasos → se para")
            stopForegroundCompat()
            stopSelf()
            return
        }
        sensorManager = sm
        bootCount = runCatching { Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(0)
        accumulator = StepMinuteAccumulator(settings.loadBase())
        listening = sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, BATCH_LATENCY_US)
        Log.i(
            TAG,
            "👣 Podómetro iniciado: sensor=${sensor.name} despertador=${sensor.isWakeUpSensor} " +
                "fifo=${sensor.fifoMaxEventCount} lote=${BATCH_LATENCY_US / 1_000_000} s registrado=$listening " +
                "arranque=$bootCount base=${accumulator.base}"
        )
        scope.launch { updateNotification() }
        scope.launch { midnightLoop() }
        scope.launch { bikeRefreshLoop() }
        // Interruptor de la bici cambiado en Ajustes: tipos del servicio y escucha
        scope.launch {
            settings.bikeEnabled.drop(1).collect {
                withContext(Dispatchers.Main) {
                    goForeground()
                    applyBike()
                }
            }
        }
    }

    /** Spec 023: enciende o apaga la escucha del cadenciómetro según el interruptor y el permiso. Hilo principal */
    private fun applyBike() {
        val want = bikeWanted(this)
        if (want == bikeListening) return
        bikeListening = want
        if (want) idleCadence.start() else idleCadence.stop()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val counter = event.values.firstOrNull()?.toLong() ?: return
        val at = PedometerTime.eventWallTime(event.timestamp, System.currentTimeMillis(), SystemClock.elapsedRealtimeNanos())
        val minute = accumulator.onReading(counter, at, bootCount)
        if (minute == null) {
            Log.d(TAG, "👣 Lectura: contador=$counter (base fijada o sin pasos nuevos)")
            // La primera lectura fija la base: se guarda ya
            accumulator.base?.let { base -> scope.launch { settings.saveBase(base) } }
            return
        }
        pending.merge(minute.minuteStartMs, minute.steps, Long::plus)
        Log.d(TAG, "👣 Lectura: contador=$counter +${minute.steps} → minuto ${hhmm(minute.minuteStartMs)}")
        if (!flushScheduled) {
            flushScheduled = true
            mainHandler.postDelayed(flushRunnable, FLUSH_DELAY_MS)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // ============================================================================
    // ESCRITURA, AVISO Y WIDGET
    // ============================================================================

    private fun takePending(): Map<Long, Long> {
        val batch = LinkedHashMap(pending)
        pending.clear()
        return batch
    }

    /** Escribe los pasos pendientes y luego la base (si el proceso muere antes, se cuentan otra vez después) */
    private fun flush() {
        val batch = takePending()
        if (batch.isEmpty()) return
        val base = accumulator.base
        scope.launch {
            runCatching { write(batch, base) }
                .onFailure { Log.e(TAG, "👣 Podómetro: no se pudieron guardar los pasos", it) }
            updateNotification()
            val now = System.currentTimeMillis()
            if (now - lastWidgetRefreshMs >= WIDGET_REFRESH_MS) {
                lastWidgetRefreshMs = now
                DailyStepsWidget.refresh(applicationContext)
            }
        }
    }

    private suspend fun write(batch: Map<Long, Long>, base: StepMinuteAccumulator.Base?) = writeMutex.withLock {
        batch.forEach { (minute, steps) -> stepMinuteDao.addSteps(minute, steps) }
        base?.let(settings::saveBase)
        if (batch.isNotEmpty()) {
            Log.d(TAG, "👣 Guardados ${batch.values.sum()} pasos en ${batch.size} minuto(s): " +
                batch.entries.joinToString { "${hhmm(it.key)}=${it.value}" })
        }
    }

    private suspend fun updateNotification() {
        val total = runCatching { repository.today(log = false).total }.getOrNull() ?: return
        showTotal(total)
    }

    private fun showTotal(total: Long) {
        if (total == lastShownTotal) return
        lastShownTotal = total
        runCatching {
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification(total))
        }
        Log.d(TAG, "👣 Aviso: ${DailySteps.format(total)} hoy")
    }

    /**
     * Spec 023, P6: cada minuto, si la bici del día ha subido (vueltas sin sesión o `sensor_readings` de una sesión,
     * que se escriben en directo), aviso y widget al momento. Fuera del pedaleo, como antes (widget cada 5 min).
     */
    private suspend fun bikeRefreshLoop() {
        var lastBike: Long? = null
        while (scope.isActive) {
            delay(BIKE_CHECK_MS)
            val snap = runCatching { repository.today(log = false) }.getOrNull() ?: continue
            val previous = lastBike
            lastBike = snap.bikeSteps
            if (previous == null || snap.bikeSteps <= previous) continue
            showTotal(snap.total)
            lastWidgetRefreshMs = System.currentTimeMillis()
            DailyStepsWidget.refresh(applicationContext)
            Log.d(TAG, "🚴 Bici del día +${snap.bikeSteps - previous} pasos → aviso y widget")
        }
    }

    /** A medianoche el aviso vuelve a contar desde 0 aunque no haya pasos */
    private suspend fun midnightLoop() {
        while (scope.isActive) {
            val now = System.currentTimeMillis()
            // Medianoche siguiente, también en los días de 23 o 25 h (cambio de hora)
            val nextDay = DailySteps.startOfDay(DailySteps.startOfDay(now) + DAY_MS + 3 * 3_600_000L)
            delay(nextDay - now + 5_000L)
            updateNotification()
            DailyStepsWidget.refresh(applicationContext)
        }
    }

    private fun goForeground(): Boolean = runCatching {
        createChannel()
        val notification = buildNotification(lastShownTotal)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // connectedDevice solo con el permiso de Bluetooth: sin él Android 14+ cierra la app (plan §3)
            val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH or
                (if (bikeWanted(this)) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0)
            startForeground(NOTIFICATION_ID, notification, types)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }.onFailure { Log.e(TAG, "👣 Podómetro: no se pudo poner en primer plano", it) }.isSuccess

    private fun stopForegroundCompat() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Contando pasos", NotificationManager.IMPORTANCE_MIN).apply {
            description = "Aviso fijo mientras la app cuenta los pasos del día"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(total: Long?): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = total?.let { "Contando pasos · ${DailySteps.format(it)} hoy" } ?: "Contando pasos"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(text)
            .setSmallIcon(R.drawable.ic_steps)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun hhmm(ms: Long): String = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(ms))

    companion object {
        private const val TAG = "Pedometer"
        private const val CHANNEL_ID = "pedometer_channel"
        private const val NOTIFICATION_ID = 2101
        private const val BATCH_LATENCY_US = 60_000_000
        private const val FLUSH_DELAY_MS = 5_000L
        private const val WIDGET_REFRESH_MS = 5 * 60_000L
        private const val BIKE_CHECK_MS = 60_000L
        private const val DAY_MS = 86_400_000L

        /** Permiso de actividad física (desde Android 10; antes el sensor de pasos no lo pide) */
        fun hasPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

        /** Spec 023 (P7): escuchar el cadenciómetro sin sesión = interruptor encendido y permiso de Bluetooth */
        fun bikeWanted(context: Context): Boolean =
            PedometerSettings.isBikeEnabled(context) && IdleCadenceListener.hasBluetoothPermission(context)

        /**
         * Arranca el podómetro si el interruptor está encendido y hay permiso (comprobado antes: con
         * `startForegroundService` ya no hay vuelta atrás). Solo desde la app delante, al encender el móvil o al
         * instalar una versión nueva: en segundo plano Android 12+ no lo deja.
         */
        fun startIfAllowed(context: Context, reason: String) {
            if (!PedometerSettings.isEnabled(context)) return
            if (!hasPermission(context)) {
                Log.i(TAG, "👣 Podómetro: sin permiso de actividad física, no arranca ($reason)")
                return
            }
            runCatching { ContextCompat.startForegroundService(context, Intent(context, PedometerService::class.java)) }
                .onSuccess { Log.i(TAG, "👣 Podómetro: arranque pedido ($reason)") }
                .onFailure { Log.e(TAG, "👣 Podómetro: Android no deja arrancarlo ($reason)", it) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PedometerService::class.java))
        }
    }
}
