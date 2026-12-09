package com.tuapp.tabatatrainer.sensor

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.tuapp.tabatatrainer.data.local.BikeMinuteDao
import com.tuapp.tabatatrainer.data.steps.PedometerSettings
import com.tuapp.tabatatrainer.util.steps.CrankRevolutionCounter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Spec 023 (plan §3): escucha del cadenciómetro BLE memorizado sin sesión, dentro de `PedometerService`.
 *
 * - P1: a cada cadenciómetro memorizado con `bleId` se le deja un GATT en espera (`autoConnect = true`); sin escaneo.
 *   Al despertar el sensor, Android conecta; al dormirse, el GATT sigue en espera y reconecta solo.
 * - P2/P3: notificaciones de 0x2A5B → [CrankRevolutionCounter] (una instancia por aparato, base guardada en
 *   [PedometerSettings]) → vueltas al minuto de llegada → `bike_minutes` cada [FLUSH_MS] como mucho.
 * - P4 (cambiada el 2026-12-09): con los sensores de la app en marcha ([SensorManager.cadenceInUse]: portada, Ruta
 *   libre, Tabata…) suelta sus GATT y cuenta con el contador de vueltas de la conexión de la app
 *   ([SensorManager.crankPackets]), con el mismo contador y base. En los minutos con cadencia de una sesión manda la
 *   sesión (`DailyActivitySummary`). Al apagarse espera [RESUME_DELAY_MS] y vuelve a dejarlos en espera.
 * - Bluetooth apagado: cierra los GATT; al encenderse los vuelve a dejar. Registro cambiado: rehace la lista.
 *
 * No toca `CadenceHub` (solo lee). Una instancia por servicio: [start] y [stop].
 */
