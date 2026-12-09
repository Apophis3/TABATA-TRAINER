package com.tuapp.tabatatrainer.sensor

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.ParcelUuid
import com.dsi.ant.plugins.antplus.pcc.AntPlusBikeCadencePcc
import com.dsi.ant.plugins.antplus.pcc.defines.DeviceState
import com.dsi.ant.plugins.antplus.pcc.defines.DeviceType
import com.dsi.ant.plugins.antplus.pcc.defines.RequestAccessResult
import com.dsi.ant.plugins.antplus.pccbase.AntPluginPcc
import com.dsi.ant.plugins.antplus.pccbase.PccReleaseHandle
import com.tuapp.tabatatrainer.util.steps.CrankRevolutionCounter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Un cadenciómetro visto por un protocolo concreto (el mismo aparato puede aparecer por ANT+ y por BLE) */
data class CadDevice(
    val id: String,              // "ANT:12345" o "BLE:AA:BB:..."
    val name: String,
    val protocol: String,        // "ANT+" o "BLE"
    val rpm: Int = 0,
    val lastUpdateMs: Long = 0L, // último dato recibido (aunque sea 0 rpm)
    val lastRevMs: Long = 0L,    // último dato con biela girando (rpm > 0)
    val connected: Boolean = false,
    val battery: SensorBattery? = null
) {
    /** 0 rpm (parado) también es un dato: fresca = conectada y con dato reciente */
    fun isFresh(now: Long = System.currentTimeMillis()) =
        connected && lastUpdateMs > 0 && now - lastUpdateMs < CadenceHub.STALE_MS
}

/** Vueltas acumuladas de biela de una notificación CSC de un cadenciómetro BLE ([id] = "BLE:<dirección>"). Spec 023 */
data class CrankPacket(val id: String, val revolutions: Int)

/**
 * Gestor único de cadenciómetros ANT+ y BLE (spec 007, T-03). Espejo de [HeartRateHub]:
 *
 * - ANT+: búsqueda compartida con el pulso ([AntRadio]) y un canal `BIKE_CADENCE` por número de dispositivo.
 * - BLE: un único escaneo continuo del servicio CSC (0x1816) y un GATT por dirección; rpm con [CscParser].
 * - Un aparato de doble señal se agrupa ([PairingPolicy], vínculo guardado solo si es seguro) y ocupa un solo
 *   hueco (C1/C2) que reparte [DualSlotAllocator]: ANT+ preferente, BLE de respaldo sin cambiar de hueco.
 * - 0 rpm (parado) es un dato válido: si pasan [CscParser.ZERO_AFTER_MS] sin vuelta de biela el valor pasa a 0
 *   sin desconectar el aparato ni soltar su hueco.
 * - Sin observadores: radios fuera a los 5 s y huecos olvidados 55 s después (R9).
 */
