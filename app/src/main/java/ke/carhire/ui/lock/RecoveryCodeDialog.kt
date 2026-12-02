package ke.carhire.ui.lock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy

@Composable
fun RecoveryCodeDialog(code: String, onSaved: () -> Unit) {
    var saved by remember(code) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOn,
            ),
        title = { Text("Save your recovery code") },
        text = {
            Column {
                Text(
                    "Store this code outside this app, such as in a password manager or a safe place on paper. It works once and replaces any earlier recovery code. It is not a backup passphrase."
                )
                Text(code, style = MaterialTheme.typography.titleMedium)
                Row {
                    Checkbox(
                        checked = saved,
                        onCheckedChange = { saved = it },
                        modifier =
                            Modifier.semantics {
                                contentDescription = "I saved this code somewhere safe"
                            },
                    )
                    Text("I saved this code somewhere safe")
                }
            }
        },
        confirmButton = { TextButton(enabled = saved, onClick = onSaved) { Text("Done") } },
    )
}
