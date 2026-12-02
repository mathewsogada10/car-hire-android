package ke.carhire.ui.lock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import ke.carhire.security.Vault
import ke.carhire.ui.components.ErrorText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PinRecoverySettings(vault: Vault = Vault(LocalContext.current)) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var code by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var configured by remember { mutableStateOf(vault.hasRecoveryCode()) }
    val scope = rememberCoroutineScope()
    Column {
        Text("PIN recovery", style = MaterialTheme.typography.titleLarge)
        Text(
            if (configured)
                "A recovery code is set up on this device. Generating another invalidates the old code."
            else
                "No recovery code is set up. Generate one now so you can reset a forgotten PIN without losing local data."
        )
        OutlinedTextField(
            pin,
            { pin = it.take(12) },
            label = { Text("Current PIN for recovery setup") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        ErrorText(error)
        Button(
            enabled = !busy && pin.isNotEmpty(),
            onClick = {
                scope.launch {
                    busy = true
                    error = ""
                    try {
                        code = withContext(Dispatchers.IO) { vault.generateRecoveryCode(pin) }
                        configured = true
                    } catch (e: Exception) {
                        error = e.message ?: "Unable to generate recovery code"
                    } finally {
                        pin = ""
                        busy = false
                    }
                }
            },
        ) {
            Text("Generate recovery code")
        }
    }
    code?.let { RecoveryCodeDialog(it) { code = null } }
}
