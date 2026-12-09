package com.tuapp.tabatatrainer.sensor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 023 (T-03): tipo de dirección para dejar el cadenciómetro en espera sin escanear */
class IdleCadenceAddressTest {

    @Test
    fun `los dos cadenciometros del usuario son aleatorios estaticos`() {
        assertTrue(IdleCadenceListener.isRandomStatic("C8:83:4A:35:B2:44"))   // XOSS de la estática
        assertTrue(IdleCadenceListener.isRandomStatic("D2:4B:3A:38:1D:07"))   // CAD-BLE eMTB
    }

    @Test
    fun `primer byte por debajo de C0 es publica`() {
        assertFalse(IdleCadenceListener.isRandomStatic("00:1A:7D:DA:71:13"))
        assertFalse(IdleCadenceListener.isRandomStatic("BF:FF:FF:FF:FF:FF"))
        assertTrue(IdleCadenceListener.isRandomStatic("C0:00:00:00:00:00"))
    }

    @Test
    fun `direccion rara no es aleatoria`() {
        assertFalse(IdleCadenceListener.isRandomStatic(""))
        assertFalse(IdleCadenceListener.isRandomStatic("ZZ:00"))
    }
}
