package dev.xeroneon.authx.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.components.VaultMark
import dev.xeroneon.authx.ui.theme.vaultBackground

@Composable
fun UnlockScreen(controller: AuthXController) {
    var passphrase by remember { mutableStateOf("") }
    val activity = LocalContext.current as? FragmentActivity
    val offerBiometric = controller.biometricOffer
    var autoPrompted by remember { mutableStateOf(false) }

    fun submit() {
        if (controller.busy || passphrase.isEmpty()) return
        controller.unlock(passphrase)
    }

    // Offer the system prompt as soon as the lock screen appears when biometrics are enrolled.
    LaunchedEffect(offerBiometric, activity) {
        if (offerBiometric && activity != null && !autoPrompted && !controller.busy) {
            autoPrompted = true
            controller.unlockBiometric(activity)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .vaultBackground()
            .systemBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 48.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(34.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(34.dp)),
                contentAlignment = Alignment.Center,
            ) {
                VaultMark(Modifier.size(66.dp))
            }
            Text(
                text = "AuthX",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                text = if (offerBiometric) {
                    "Vault locked · unlock with biometrics or your passphrase"
                } else {
                    "Vault locked · enter your passphrase"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)),
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
            ) {
                Column(Modifier.padding(18.dp)) {
                    if (offerBiometric && activity != null) {
                        OutlinedButton(
                            onClick = { controller.unlockBiometric(activity) },
                            enabled = !controller.busy,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Glyph(GlyphKind.Fingerprint, tint = MaterialTheme.colorScheme.primary, size = 22.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Unlock with biometrics")
                        }
                        Text(
                            text = "or enter your passphrase",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp),
                        )
                    }
                    PasswordField(
                        value = passphrase,
                        onValueChange = { passphrase = it; controller.clearAuthError() },
                        label = "Passphrase",
                        enabled = !controller.busy,
                        imeAction = ImeAction.Done,
                        onDone = { submit() },
                        modifier = Modifier.fillMaxWidth().padding(top = if (offerBiometric) 8.dp else 4.dp),
                    )
                    val error = controller.authError
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                    Button(
                        onClick = { submit() },
                        enabled = !controller.busy && passphrase.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(52.dp),
                    ) {
                        if (controller.busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Unlock")
                        }
                    }
                }
            }

            Text(
                text = "Codes are decrypted on this device only — no account, no server, no network permission.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 22.dp),
            )
        }
    }
}
