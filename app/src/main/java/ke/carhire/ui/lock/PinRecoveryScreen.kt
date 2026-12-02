package ke.carhire.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ke.carhire.security.Vault
import ke.carhire.ui.components.ErrorText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PinRecoveryScreen(
    activity: FragmentActivity,
    vault: Vault,
    onBack: () -> Unit,
    onRecovered: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var replacement by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun validPin(): Boolean {
        error =
            when {
                !pin.matches(Regex("\\d{6,12}")) -> "PIN must contain 6 to 12 digits"
                pin != confirmation -> "PINs do not match"
                else -> ""
            }
        return error.isEmpty()
    }
    fun reset(biometric: Boolean) {
        scope.launch {
            busy = true
            try {
                replacement =
                    withContext(Dispatchers.IO) {
                        if (biometric) vault.setPinAndRotateRecoveryCode(pin)
                        else vault.recoverPin(code, pin)
                    }
                code = ""
                pin = ""
                confirmation = ""
            } catch (e: Exception) {
                error = e.message ?: "Unable to reset PIN; no success confirmed"
            } finally {
                busy = false
            }
        }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Recover your PIN", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Verify your biometrics or use your latest saved recovery code. Your business records and attachments will be kept."
        )
        if (!vault.hasRecoveryCode())
            Text(
                "No recovery code has been set up on this device. Biometric verification is required. If unavailable, there is no non-destructive in-app reset."
            )
        OutlinedTextField(
            code,
            { code = it.take(64) },
            label = { Text("Recovery code") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        OutlinedTextField(
            pin,
            { pin = it.take(12) },
            label = { Text("New PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        OutlinedTextField(
            confirmation,
            { confirmation = it.take(12) },
            label = { Text("Confirm new PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
        )
        ErrorText(error)
        Button(enabled = !busy && code.isNotBlank(), onClick = { if (validPin()) reset(false) }) {
            Text("Reset PIN with recovery code")
        }
        if (
            BiometricManager.from(activity)
                .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        ) {
            OutlinedButton(
                enabled = !busy,
                onClick = {
                    if (validPin()) {
                        busy = true
                        BiometricPrompt(
                                activity,
                                ContextCompat.getMainExecutor(activity),
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(
                                        result: BiometricPrompt.AuthenticationResult
                                    ) {
                                        reset(true)
                                    }

                                    override fun onAuthenticationError(
                                        code: Int,
                                        text: CharSequence,
                                    ) {
                                        busy = false
                                        error = text.toString()
                                    }
                                },
                            )
                            .authenticate(
                                BiometricPrompt.PromptInfo.Builder()
                                    .setTitle("Verify identity to reset PIN")
                                    .setAllowedAuthenticators(
                                        BiometricManager.Authenticators.BIOMETRIC_STRONG
                                    )
                                    .setNegativeButtonText("Cancel")
                                    .build()
                            )
                    }
                },
            ) {
                Text("Verify biometrics and reset PIN")
            }
        }
        TextButton(enabled = !busy, onClick = onBack) { Text("Back to unlock") }
    }
    replacement?.let { RecoveryCodeDialog(it, onRecovered) }
}
