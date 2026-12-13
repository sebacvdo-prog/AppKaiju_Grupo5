package com.example.appkaiju_grupo5

import com.example.appkaiju_grupo5.data.remote.ClienteInventario
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit

class ClienteInventarioTokenTest {
    @get:Rule val servidor = MockWebServer()

    @Test fun noEnviaClaveSiNoSeConfigura() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(401))
        ClienteInventario.crear(servidor.url("/").toString()).listar(0)
        val solicitud = requireNotNull(servidor.takeRequest(2, TimeUnit.SECONDS))
        assertNull(solicitud.getHeader("X-Kaiju-Token"))
    }

    @Test fun noAceptaEnviarClaveMedianteHttp() {
        assertThrows(IllegalArgumentException::class.java) {
            ClienteInventario.crear(servidor.url("/").toString(), "token_secreto")
        }
    }
}
