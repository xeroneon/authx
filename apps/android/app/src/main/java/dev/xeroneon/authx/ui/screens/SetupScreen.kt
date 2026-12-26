package dev.xeroneon.authx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.components.VaultMark

private const val MIN_PASSPHRASE_LENGTH = 8

@Composable
fun SetupScreen(controller: AuthXController) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (controller.busy) return
        localError = when {
            passphrase.length < MIN_PASSPHRASE_LENGTH -> "Use at least $MIN_PASSPHRASE_LENGTH characters"
            confirm != passphrase -> "Passphrases don't match"
            else -> null
        }
        if (localError == null) controller.createVault(passphrase)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp)
            .padding(top = 40.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VaultMark(Modifier.size(84.dp))
        Text(
            text = "AuthX",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            text = "Create your vault",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = "Choose a passphrase that encrypts every code on this device. It never leaves the phone, and there is no recovery if you forget it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
        PasswordField(
            value = passphrase,
            onValueChange = { passphrase = it; localError = null; controller.clearAuthError() },
            label = "Passphrase",
            enabled = !controller.busy,
            modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
        )
        PasswordField(
            value = confirm,
            onValueChange = { confirm = it; localError = null; controller.clearAuthError() },
            label = "Confirm passphrase",
            enabled = !controller.busy,
            imeAction = ImeAction.Done,
            onDone = { submit() },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        val error = localError ?: controller.authError
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { submit() },
            enabled = !controller.busy,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (controller.busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text("Create vault")
            }
        }
    }
}
