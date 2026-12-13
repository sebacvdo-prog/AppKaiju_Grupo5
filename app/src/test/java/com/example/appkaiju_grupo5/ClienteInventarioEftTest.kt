package com.example.appkaiju_grupo5

import com.example.appkaiju_grupo5.data.remote.ClienteInventario
import com.example.appkaiju_grupo5.data.remote.CredencialEft
import com.example.appkaiju_grupo5.data.remote.CredencialEftRequeridaException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

class ClienteInventarioEftTest {
    @get:Rule val servidor = MockWebServer()
    private val credencial = CredencialEft()
    private lateinit var tls: OkHttpClient

    @Before fun configurarTlsDePrueba() {
        val cert = HeldCertificate.Builder().addSubjectAlternativeName("localhost")
            .addSubjectAlternativeName("127.0.0.1").build()
        val servidorTls = HandshakeCertificates.Builder().heldCertificate(cert).build()
        servidor.useHttps(servidorTls.sslSocketFactory(), false)
        val clienteTls = HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        tls = OkHttpClient.Builder().sslSocketFactory(clienteTls.sslSocketFactory(), clienteTls.trustManager).build()
    }

    private fun cliente() = ClienteInventario.clienteEft(servidor.url("/").toString(), credencial, tls)
    private fun solicitud() = Request.Builder().url(servidor.url("/api/v1/productos")).build()

    @Test fun enviaUnaSolaCabeceraYLeeLaCredencialActualEnCadaSolicitudHttps() {
        val http = cliente()
        for (token in listOf("A".repeat(32), "B".repeat(32))) {
            assertTrue(credencial.configurar(token))
            servidor.enqueue(MockResponse().setResponseCode(200))
            http.newCall(solicitud().newBuilder().header("X-Kaiju-Token", "anterior").build()).execute().use {
                assertEquals(200, it.code)
            }
            val recibida = requireNotNull(servidor.takeRequest(2, TimeUnit.SECONDS))
            assertEquals(1, recibida.headers.values("X-Kaiju-Token").size)
            assertTrue(recibida.getHeader("X-Kaiju-Token") == token)
        }
    }

    @Test fun sinCredencialNoIniciaUnaSolicitudDeRed() {
        assertThrows(CredencialEftRequeridaException::class.java) { cliente().newCall(solicitud()).execute() }
        assertEquals(0, servidor.requestCount)
    }

    @Test fun rechazaHttpYOtroHostOPuertoAntesDeEnviarLaCredencial() {
        credencial.configurar("A".repeat(32))
        assertThrows(IllegalArgumentException::class.java) {
            ClienteInventario.clienteEft("http://localhost/", credencial)
        }
        val http = cliente()
        val origen = servidor.url("/api/v1/productos")
        for (url in listOf(origen.newBuilder().scheme("http").build(),
            origen.newBuilder().host("otro.invalid").build(),
            origen.newBuilder().port(if (origen.port == 65535) 65534 else origen.port + 1).build())) {
            assertThrows(IOException::class.java) { http.newCall(Request.Builder().url(url).build()).execute() }
        }
        assertEquals(0, servidor.requestCount)
    }

    @Test fun noSigueRedirecciones() {
        credencial.configurar("A".repeat(32))
        servidor.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "https://otro.invalid/"))
        cliente().newCall(solicitud()).execute().use { assertEquals(302, it.code) }
        assertEquals(1, servidor.requestCount)
    }

    @Test fun rechazos401Y403PermitenCorregirLaCredencialSinRecrearElCliente() {
        val http = cliente()
        for (status in listOf(401, 403)) {
            credencial.configurar("A".repeat(32))
            servidor.enqueue(MockResponse().setResponseCode(status))
            http.newCall(solicitud()).execute().use { assertEquals(status, it.code) }
            assertFalse(credencial.configurada.value)
            assertNull(credencial.leer())
            credencial.configurar("B".repeat(32))
            servidor.enqueue(MockResponse().setResponseCode(200))
            http.newCall(solicitud()).execute().use { assertEquals(200, it.code) }
        }
    }

    @Test fun conservaLaValidacionDeCertificadosTls() {
        credencial.configurar("A".repeat(32))
        val sinCaDePrueba = ClienteInventario.clienteEft(servidor.url("/").toString(), credencial)
        assertThrows(IOException::class.java) { sinCaDePrueba.newCall(solicitud()).execute() }
        assertEquals(0, servidor.requestCount)
    }
}
