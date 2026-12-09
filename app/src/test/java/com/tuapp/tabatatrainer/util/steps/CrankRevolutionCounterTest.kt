package com.tuapp.tabatatrainer.util.steps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 023, plan §1: contador de vueltas del cadenciómetro → vueltas por minuto */
class CrankRevolutionCounterTest {

    private val t0 = 1_796_688_000_000L // 08/12/2026 00:00 UTC
    private fun at(h: Int, m: Int, s: Int = 0) = t0 + ((h * 60L + m) * 60L + s) * 1000L

    /** Contador conectado con un primer paquete [revs] a [timeMs] (fija la base) */
    private fun started(revs: Int, timeMs: Long) = CrankRevolutionCounter().apply { onPacket(revs, timeMs) }

    @Test
    fun `sin base el primer paquete solo fija la base`() {
        val c = CrankRevolutionCounter()
        assertNull(c.onPacket(1_000, at(10, 0)))
        assertEquals(CrankRevolutionCounter.Base(1_000, at(10, 0)), c.base)
    }

    @Test
    fun `dentro de una conexion la diferencia va al minuto del paquete`() {
        val c = started(1_000, at(10, 0, 50))
        assertEquals(BikeMinute(at(10, 0), 1), c.onPacket(1_001, at(10, 0, 51)))
        assertEquals(BikeMinute(at(10, 1), 2), c.onPacket(1_003, at(10, 1, 0)))
    }

    @Test
    fun `el contador de 16 bits vuelve a 0 sin perder vueltas`() {
        val c = started(65_534, at(10, 0))
        assertEquals(BikeMinute(at(10, 0), 3), c.onPacket(1, at(10, 0, 2)))
    }

    @Test
    fun `contador que baja tras horas sin paquetes no da vueltas falsas`() {
        // 09/12: la conexión de la app vuelve a las 17:05 y el sensor ha reiniciado su contador → antes, +65.069
        val c = started(1_200, at(10, 1))
        assertNull(c.onPacket(733, at(17, 5, 25)))
        assertEquals(CrankRevolutionCounter.Base(733, at(17, 5, 25)), c.base)
        assertEquals(BikeMinute(at(17, 5), 1), c.onPacket(734, at(17, 5, 26)))
    }

    @Test
    fun `hueco largo sin reconectar sigue la regla de reconexion`() {
        val c = started(1_000, at(10, 0))
        assertEquals(BikeMinute(at(10, 2), 150), c.onPacket(1_150, at(10, 2)))   // 2 min a 75 rpm: vale
        assertNull(c.onPacket(1_900, at(10, 2, 30)))                             // 750 vueltas en 30 s: no
    }

    @Test
    fun `contador que baja un poco dentro de una conexion no da vueltas`() {
        val c = started(1_000, at(10, 0))
        assertNull(c.onPacket(998, at(10, 0, 1)))
    }

    @Test
    fun `sin vueltas nuevas no devuelve nada`() {
        val c = started(500, at(10, 0))
        assertNull(c.onPacket(500, at(10, 0, 1)))
    }

    @Test
    fun `un salto imposible se descarta y la base se mueve`() {
        val c = started(500, at(10, 0))
        assertNull(c.onPacket(900, at(10, 0, 1)))       // 400 vueltas en 1 s
        assertEquals(CrankRevolutionCounter.Base(900, at(10, 0, 1)), c.base)
        assertEquals(BikeMinute(at(10, 0), 2), c.onPacket(902, at(10, 0, 2)))
    }

    @Test
    fun `dos paquetes casi a la vez no se descartan`() {
        val c = started(500, at(10, 0))
        assertEquals(BikeMinute(at(10, 0), 2), c.onPacket(502, at(10, 0) + 50))
    }

    @Test
    fun `al reconectar cuentan las vueltas dadas mientras conectaba`() {
        val c = started(100, at(10, 0))
        c.onConnected()
        // 5 min después, 12 vueltas más: se pedaleó antes de que conectara
        assertEquals(BikeMinute(at(10, 5), 12), c.onPacket(112, at(10, 5, 10)))
    }

    @Test
    fun `al reconectar tras mas de 30 minutos solo fija la base`() {
        val c = started(100, at(10, 0))
        c.onConnected()
        assertNull(c.onPacket(150, at(10, 31)))
        assertEquals(BikeMinute(at(10, 31), 2), c.onPacket(152, at(10, 31, 1)))
    }

    @Test
    fun `al reconectar con el contador mas bajo solo fija la base`() {
        // El sensor se reinició (pila cambiada): su contador empieza de 0
        val c = started(5_000, at(10, 0))
        c.onConnected()
        assertNull(c.onPacket(30, at(10, 5)))
        assertEquals(CrankRevolutionCounter.Base(30, at(10, 5)), c.base)
    }

    @Test
    fun `al reconectar con mas de 200 rpm de media solo fija la base`() {
        val c = started(100, at(10, 0))
        c.onConnected()
        assertNull(c.onPacket(100 + 401, at(10, 2)))     // 401 vueltas en 2 min
    }

    @Test
    fun `la base guardada sirve tras cerrarse el proceso`() {
        val c = CrankRevolutionCounter(CrankRevolutionCounter.Base(100, at(10, 0)))
        assertEquals(BikeMinute(at(10, 3), 40), c.onPacket(140, at(10, 3)))
    }

    @Test
    fun `tras una sesion se olvida la base`() {
        val c = started(100, at(10, 0))
        c.invalidate()
        assertNull(c.base)
        assertNull(c.onPacket(3_000, at(10, 40)))
        assertEquals(BikeMinute(at(10, 40), 1), c.onPacket(3_001, at(10, 40, 1)))
    }

    @Test
    fun `vueltas de biela de la medida CSC`() {
        // Solo biela: flags 0x02, vueltas 0x1234, hora
        val crankOnly = byteArrayOf(0x02, 0x34, 0x12, 0x00, 0x04)
        assertEquals(0x1234, CrankRevolutionCounter.crankRevolutions(crankOnly))
        // Rueda y biela: flags 0x03, 4 + 2 bytes de rueda, luego biela 0xFFFE
        val both = byteArrayOf(0x03, 1, 2, 3, 4, 5, 6, 0xFE.toByte(), 0xFF.toByte(), 0x00, 0x04)
        assertEquals(65_534, CrankRevolutionCounter.crankRevolutions(both))
    }

    @Test
    fun `medida CSC sin biela o corta no da vueltas`() {
        assertNull(CrankRevolutionCounter.crankRevolutions(byteArrayOf(0x01, 1, 2, 3, 4, 5, 6)))
        assertNull(CrankRevolutionCounter.crankRevolutions(byteArrayOf(0x02, 0x34)))
        assertNull(CrankRevolutionCounter.crankRevolutions(byteArrayOf()))
    }
}