class IdleCadenceListener @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: SensorDeviceRegistry,
    private val sensorManager: SensorManager,
    private val bikeMinuteDao: BikeMinuteDao,
    private val settings: PedometerSettings,
) {
    private class Link(val bleId: String, val address: String, val name: String, base: CrankRevolutionCounter.Base?) {
        val counter = CrankRevolutionCounter(base)
        @Volatile var gatt: BluetoothGatt? = null
        @Volatile var firstPacketPending = false
    }

    private val links = ConcurrentHashMap<String, Link>()   // bleId → aparato
    private val lock = Any()                                // contadores y pendientes
    private val pending = LinkedHashMap<Long, Long>()       // minuto → vueltas aún sin escribir
    private val writeMutex = Mutex()
    private val bluetoothOn = MutableStateFlow(false)
    private var scope: CoroutineScope? = null
    private var receiverRegistered = false
    @Volatile private var usingAppSensors = false
    private var noPermissionLogged = false

    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_ON -> bluetoothOn.value = true
                BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> bluetoothOn.value = false
            }
        }
    }

    @Synchronized
    fun start() {
        if (scope != null) return
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope = s
        bluetoothOn.value = adapter?.isEnabled == true
        registerReceiver()
        Log.i(TAG, "🚴 Sin sesión: escucha encendida")
        s.launch {
            val devices = registry.devices
                .map { all -> all.filter { it.kind == SensorKind.CADENCE && it.bleId != null }.map { it.bleId!! to it.alias } }
                .distinctUntilChanged()
            combine(sensorManager.cadenceInUse(), bluetoothOn, devices) { inUse, btOn, devs -> Triple(inUse, btOn, devs) }
                .collectLatest { (inUse, btOn, devs) ->
                    when {
                        inUse -> useAppSensors(devs)
                        !btOn -> closeAll("Bluetooth apagado")
                        else -> {
                            if (usingAppSensors) {
                                delay(RESUME_DELAY_MS)   // `restart()` del hub da false → true seguidos
                                usingAppSensors = false
                                Log.i(TAG, "🚴 Sin sesión: la app suelta los sensores, vuelvo a esperar")
                            }
                            arm(devs)
                        }
                    }
                }
        }
        // P4: paquetes de la conexión de la app (solo llegan con sus sensores en marcha)
        s.launch {
            sensorManager.crankPackets().collect { p ->
                if (!usingAppSensors) return@collect
                val link = links[p.id] ?: return@collect   // solo los memorizados
                if (link.gatt == null) onRevolutions(link, p.revolutions)
            }
        }
        s.launch {
            while (isActive) {
                delay(FLUSH_MS)
                runCatching { flush() }.onFailure { Log.e(TAG, "🚴 Sin sesión: no se pudieron guardar las vueltas", it) }
            }
        }
    }

    /** Suelta los sensores y guarda lo pendiente (bloquea: se llama desde `onDestroy` o al apagar el interruptor) */
    fun stop() {
        synchronized(this) {
            val s = scope ?: return
            scope = null
            s.cancel()
            unregisterReceiver()
        }
        closeAll("escucha apagada")
        runCatching { runBlocking(Dispatchers.IO) { flush() } }
            .onFailure { Log.e(TAG, "🚴 Sin sesión: no se pudieron guardar las últimas vueltas", it) }
        links.clear()
        Log.i(TAG, "🚴 Sin sesión: escucha apagada")
    }

    // ------------------------------------------------------------------------
    // Espera, cesión y cierre
    // ------------------------------------------------------------------------

    /** Deja en espera los aparatos de [devs] (bleId → nombre) y cierra los que ya no están memorizados */
    @SuppressLint("MissingPermission")
    @Synchronized
    private fun arm(devs: List<Pair<String, String>>) {
        if (scope == null) return   // stop() llegó antes: no dejar nada en espera
        if (!hasConnectPermission()) {
            if (!noPermissionLogged) Log.w(TAG, "🚴 Sin sesión: sin permiso de Bluetooth, no se escucha")
            noPermissionLogged = true
            return
        }
        noPermissionLogged = false
        syncLinks(devs)
        val bt = adapter?.takeIf { it.isEnabled } ?: return
        var armed = 0
        for (link in links.values) {
            if (link.gatt != null) continue
            try {
                val device = remoteDevice(bt, link.address)
                link.gatt = device.connectGatt(context, true, callback(link), BluetoothDevice.TRANSPORT_LE)
                if (link.gatt != null) armed++
            } catch (e: Exception) {
                Log.e(TAG, "🚴 Sin sesión: no se pudo dejar en espera ${link.name}", e)
            }
        }
        if (armed > 0) {
            Log.i(TAG, "🚴 Sin sesión: en espera (${links.values.count { it.gatt != null }} aparatos): " +
                links.values.joinToString { it.name })
        }
    }

    /** Lista de aparatos = los memorizados en [devs] (bleId → nombre); los que sobran se cierran y se quitan */
    @Synchronized
    private fun syncLinks(devs: List<Pair<String, String>>) {
        val wanted = devs.toMap()
        for ((bleId, link) in links.entries.toList()) if (bleId !in wanted) {
            close(link)
            links.remove(bleId)
            Log.i(TAG, "🚴 Sin sesión: ${link.name} ya no está memorizado")
        }
        for ((bleId, name) in wanted) {
            val address = bleId.removePrefix("BLE:")
            if (!BluetoothAdapter.checkBluetoothAddress(address)) continue
            links.getOrPut(bleId) { Link(bleId, address, name, settings.loadBikeBase(bleId)) }
        }
    }

    /**
     * P4: la app usa los cadenciómetros → fuera nuestras conexiones (muchos sensores aceptan una sola) y se cuenta con
     * los paquetes de la suya. El primer paquete sigue la regla de reconexión (P3) con la base de siempre.
     */
    @Synchronized
    private fun useAppSensors(devs: List<Pair<String, String>>) {
        if (scope == null) return
        syncLinks(devs)
        if (usingAppSensors) return
        closeAll(null)
        synchronized(lock) { links.values.forEach { it.counter.onConnected() } }
        links.values.forEach { it.firstPacketPending = true }
        usingAppSensors = true
        Log.i(TAG, "🚴 Sin sesión: la app usa los sensores, cuento con su conexión")
    }

    @Synchronized
    private fun closeAll(reason: String?) {
        var closed = 0
        for (link in links.values) if (close(link)) closed++
        if (closed > 0 && reason != null) Log.i(TAG, "🚴 Sin sesión: $closed conexión(es) cerrada(s) ($reason)")
    }

    @SuppressLint("MissingPermission")
    private fun close(link: Link): Boolean {
        val g = link.gatt ?: return false
        link.gatt = null
        try { g.disconnect(); g.close() } catch (_: Exception) {}
        return true
    }

    // ------------------------------------------------------------------------
    // GATT
    // ------------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    private fun callback(link: Link) = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (g !== link.gatt) return   // conexión ya cerrada por nosotros
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    synchronized(lock) { link.counter.onConnected() }
                    link.firstPacketPending = true
                    Log.i(TAG, "🚴 Sin sesión: conectado ${link.name}")
                    try { g.discoverServices() } catch (e: SecurityException) { Log.w(TAG, "🚴 Sin sesión: sin permiso", e) }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.i(TAG, "🚴 Sin sesión: desconectado ${link.name} ($status), sigue en espera")
                    // Con autoConnect el GATT sigue registrado; connect() lo vuelve a poner en espera por si el
                    // sistema lo soltó tras un error
                    try { g.connect() } catch (_: Exception) {}
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (g !== link.gatt) return
            val ch = g.getService(CSC_SERVICE)?.getCharacteristic(CSC_MEASUREMENT) ?: run {
                Log.w(TAG, "🚴 Sin sesión: ${link.name} sin característica CSC ($status)"); return
            }
            try {
                g.setCharacteristicNotification(ch, true)
                val desc = ch.getDescriptor(CCC_DESCRIPTOR) ?: run {
                    Log.w(TAG, "🚴 Sin sesión: ${link.name} sin descriptor de notificaciones"); return
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(desc)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "🚴 Sin sesión: notificaciones sin permiso", e)
            }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            if (g === link.gatt && ch.uuid == CSC_MEASUREMENT) onMeasurement(link, value)
        }

        @Deprecated("API < 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && g === link.gatt && ch.uuid == CSC_MEASUREMENT) {
                onMeasurement(link, ch.value ?: return)
            }
        }
    }

    private fun onMeasurement(link: Link, value: ByteArray) {
        onRevolutions(link, CrankRevolutionCounter.crankRevolutions(value) ?: return)
    }

    /** Contador de vueltas de un paquete (de nuestra conexión o de la de la app) → vueltas nuevas a su minuto */
    private fun onRevolutions(link: Link, revs: Int) {
        val now = System.currentTimeMillis()
        val minute = synchronized(lock) {
            val m = link.counter.onPacket(revs, now)
            if (m != null) pending.merge(m.minuteStartMs, m.revolutions, Long::plus)
            m
        }
        if (link.firstPacketPending) {
            link.firstPacketPending = false
            val via = if (usingAppSensors) " (conexión de la app)" else ""
            Log.i(TAG, "🚴 Sin sesión: primer paquete de ${link.name}$via: contador=$revs" +
                (minute?.let { " +${it.revolutions} vueltas del arranque" } ?: ""))
        }
    }

    // ------------------------------------------------------------------------
    // Escritura
    // ------------------------------------------------------------------------

    /** Escribe las vueltas pendientes y luego las bases (si el proceso muere antes, P3 las recupera o se pierden) */
    private suspend fun flush() = writeMutex.withLock {
        val (batch, bases) = synchronized(lock) {
            val b = LinkedHashMap(pending)
            pending.clear()
            b to links.values.associate { it.bleId to it.counter.base }
        }
        batch.forEach { (minute, revs) -> bikeMinuteDao.addRevolutions(minute, revs) }
        if (bases.isNotEmpty()) settings.saveBikeBases(bases)
        batch.forEach { (minute, revs) -> Log.d(TAG, "🚴 Sin sesión: +$revs vueltas ${hhmm(minute)}") }
    }

    // ------------------------------------------------------------------------

    private fun hasConnectPermission(): Boolean = hasBluetoothPermission(context)

    /**
     * Sin escaneo hay que decirle a Android el tipo de dirección: los sensores baratos usan una «aleatoria estática»
     * (los dos bits altos del primer byte a 1, p. ej. `C8:…`, `D2:…`) y `getRemoteDevice` la toma por pública.
     */
    private fun remoteDevice(bt: BluetoothAdapter, address: String): BluetoothDevice {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return bt.getRemoteDevice(address)
        val type = if (isRandomStatic(address)) BluetoothDevice.ADDRESS_TYPE_RANDOM else BluetoothDevice.ADDRESS_TYPE_PUBLIC
        return bt.getRemoteLeDevice(address, type)
    }

    private fun registerReceiver() {
        if (receiverRegistered) return
        try {
            val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(btReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(btReceiver, filter)
            }
            receiverRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "🚴 Sin sesión: no se pudo vigilar el Bluetooth", e)
        }
    }

    private fun unregisterReceiver() {
        if (!receiverRegistered) return
        receiverRegistered = false
        try { context.unregisterReceiver(btReceiver) } catch (_: Exception) {}
    }

    private fun hhmm(ms: Long): String = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(ms))

    companion object {
        private const val TAG = "Pedometer"
        private const val FLUSH_MS = 10_000L
        private const val RESUME_DELAY_MS = 3_000L
        private val CSC_SERVICE = UUID.fromString("00001816-0000-1000-8000-00805f9b34fb")
        private val CSC_MEASUREMENT = UUID.fromString("00002A5B-0000-1000-8000-00805f9b34fb")
        private val CCC_DESCRIPTOR = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /** Dirección BLE «aleatoria estática»: los dos bits altos del primer byte a 1 (`C0:…` a `FF:…`) */
        fun isRandomStatic(address: String): Boolean =
            address.length >= 2 && (address.substring(0, 2).toIntOrNull(16)?.and(0xC0) == 0xC0)

        /** Permiso para conectar con aparatos Bluetooth (desde Android 12; antes, permiso normal) */
        fun hasBluetoothPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
    }
}
