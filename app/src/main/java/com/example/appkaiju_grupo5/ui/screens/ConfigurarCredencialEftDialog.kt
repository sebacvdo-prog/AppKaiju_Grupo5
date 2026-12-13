package com.example.appkaiju_grupo5.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

@Composable
internal fun ConfigurarCredencialEftDialog(
    habilitado: Boolean,
    onGuardar: (String) -> Boolean,
    onDismiss: () -> Unit,
    rechazada: Boolean = false
) {
    // No usar rememberSaveable ni TextFieldState con un Saver para esta entrada.
    var entrada by remember { mutableStateOf("") }
    var invalida by remember { mutableStateOf(false) }
    val cerrar = { entrada = ""; onDismiss() }
    AlertDialog(
        onDismissRequest = { if (habilitado) cerrar() },
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false, securePolicy = SecureFlagPolicy.SecureOn),
        title = { Text("Credencial de AppKaiju EFT") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (rechazada) Text("El servidor rechazó la credencial. Introdúcela nuevamente.")
                Text("Introduce la credencial de demostración. Se pedirá nuevamente al reiniciar la aplicación.")
                OutlinedTextField(
                    value = entrada,
                    onValueChange = { entrada = it; invalida = false },
                    label = { Text("Token de acceso") },
                    singleLine = true,
                    enabled = habilitado,
                    isError = invalida,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.testTag("eft_token_entrada")
                )
                if (invalida) Text("Usa entre 32 y 128 caracteres: letras, números, guion o guion bajo.")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (onGuardar(entrada)) entrada = "" else invalida = true
            }, enabled = habilitado && entrada.isNotEmpty()) { Text("Conectar") }
        },
        dismissButton = { TextButton(cerrar, enabled = habilitado) { Text("Cancelar") } }
    )
}
