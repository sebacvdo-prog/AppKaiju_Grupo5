package com.example.appkaiju_grupo5

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KaijuApplication::class)
class ConfiguracionVarianteTest {
    @Test fun conservaElDestinoYElAislamientoDeCadaVarianteSinCamposBuildConfigSecretos() {
        val app = RuntimeEnvironment.getApplication() as KaijuApplication
        assertTrue(BuildConfig::class.java.declaredFields.none {
            it.name.contains("TOKEN", true) || it.name.contains("PASSWORD", true)
        })
        when (BuildConfig.BUILD_TYPE) {
            "eftRelease" -> {
                assertTrue(BuildConfig.IS_EFT)
                assertEquals("com.example.appkaiju_grupo5.eft", BuildConfig.APPLICATION_ID)
                assertEquals("AppKaiju EFT", app.getString(R.string.app_name))
                assertEquals("https://appkaiju-backend-production.up.railway.app/", app.getString(R.string.kaiju_api_base_url))
                assertTrue(app.getString(R.string.kaiju_api_token).isEmpty())
                assertNotNull(app.credencialEft)
                assertFalse(app.credencialEft!!.configurada.value)
            }
            "debug" -> {
                assertFalse(BuildConfig.IS_EFT)
                assertEquals("com.example.appkaiju_grupo5", BuildConfig.APPLICATION_ID)
                assertEquals("http://10.0.2.2:8080/", app.getString(R.string.kaiju_api_base_url))
                assertTrue(app.getString(R.string.kaiju_api_token).isEmpty())
                assertNull(app.credencialEft)
            }
            "demoRelease" -> {
                assertFalse(BuildConfig.IS_EFT)
                assertEquals("com.example.appkaiju_grupo5.demo", BuildConfig.APPLICATION_ID)
                assertEquals("https://localhost:8443/", app.getString(R.string.kaiju_api_base_url))
                assertTrue(app.getString(R.string.kaiju_api_token).isEmpty())
                assertNull(app.credencialEft)
            }
            else -> {
                assertFalse(BuildConfig.IS_EFT)
                assertNull(app.credencialEft)
            }
        }
    }
}