@Singleton
class CadenceHub @Inject constructor(
    @ApplicationContext private val context: Context,
    private val registry: SensorDeviceRegistry,
    private val antRadio: AntRadio
) : AntRadioClient {
    companion object {
        const val STALE_MS = 5_000L
        private const val BLE_CONNECT_TIMEOUT_MS = 20_000L
        private const val BLE_SILENT_MS = 30_000L        // conexión suscrita sin notificaciones: se cierra y se reengancha (R12)
        private const val SLOTS = 2
        private const val HISTORY = 20             // muestras (1 Hz) por dispositivo (≥ PairingThresholds.CADENCE.minSamples)
        private val KIND = SensorKind.CADENCE
        private const val HANDOFF_MAX_DIFF = 15    // relevo sin solapamiento: diferencia máxima con el último rpm del hueco
        private const val RADIO_STOP_DELAY_MS = 5_000L
        private const val SLOT_MEMORY_MS = 55_000L
        private const val ANT_LOST_MS = 30_000L          // ANT+ "buscando" más de esto: perdido (R2.1, paseo 2026-11-22)
        private const val ASK_NEW_MS = 15_000L           // aparato nuevo: se pregunta tras este tiempo con dato (R11)
        private val CSC_SERVICE = UUID.fromString("00001816-0000-1000-8000-00805f9b34fb")
        private val CSC_MEASUREMENT = UUID.fromString("00002A5B-0000-1000-8000-00805f9b34fb")
        private val CCC_DESCRIPTOR = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private val BATTERY_SERVICE = UUID.fromString("0000180F-0000-1000-8000-00805f9b34fb")
        private val BATTERY_LEVEL = UUID.fromString("00002A19-0000-1000-8000-00805f9b34fb")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _devices = MutableStateFlow<Map<String, CadDevice>>(emptyMap())
    val devices: StateFlow<Map<String, CadDevice>> = _devices.asStateFlow()

    private val pairing = PairingPolicy(KIND, PairingThresholds.CADENCE)
    private val allocator = DualSlotAllocator(KIND, registry, "C", HANDOFF_MAX_DIFF, SLOTS, askNewMs = ASK_NEW_MS) { Timber.d("🚴 $it") }
    private val history = HashMap<String, ArrayDeque<Int>>()

    private val slotFlows = List(SLOTS) {
        MutableSharedFlow<CadenceReading>(replay = 1, extraBufferCapacity = 16, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    }

    @Volatile private var running = false
    private var tickJob: Job? = null

    // Spec 023 (plan §3): true de start() a stopRadios(). Solo lectura: la escucha sin sesión suelta el sensor
    private val _radiosRunning = MutableStateFlow(false)
    val radiosRunning: StateFlow<Boolean> = _radiosRunning.asStateFlow()

    // Spec 023 (P4): contador de vueltas de cada notificación CSC, para contar la bici sin sesión. Solo lectura
    private val _crankPackets = MutableSharedFlow<CrankPacket>(
        extraBufferCapacity = 64, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    val crankPackets: SharedFlow<CrankPacket> = _crankPackets.asSharedFlow()

    fun slotFlow(slot: Int): Flow<CadenceReading> = slotFlows[slot]

    // Batería del aparato que alimenta cada hueco ahora (spec 005)
    private val slotBatteries = List(SLOTS) { MutableStateFlow<SensorBattery?>(null) }

    fun slotBattery(slot: Int): StateFlow<SensorBattery?> = slotBatteries[slot].asStateFlow()

    // Estado completo de cada hueco (la UI lo usa desde T-04)
    private val slotStatuses = List(SLOTS) { MutableStateFlow(SlotStatus(it)) }

    fun slotStatus(slot: Int): StateFlow<SlotStatus> = slotStatuses[slot].asStateFlow()

    // Señales vistas con su aparato y su hueco, para la hoja "Dispositivos" (spec 007, T-06). Vacío con las radios paradas
    private val _signals = MutableStateFlow<List<VisibleSignal>>(emptyList())
    val signals: StateFlow<List<VisibleSignal>> = _signals.asStateFlow()

    // Señales ignoradas en esta sesión de la app (id -> etiqueta), "No es mío" en la hoja (spec 007, R10)
    private val _ignored = MutableStateFlow<Map<String, String>>(emptyMap())
    val ignored: StateFlow<Map<String, String>> = _ignored.asStateFlow()

    // Aparatos nuevos por los que preguntar "¿Es tuyo?" (spec 007, R11). Vacío con las radios paradas
    private val _toAsk = MutableStateFlow<List<NewDeviceAsk>>(emptyList())
    val toAsk: StateFlow<List<NewDeviceAsk>> = _toAsk.asStateFlow()

    /** Sin cerrojo: lo usan también los avisos de las radios */
    private fun isIgnored(id: String) = id in _ignored.value

    init {
        scope.launch {
            combine(slotFlows.map { it.subscriptionCount }) { counts -> counts.sum() }
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { active ->
                    if (active) start() else {
                        delay(RADIO_STOP_DELAY_MS); stopRadios()
                        delay(SLOT_MEMORY_MS); forgetSlots()
                    }
                }
        }
    }

    @Synchronized
    fun start() {
        if (running) return
        running = true
        _radiosRunning.value = true
        Timber.d("🚴 CadenceHub: inicio")
        slotFlows.forEach { it.tryEmit(CadenceReading.Scanning) }
        startAnt()
        registerBluetoothReceiver()
        startBle()
        tickJob = scope.launch {
            var n = 0
            while (isActive) {
                tick()
                if (++n % 5 == 0) { ensureBle(); antRadio.ensure() }
                delay(1_000)
            }
        }
    }

    /** Parada completa: radios y huecos */
    @Synchronized
    fun stop() {
        stopRadios()
        forgetSlots()
    }

    /** Para las radios y la sesión de señales, pero recuerda qué aparato va en cada hueco */
    @Synchronized
    private fun stopRadios() {
        if (!running) return
        running = false
        _radiosRunning.value = false
        Timber.d("🚴 CadenceHub: parada (huecos recordados)")
        tickJob?.cancel()
        stopAnt()
        unregisterBluetoothReceiver()
        stopBle()
        _devices.value = emptyMap()
        history.clear(); pairing.reset(); allocator.pause()
        slotBatteries.forEach { it.value = null }
        slotStatuses.forEachIndexed { i, s -> s.value = SlotStatus(i, deviceKey = allocator.groupIn(i)) }
        slotFlows.forEach { it.resetReplayCache() }
        _signals.value = emptyList()
        _toAsk.value = emptyList()
    }

    /** Olvida el reparto de huecos y los vínculos de sesión (solo con las radios paradas) */
    @Synchronized
    private fun forgetSlots() {
        if (running) return
        allocator.clear()
        slotStatuses.forEachIndexed { i, s -> s.value = SlotStatus(i) }
        Timber.d("🚴 CadenceHub: huecos olvidados")
    }

    /**
     * "No son el mismo aparato" (hoja "Dispositivos"): deshace un agrupado solo de sesión y bloquea la pareja para que
     * ni el emparejado ni el relevo la vuelvan a juntar. Se aplica en el siguiente tick.
     */
    @Synchronized
    fun unlinkSession(antId: String, bleId: String) {
        registry.block(KIND, antId, bleId)
        allocator.leaveSession(antId, bleId)
        Timber.d("🚴 $antId y $bleId separados en la sesión")
    }

    /**
     * "Reconectar" (R8.2): reinicia las radios ANT+ y BLE de verdad, pero conserva el reparto de huecos (R9) y las
     * señales ignoradas (R10)
     */
    @Synchronized
    fun restart() {
        Timber.d("🚴 CadenceHub: reconexión (huecos e ignoradas se conservan)")
        stopRadios()
        if (slotFlows.any { it.subscriptionCount.value > 0 }) start()
    }

    /** "No es mío" (R10): estas señales sueltan su hueco y dejan de usarse hasta cerrar la app o [unignore] */
    @Synchronized
    fun ignore(ids: Map<String, String>) {
        if (ids.isEmpty()) return
        allocator.ignore(ids)
        _ignored.value = allocator.ignoredSignals()
        // Canales y conexiones se cierran en el siguiente tick
    }

    /** "Sí, usar" en el aviso de aparato nuevo (R11): se guarda en el registro y entra en el siguiente tick */
    @Synchronized
    fun approve(id: String, name: String) {
        registry.remember(KIND, id, name)
        allocator.approve(id)
        _toAsk.value = allocator.asking()
        Timber.d("🚴 CadenceHub: $id ($name) aprobado y guardado")
    }

    /** "Volver a usar" (R10) */
    @Synchronized
    fun unignore(id: String) {
        allocator.unignore(id)
        _ignored.value = allocator.ignoredSignals()
        if (running && id.startsWith("ANT:")) antRadio.request()
    }

    // ------------------------------------------------------------------------
    // Estado común
    // ------------------------------------------------------------------------

    private fun upsert(id: String, f: (CadDevice?) -> CadDevice) {
        if (isIgnored(id)) return
        _devices.update { it + (id to f(it[id])) }
    }

    /** Solo actualiza un aparato ya conocido (los datos nunca crean ni conectan nada) */
    private fun update(id: String, f: (CadDevice) -> CadDevice) {
        _devices.update { m -> m[id]?.let { m + (id to f(it)) } ?: m }
    }

    private fun onBattery(id: String, battery: SensorBattery?) {
        if (!running || battery == null) return
        update(id) { it.copy(battery = battery) }
        Timber.d("🔋 $id: ${battery.percent?.let { "$it %" } ?: battery.level}")
    }

    /** Dato de cadencia (0 = parado, válido) */
    private fun onRpm(id: String, rpm: Int) {
        if (!running || rpm !in 0..CscParser.MAX_RPM) return
        val now = System.currentTimeMillis()
        update(id) { it.copy(rpm = rpm, lastUpdateMs = now, lastRevMs = if (rpm > 0) now else it.lastRevMs, connected = true) }
        publish(id, rpm)
    }

    /** Paquete sin rpm nuevo (sin vuelta aún): el aparato sigue vivo */
    private fun onAlive(id: String) {
        if (!running) return
        update(id) { it.copy(lastUpdateMs = System.currentTimeMillis(), connected = true) }
    }

    private fun publish(id: String, rpm: Int) {
        for (i in 0 until SLOTS) if (allocator.sourceOf(i) == id) slotFlows[i].tryEmit(CadenceReading.Value(rpm))
    }

    /** Cada segundo: pone a 0 lo parado, empareja señales, reparte huecos y publica la fuente de cada hueco */
    @Synchronized
    private fun tick() {
        val now = System.currentTimeMillis()
        dropIgnored()
        checkAntLost(now)
        checkBleSilent(now)
        zeroStopped(now)
        val devs = _devices.value
        updateHistory(devs, now)
        detectTwins(devs, now)

        val signals = devs.values.map {
            SignalState(it.id, it.name, it.protocol == "ANT+", it.connected, it.isFresh(now), it.rpm, it.battery)
        }
        val statuses = allocator.tick(signals, now)
        _signals.value = allocator.describe(signals)
        _toAsk.value = allocator.asking()
        for (st in statuses) {
            val i = st.slot
            val changed = st.sourceId != slotStatuses[i].value.sourceId
            slotStatuses[i].value = st
            slotBatteries[i].value = st.battery
            val out = slotFlows[i]
            if (st.sourceId == null) {
                if (changed) out.tryEmit(if (st.deviceKey == null) CadenceReading.Scanning else CadenceReading.Disconnected)
            } else {
                // Connected en cada tick para que un suscriptor tardío vea el protocolo (replay = 1)
                out.tryEmit(CadenceReading.Connected(st.sourceName ?: st.sourceId, st.protocol ?: "BLE"))
                if (changed) out.tryEmit(CadenceReading.Value(st.value))   // 0 rpm también
            }
        }
    }

    /** Sin vuelta de biela durante [CscParser.ZERO_AFTER_MS] (o sin datos): 0 rpm, sin desconectar */
    private fun zeroStopped(now: Long) {
        val stopped = _devices.value.values.filter {
            it.connected && it.rpm > 0 && now - it.lastRevMs >= CscParser.ZERO_AFTER_MS
        }
        for (d in stopped) {
            update(d.id) { it.copy(rpm = 0) }
            publish(d.id, 0)
            Timber.d("🚴 ${d.name} (${d.protocol}): parado, 0 rpm")
        }
    }

    /** Serie de rpm a 1 Hz por aparato fresco (los ceros cuentan; se reinicia al perder datos) */
    private fun updateHistory(devs: Map<String, CadDevice>, now: Long) {
        history.keys.retainAll(devs.keys)
        for (d in devs.values) {
            if (d.isFresh(now)) {
                val h = history.getOrPut(d.id) { ArrayDeque() }
                h.addLast(d.rpm)
                if (h.size > HISTORY) h.removeFirst()
            } else history.remove(d.id)
        }
    }

    /** Emparejado ANT+ ↔ BLE según [PairingPolicy] (spec 007, R3/R5): persistente solo si es seguro */
    private fun detectTwins(devs: Map<String, CadDevice>, now: Long) {
        val signals = devs.values.filter { it.connected }.map {
            SignalSnapshot(it.id, it.name, it.isFresh(now), history[it.id]?.toList().orEmpty())
        }
        val partners = allocator.sessionPartners(signals.map { it.id })
        for (p in pairing.evaluate(signals, registry, partners)) {
            val a = devs[p.antId] ?: continue
            val b = devs[p.bleId] ?: continue
            if (p.persistent) {
                if (registry.link(KIND, a.id, b.id, a.name, manual = false)) {
                    allocator.leaveSession(a.id, b.id)
                    Timber.d("🚴 ${b.name} (BLE) es el mismo aparato que ${a.name} (ANT+) — guardado (${p.reason})")
                }
            } else if (allocator.groupOf(a.id) != allocator.groupOf(b.id)) {
                val (joiner, target) = if (allocator.hasSlot(allocator.groupOf(a.id))) b to a else a to b
                allocator.joinSession(joiner.id, allocator.groupOf(target.id))
                Timber.d("🚴 ${b.name} (BLE) y ${a.name} (ANT+) agrupados en la sesión (${p.reason})")
            }
        }
    }

    // ------------------------------------------------------------------------
    // ANT+ (búsqueda compartida en AntRadio; aquí solo los canales de cadencia)
    // ------------------------------------------------------------------------

    private val antHandles = ConcurrentHashMap<Int, PccReleaseHandle<AntPlusBikeCadencePcc>>()
    private val antConnecting = ConcurrentHashMap.newKeySet<Int>()

    // AntRadio llama a estos métodos con su propio cerrojo: no deben tomar el del hub (orden hub → radio)
    override val antType: DeviceType = DeviceType.BIKE_CADENCE
    override val antTag = "🚴"
    override fun wantsAntSearch() = running && antHandles.size < SLOTS
    override fun isAntKnown(number: Int) =
        antHandles.containsKey(number) || antConnecting.contains(number) || isIgnored("ANT:$number")   // ignorada: no se conecta
    override fun onAntFound(number: Int, displayName: String?) = connectAnt(number, displayName)

    private fun startAnt() {
        antRadio.register(this)
        antRadio.request()
    }

    private fun connectAnt(number: Int, displayName: String?) {
        if (!running || isIgnored("ANT:$number") || antHandles.containsKey(number) || !antConnecting.add(number)) return
        if (!antRadio.beginConnect(this, number)) { antConnecting.remove(number); return }
        val id = "ANT:$number"
        val resultReceiver = AntPluginPcc.IPluginAccessResultReceiver<AntPlusBikeCadencePcc> { pcc, code, _ ->
            antConnecting.remove(number)
            if (code == RequestAccessResult.SUCCESS && pcc != null && running) {
                val name = pcc.deviceName?.takeIf { it.isNotBlank() } ?: displayName ?: "ANT+ $number"
                upsert(id) { CadDevice(id, name, "ANT+", connected = true) }
                Timber.d("🚴 ANT+ $name: conectado")
                try {
                    pcc.subscribeCalculatedCadenceEvent { _, _, calculatedCadence ->
                        calculatedCadence?.toInt()?.let { onRpm(id, it) }
                    }
                    // Datos en bruto: llegan aunque la biela esté parada → el aparato sigue fresco (0 rpm)
                    pcc.subscribeRawCadenceDataEvent { _, _, _, _ -> onAlive(id) }
                    pcc.subscribeBatteryStatusEvent { _, _, voltage, status ->
                        onBattery(id, SensorBattery.fromAntStatus(status?.name, voltage?.toFloat()))
                    }
                } catch (e: Exception) {
                    Timber.e(e, "🚴 ANT+ $name: error al suscribirse")
                }
            } else {
                Timber.w("🚴 ANT+ $number: acceso $code")
                antHandles.remove(number)?.close()
            }
            antRadio.endConnect(this@CadenceHub, number)
        }
        val stateReceiver = AntPluginPcc.IDeviceStateChangeReceiver { state -> onAntState(number, displayName, state) }
        scope.launch(Dispatchers.Main) {
            try {
                antRadio.awaitClosed()   // la búsqueda se cierra en segundo plano: radio libre antes de pedir acceso
                // false = solo cadencia (no velocidad+cadencia combinado), como hasta ahora
                val handle = AntPlusBikeCadencePcc.requestAccess(context, number, 0, false, resultReceiver, stateReceiver)
                if (handle != null) antHandles[number] = handle
                else { antConnecting.remove(number); antRadio.endConnect(this@CadenceHub, number) }
            } catch (e: Exception) {
                antConnecting.remove(number)
                Timber.e(e, "🚴 ANT+ $number: error al conectar")
                antRadio.endConnect(this@CadenceHub, number, AntRadio.SEARCH_PAUSE_MS)
            }
        }
    }

    private fun stopAnt() {
        antRadio.release(this)
        antHandles.values.forEach { try { it.close() } catch (_: Exception) {} }
        antHandles.clear()
        antConnecting.clear()
        antSearchingSince.clear()
    }

    // Canales ANT+ en "buscando" (el aparato no se oye) y desde cuándo
    private val antSearchingSince = ConcurrentHashMap<Int, Long>()

    /** Estado de un canal ANT+: "muerto", o "buscando" más de [ANT_LOST_MS], es perdido (R2.1, paseo 2026-11-22) */
    private fun onAntState(number: Int, displayName: String?, state: DeviceState) {
        when (state) {
            DeviceState.DEAD -> onAntLost(number, displayName, "perdido")
            DeviceState.SEARCHING ->
                if (antHandles.containsKey(number) && antSearchingSince.putIfAbsent(number, System.currentTimeMillis()) == null)
                    Timber.d("🚴 ANT+ $number: buscando (no se oye)")
            DeviceState.TRACKING ->
                if (antSearchingSince.remove(number) != null) Timber.d("🚴 ANT+ $number: se oye de nuevo")
            else -> {}
        }
    }

    /** Cada segundo: un canal ANT+ que lleva [ANT_LOST_MS] buscando se da por perdido (no siempre llega a "muerto") */
    private fun checkAntLost(now: Long) {
        for ((n, since) in antSearchingSince) {
            if (now - since >= ANT_LOST_MS) onAntLost(n, null, "sin señal ${ANT_LOST_MS / 1000} s")
        }
    }

    /** Señal ANT+ perdida: canal cerrado y se vuelve a buscar (si el aparato sigue cerca, se reconecta) */
    private fun onAntLost(number: Int, displayName: String?, reason: String) {
        antSearchingSince.remove(number)
        if (!antHandles.containsKey(number)) return   // ya cerrado (p. ej. "muerto" tras cerrarlo nosotros)
        val id = "ANT:$number"
        Timber.w("🚴 ANT+ $number: $reason, se volverá a buscar")
        upsert(id) { (it ?: CadDevice(id, displayName ?: id, "ANT+")).copy(connected = false, rpm = 0) }
        antHandles.remove(number)?.let { h -> try { h.close() } catch (_: Exception) {} }
        if (running) antRadio.request(AntRadio.RETRY_MS)
    }

    /** Cierra canales ANT+ y conexiones BLE de señales ignoradas y las quita de la lista (R10) */
    private fun dropIgnored() {
        val ign = _ignored.value
        if (ign.isEmpty()) return
        for (n in antHandles.keys.toList()) if ("ANT:$n" in ign) {
            antSearchingSince.remove(n)
            antHandles.remove(n)?.let { h -> try { h.close() } catch (_: Exception) {} }
            Timber.d("🚴 ANT+ $n: ignorada, canal cerrado")
            antRadio.request()   // canal libre: seguir buscando
        }
        for ((addr, g) in gatts.entries.toList()) if ("BLE:$addr" in ign) {
            gatts.remove(addr, g)
            try { g.disconnect(); g.close() } catch (_: Exception) {}
            Timber.d("🚴 BLE $addr: ignorada, desconectada")
        }
        if (_devices.value.keys.any { it in ign }) _devices.update { it - ign.keys }
    }

    // ------------------------------------------------------------------------
    // BLE
    // ------------------------------------------------------------------------

    private val bluetoothAdapter get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private val gatts = ConcurrentHashMap<String, BluetoothGatt>()
    private val parsers = ConcurrentHashMap<String, CscParser>()
    private val bleWatch = BleLinkWatch(BLE_SILENT_MS)
    private var scanner: BluetoothLeScanner? = null   // el escáner con que se arrancó: se para con él (R12)
    @Volatile private var scanCallback: ScanCallback? = null
    private var bleUnavailableLogged = false
    private var btReceiverRegistered = false

    /** Apagar y encender el Bluetooth (R12): el sistema puede dar de baja las conexiones sin avisar a la app */
    private val btReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1)) {
                BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> scope.launch { onBluetoothOff() }
                BluetoothAdapter.STATE_ON -> scope.launch { ensureBle() }
            }
        }
    }

    private fun registerBluetoothReceiver() {
        if (btReceiverRegistered) return
        try {
            val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(btReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(btReceiver, filter)
            }
            btReceiverRegistered = true
        } catch (e: Exception) {
            Timber.w(e, "🚴 BLE: no se pudo vigilar el Bluetooth")
        }
    }

    private fun unregisterBluetoothReceiver() {
        if (!btReceiverRegistered) return
        btReceiverRegistered = false
        try { context.unregisterReceiver(btReceiver) } catch (_: Exception) {}
    }

    /**
     * Arranca el escaneo si el Bluetooth se enciende con el hub ya en marcha y, si está apagado con escaneo o
     * conexiones vivas, los cierra. Respaldo cada 5 s del receptor (R12)
     */
    @Synchronized
    private fun ensureBle() {
        if (!running) return
        val enabled = bluetoothAdapter?.isEnabled == true
        if (!enabled && (scanCallback != null || gatts.isNotEmpty())) onBluetoothOff()
        if (enabled && scanCallback == null) startBle()
    }

    /** Bluetooth apagándose (R12): fuera escaneo y conexiones; sus señales dejan de contar como conectadas */
    @Synchronized
    private fun onBluetoothOff() {
        if (!running) return
        if (scanCallback == null && gatts.isEmpty()) return
        stopBle()
        _devices.update { m ->
            m.mapValues { (_, d) -> if (d.protocol == "BLE" && d.connected) d.copy(connected = false, rpm = 0) else d }
        }
        Timber.w("🚴 BLE: Bluetooth apagado, radios BLE reiniciadas")
    }

    /** Conexiones suscritas que llevan [BLE_SILENT_MS] sin notificar: se cierran y el escaneo las reengancha (R12) */
    @SuppressLint("MissingPermission")
    private fun checkBleSilent(now: Long) {
        for (addr in bleWatch.silent(now)) {
            bleWatch.forget(addr)
            val g = gatts.remove(addr) ?: continue
            val id = "BLE:$addr"
            Timber.w("🚴 BLE ${_devices.value[id]?.name ?: addr}: sin datos ${BLE_SILENT_MS / 1000} s, se reconecta")
            parsers.remove(id)
            try { g.disconnect(); g.close() } catch (_: Exception) {}
            update(id) { it.copy(connected = false, rpm = 0) }
        }
    }

    /** Un único escaneo continuo (no se para y arranca en bucle) */
    @SuppressLint("MissingPermission")
    @Synchronized
    private fun startBle() {
        stopScan()   // nunca dos escaneos a la vez (R12)
        val scanner = bluetoothAdapter?.takeIf { it.isEnabled }?.bluetoothLeScanner ?: run {
            if (!bleUnavailableLogged) Timber.w("🚴 BLE: no disponible")
            bleUnavailableLogged = true
            return
        }
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (this !== scanCallback) return   // escaneo viejo que el sistema no llegó a parar: no conecta nada
                val device = result.device
                if (!gatts.containsKey(device.address) && !isIgnored("BLE:${device.address}")) {
                    val name = result.scanRecord?.deviceName ?: safeName(device) ?: "BLE ${device.address.takeLast(5)}"
                    connectBle(device, name)
                }
            }
            override fun onScanFailed(errorCode: Int) {
                if (this !== scanCallback) return
                Timber.e("🚴 BLE: escaneo falló ($errorCode)")
                scanCallback = null
                this@CadenceHub.scanner = null
                if (running) scope.launch { delay(5_000); if (running && scanCallback == null) startBle() }
            }
        }
        try {
            val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(CSC_SERVICE)).build()
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
            scanner.startScan(listOf(filter), settings, cb)
            this.scanner = scanner
            scanCallback = cb
            bleUnavailableLogged = false
            Timber.d("🚴 BLE: escaneo iniciado")
        } catch (e: SecurityException) {
            Timber.e(e, "🚴 BLE: sin permiso de escaneo")
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeName(d: BluetoothDevice): String? = try { d.name } catch (_: SecurityException) { null }

    @SuppressLint("MissingPermission")
    private fun connectBle(device: BluetoothDevice, name: String) {
        if (!running || isIgnored("BLE:${device.address}")) return
        if (bluetoothAdapter?.isEnabled != true) return   // Bluetooth apagado (Samsung deja la radio en modo solo BLE)
        val id = "BLE:${device.address}"
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    Timber.w("🚴 BLE $name: desconectado ($status)")
                    upsert(id) { (it ?: CadDevice(id, name, "BLE")).copy(connected = false, rpm = 0) }
                    parsers.remove(id)
                    g.close()
                    if (gatts.remove(device.address, g)) bleWatch.forget(device.address)
                    if (running) scope.launch { delay(3_000); if (running && !gatts.containsKey(device.address)) connectBle(device, name) }
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val ch = g.getService(CSC_SERVICE)?.getCharacteristic(CSC_MEASUREMENT) ?: run {
                    Timber.w("🚴 BLE $name: sin característica CSC"); return
                }
                parsers[id] = CscParser()
                g.setCharacteristicNotification(ch, true)
                val desc = ch.getDescriptor(CCC_DESCRIPTOR) ?: run {
                    Timber.w("🚴 BLE $name: sin descriptor de notificaciones"); return
                }
                writeNotify(g, desc)
                upsert(id) { CadDevice(id, name, "BLE", connected = true) }
                bleWatch.onConnected(device.address, System.currentTimeMillis())
                Timber.d("🚴 BLE $name: conectado")
            }

            // Cola GATT: una operación cada vez. Tras activar las notificaciones CSC se lee la batería;
            // tras leerla se activan sus notificaciones (si el aparato las admite).
            override fun onDescriptorWrite(g: BluetoothGatt, desc: BluetoothGattDescriptor, status: Int) {
                if (desc.characteristic.uuid != CSC_MEASUREMENT) return
                val bat = g.getService(BATTERY_SERVICE)?.getCharacteristic(BATTERY_LEVEL) ?: run {
                    Timber.d("🔋 BLE $name: sin servicio de batería"); return
                }
                try {
                    if (!g.readCharacteristic(bat)) Timber.w("🔋 BLE $name: lectura de batería rechazada")
                } catch (e: SecurityException) {
                    Timber.w(e, "🔋 BLE $name: sin permiso para leer batería")
                }
            }

            override fun onCharacteristicRead(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
                onBatteryRead(g, ch, value, status)
            }

            @Deprecated("API < 33")
            @Suppress("DEPRECATION")
            override fun onCharacteristicRead(g: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onBatteryRead(g, ch, ch.value, status)
            }

            private fun onBatteryRead(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray?, status: Int) {
                if (ch.uuid != BATTERY_LEVEL) return
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    Timber.w("🔋 BLE $name: lectura de batería falló ($status)"); return
                }
                onBattery(id, SensorBattery.parseBleBatteryLevel(value))
                if (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) {
                    try {
                        g.setCharacteristicNotification(ch, true)
                        ch.getDescriptor(CCC_DESCRIPTOR)?.let { writeNotify(g, it) }
                    } catch (e: SecurityException) {
                        Timber.w(e, "🔋 notificaciones de batería sin permiso")
                    }
                }
            }

            override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
                onNotification(ch, value)
            }

            @Deprecated("API < 33")
            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onNotification(ch, ch.value ?: return)
            }

            private fun onNotification(ch: BluetoothGattCharacteristic, value: ByteArray) {
                when (ch.uuid) {
                    BATTERY_LEVEL -> onBattery(id, SensorBattery.parseBleBatteryLevel(value))
                    CSC_MEASUREMENT -> {
                        val parser = parsers[id] ?: return   // ya desconectado: no revivir el aparato
                        bleWatch.onNotify(device.address, System.currentTimeMillis())
                        CrankRevolutionCounter.crankRevolutions(value)?.let { _crankPackets.tryEmit(CrankPacket(id, it)) }
                        val rpm = parser.onMeasurement(value, System.currentTimeMillis())
                        if (rpm != null) onRpm(id, rpm) else onAlive(id)
                    }
                }
            }
        }
        try {
            val g = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            if (g != null) {
                gatts[device.address] = g
                // Vigilante: una conexión que no llega a suscribirse en 20 s se cierra para que el escaneo la
                // vuelva a enganchar en cuanto emita.
                scope.launch {
                    delay(BLE_CONNECT_TIMEOUT_MS)
                    if (running && gatts[device.address] === g && _devices.value[id]?.connected != true) {
                        Timber.w("🚴 BLE $name: conexión sin respuesta, se reintenta")
                        try { g.disconnect(); g.close() } catch (_: Exception) {}
                        gatts.remove(device.address, g)
                    }
                }
            }
        } catch (e: SecurityException) {
            Timber.e(e, "🚴 BLE: sin permiso de conexión")
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeNotify(g: BluetoothGatt, desc: BluetoothGattDescriptor) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                g.writeDescriptor(desc)
            }
        } catch (e: SecurityException) {
            Timber.w(e, "🚴 BLE: notificaciones sin permiso")
        }
    }

    /** Para el escaneo con el mismo escáner con que se arrancó (pedirlo de nuevo con el Bluetooth a medias da nulo) */
    @SuppressLint("MissingPermission")
    private fun stopScan() {
        val cb = scanCallback ?: return
        try { (scanner ?: bluetoothAdapter?.bluetoothLeScanner)?.stopScan(cb) } catch (_: Exception) {}
        scanCallback = null
        scanner = null
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    private fun stopBle() {
        stopScan()
        gatts.values.forEach { try { it.disconnect(); it.close() } catch (_: Exception) {} }
        gatts.clear()
        parsers.clear()
        bleWatch.clear()
    }
}
