package com.example.appkaiju_grupo5

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import com.example.appkaiju_grupo5.data.remote.CredencialEft
import com.example.appkaiju_grupo5.ui.screens.ConfigurarCredencialEftDialog
import com.example.appkaiju_grupo5.ui.theme.AppKaiju_Grupo5Theme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = KaijuApplicationJvm::class, qualifiers = "w420dp-h860dp")
class CredencialEftUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun abrirEntrada() {
        compose.onNodeWithText("Ver productos").performScrollTo().performClick()
        compose.onNodeWithText("Consultar servidor").performClick()
        compose.onNodeWithTag("eft_token_entrada").assertIsDisplayed()
    }

    @Test fun pideUnaEntradaOcultaAntesDeConsultarYRechazaUnFormatoInvalido() {
        abrirEntrada()
        compose.onNodeWithTag("eft_token_entrada")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
            .performTextInput("corto")
        compose.onNodeWithText("Conectar").performClick()
        compose.onNodeWithText("Usa entre 32 y 128 caracteres: letras, números, guion o guion bajo.").assertIsDisplayed()
    }

    @Test fun noRestauraLaEntradaDelTokenAlRecrearLaActividad() {
        abrirEntrada()
        compose.onNodeWithTag("eft_token_entrada").performTextInput("borrador_privado")
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("eft_token_entrada")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        compose.onNodeWithText("Conectar").assertIsNotEnabled()
    }

    @Test fun entradaValidaSeEntregaAlAlmacenEnMemoriaYSeLimpiaElCampo() {
        val credencial = CredencialEft()
        compose.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                AppKaiju_Grupo5Theme {
                    ConfigurarCredencialEftDialog(true, credencial::configurar, {})
                }
            }
        }
        compose.onNodeWithTag("eft_token_entrada").performTextInput("A".repeat(32))
        compose.onNodeWithText("Conectar").performClick()
        compose.runOnIdle { assertTrue(credencial.configurada.value) }
        compose.onNodeWithTag("eft_token_entrada")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }
}
