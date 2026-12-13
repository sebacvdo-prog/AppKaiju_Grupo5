package com.example.appkaiju_grupo5

import com.example.appkaiju_grupo5.data.remote.CredencialEft
import org.junit.Assert.*
import org.junit.Test

class CredencialEftTest {
    @Test fun validaElFormatoSinExponerElValorYUnaNuevaInstanciaComienzaVacia() {
        val credencial = CredencialEft()
        for (invalido in listOf("", "corto", " ".repeat(32), "A".repeat(129), "A".repeat(32) + "=")) {
            assertFalse(credencial.configurar(invalido))
        }
        val token = "PruebaEft_" + java.util.UUID.randomUUID().toString().replace("-", "")
        assertTrue(credencial.configurar(token))
        assertTrue(credencial.configurada.value)
        assertFalse(credencial.toString().contains(token))
        assertNull(CredencialEft().leer())
        assertFalse(CredencialEft().configurada.value)
    }

    @Test fun unRechazoTardioNoBorraLaCredencialCorregida() {
        val credencial = CredencialEft()
        val anterior = "A".repeat(32)
        val corregida = "B".repeat(32)
        credencial.configurar(anterior)
        credencial.configurar(corregida)
        credencial.invalidarSiCoincide(anterior)
        assertTrue(credencial.configurada.value)
        assertTrue(credencial.leer() == corregida)
        credencial.invalidarSiCoincide(corregida)
        assertFalse(credencial.configurada.value)
        assertNull(credencial.leer())
    }
}
