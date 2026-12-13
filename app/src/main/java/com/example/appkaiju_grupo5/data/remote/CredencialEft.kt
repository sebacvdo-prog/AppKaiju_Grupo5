package com.example.appkaiju_grupo5.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

/** Estado del proceso: no se serializa ni se expone el token en el estado de la interfaz. */
internal class CredencialEft {
    @Volatile private var token: String? = null
    private val estado = MutableStateFlow(false)
    val configurada = estado.asStateFlow()

    @Synchronized
    fun configurar(valor: String): Boolean {
        if (!FORMATO.matches(valor)) return false
        token = valor
        estado.value = true
        return true
    }

    fun leer(): String? = token

    @Synchronized
    fun invalidarSiCoincide(utilizado: String) {
        // Un rechazo tardío de una solicitud anterior no elimina una credencial recién corregida.
        if (token == utilizado) {
            token = null
            estado.value = false
        }
    }

    override fun toString() = "CredencialEft(configurada=${estado.value})"

    private companion object {
        val FORMATO = Regex("[A-Za-z0-9_-]{32,128}")
    }
}

internal class CredencialEftRequeridaException : IOException("Configura la credencial de demostración.")
