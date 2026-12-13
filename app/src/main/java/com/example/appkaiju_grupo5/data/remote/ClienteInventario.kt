package com.example.appkaiju_grupo5.data.remote

import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import java.io.IOException

internal object ClienteInventario {
    fun crear(baseUrl: String, token: String? = null): ProductoApiService {
        require(token.isNullOrBlank() || baseUrl.startsWith("https://")) {
            "La clave de demostración solo puede enviarse mediante HTTPS."
        }
        val constructor = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
        if (!token.isNullOrBlank()) {
            constructor.addInterceptor { chain ->
                val solicitud = chain.request().newBuilder()
                    .header("X-Kaiju-Token", token)
                    .build()
                chain.proceed(solicitud)
            }
        }
        val http = constructor.build()
        return servicio(baseUrl, http)
    }

    fun crearEft(baseUrl: String, credencial: CredencialEft): ProductoApiService =
        servicio(baseUrl, clienteEft(baseUrl, credencial))

    internal fun clienteEft(
        baseUrl: String,
        credencial: CredencialEft,
        clienteBase: OkHttpClient = OkHttpClient()
    ): OkHttpClient {
        val origen = baseUrl.toHttpUrl()
        require(origen.isHttps && origen.username.isEmpty() && origen.password.isEmpty()) {
            "EFT requiere un origen HTTPS sin credenciales en la URL."
        }
        return clienteBase.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor { chain ->
                val solicitud = chain.request()
                val destino = solicitud.url
                if (!destino.isHttps || destino.host != origen.host || destino.port != origen.port) {
                    throw IOException("La solicitud no pertenece al origen HTTPS de EFT.")
                }
                val token = credencial.leer() ?: throw CredencialEftRequeridaException()
                val respuesta = chain.proceed(solicitud.newBuilder().header("X-Kaiju-Token", token).build())
                if (respuesta.code == 401 || respuesta.code == 403) credencial.invalidarSiCoincide(token)
                respuesta
            }
            .build()
    }

    private fun servicio(baseUrl: String, http: OkHttpClient): ProductoApiService = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ProductoApiService::class.java)
}
