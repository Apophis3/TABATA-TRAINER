package com.tuapp.tabatatrainer.util.steps

/** Vueltas de pedal sin sesión en un minuto (clave = inicio del minuto, ms). Spec 023 */
data class BikeMinute(val minuteStartMs: Long, val revolutions: Long)

/**
 * Spec 023 (plan §1): vueltas nuevas a partir del **contador de vueltas acumuladas** del cadenciómetro BLE (CSC,
 * 0x2A5B; 16 bits, vuelve a 0 tras 65535). Kotlin puro. Una instancia por aparato.
 *
 * - Sin base: el paquete solo fija la base.
 * - Dentro de una conexión: la diferencia con el paquete anterior va al minuto del paquete; se descarta si supone más
 *   de [MAX_RPM] (la base se mueve igual).
 * - Un hueco de más de [MAX_PACKET_GAP_MS] entre paquetes cuenta como conexión nueva aunque no se haya llamado a
 *   [onConnected] (p. ej. la conexión de la app se corta y vuelve horas después; el sensor puede haber reiniciado su
 *   contador al dormirse: 09/12, 65.069 vueltas falsas a las 17:05).
 * - Primer paquete de una conexión nueva ([onConnected]) con base de la anterior (P3): cuenta las vueltas dadas
 *   mientras conectaba solo si el contador no ha bajado, han pasado [MAX_RESUME_MS] o menos y no suponen más de
 *   [MAX_RESUME_RPM]; si no, solo fija la base.
 * - [invalidate] tras una sesión (P4): esas vueltas ya cuentan por la sesión.
 *
 * [base] se guarda fuera (SharedPreferences) para seguir tras un cierre del proceso.
 */
class CrankRevolutionCounter(base: Base? = null) {

    /** Último valor del contador del sensor y hora del reloj a la que llegó */
    data class Base(val revolutions: Int, val atMs: Long)

    var base: Base? = base
        private set

    /** false hasta el primer paquete de la conexión actual */
    private var inConnection = false

    /** Conexión nueva: el próximo paquete es el primero (P3) */
    fun onConnected() {
        inConnection = false
    }

    /** Olvida la base (tras una sesión, P4) */
    fun invalidate() {
        base = null
        inConnection = false
    }

    /** Vueltas nuevas de este paquete y su minuto; null si no hay (base, sin cambio o descartado) */
    fun onPacket(revolutions: Int, nowMs: Long): BikeMinute? {
        if (revolutions !in 0..COUNTER_MAX) return null
        val previous = base
        val firstOfConnection = !inConnection || nowMs - (previous?.atMs ?: nowMs) > MAX_PACKET_GAP_MS
        base = Base(revolutions, nowMs)
        inConnection = true
        if (previous == null) return null

        val elapsedMs = nowMs - previous.atMs
        if (elapsedMs < 0) return null
        val diff = (revolutions - previous.revolutions + COUNTER_SIZE) % COUNTER_SIZE
        if (diff == 0) return null

        val accepted = if (firstOfConnection) {
            diff < COUNTER_SIZE / 2 &&
                elapsedMs <= MAX_RESUME_MS &&
                diff <= MAX_RESUME_RPM * maxOf(elapsedMs, MINUTE_MS) / MINUTE_MS
        } else {
            diff < COUNTER_SIZE / 2 && diff <= MAX_RPM * maxOf(elapsedMs, MIN_WINDOW_MS) / MINUTE_MS
        }
        return if (accepted) BikeMinute(DailySteps.minuteStart(nowMs), diff.toLong()) else null
    }

    companion object {
        const val MAX_RPM = 300
        const val MAX_RESUME_RPM = 200
        const val MAX_RESUME_MS = 30 * 60_000L
        /** Los sensores CSC notifican cada ~1 s; más hueco que esto = la conexión se cortó */
        const val MAX_PACKET_GAP_MS = 10_000L
        private const val MINUTE_MS = 60_000L
        /** Dos paquetes casi a la vez no deben parecer un pedaleo imposible */
        private const val MIN_WINDOW_MS = 2_000L
        private const val COUNTER_SIZE = 65_536
        private const val COUNTER_MAX = COUNTER_SIZE - 1
        private const val FLAG_WHEEL = 0x01
        private const val FLAG_CRANK = 0x02

        /** Vueltas acumuladas de biela de una medida CSC (0x2A5B); null si el paquete no las trae */
        fun crankRevolutions(data: ByteArray): Int? {
            if (data.isEmpty()) return null
            val flags = data[0].toInt() and 0xFF
            var offset = 1
            if (flags and FLAG_WHEEL != 0) offset += 6   // vueltas de rueda (4 bytes) + hora (2 bytes)
            if (flags and FLAG_CRANK == 0 || data.size < offset + 4) return null
            return (data[offset].toInt() and 0xFF) or ((data[offset + 1].toInt() and 0xFF) shl 8)
        }
    }
}
