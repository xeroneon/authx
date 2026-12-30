package dev.xeroneon.authx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.ui.components.AxButton
import dev.xeroneon.authx.ui.components.AxInkStrip
import dev.xeroneon.authx.ui.components.AxMonoFooter
import dev.xeroneon.authx.ui.components.AxProofCard
import dev.xeroneon.authx.ui.components.PaperMasthead
import dev.xeroneon.authx.ui.components.PaperTicket
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axField

private const val MIN_PASSPHRASE_LENGTH = 8

@Composable
fun SetupScreen(controller: AuthXController) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val colors = LocalAx.current

    fun submit() {
        if (controller.busy) return
        localError = when {
            passphrase.length < MIN_PASSPHRASE_LENGTH -> "Use at least $MIN_PASSPHRASE_LENGTH characters"
            confirm != passphrase -> "Passphrases don't match"
            else -> null
        }
        if (localError == null) controller.createVault(passphrase)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .axField(colors)
            .systemBarsPadding()
            .imePadding(),
    ) {
        val minHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minHeight)
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.fillMaxWidth()) {
                PaperMasthead(tileSize = 70.dp, wordSize = 52.sp, tagline = "LOCAL-ONLY / NEW VAULT")

                Spacer(Modifier.height(14.dp))
                AxInkStrip(text = "Create your vault / local only")

                Spacer(Modifier.height(18.dp))
                Text(
                    text = "CREATE VAULT",
                    style = AxTypography.displayMedium,
                    color = colors.text,
                    lineHeight = 44.sp,
                )
                Text(
                    text = "Choose a passphrase that encrypts every code on this device. It never leaves the phone, and there is no recovery if you forget it.",
                    style = AxTypography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(top = 8.dp),
                )

                Spacer(Modifier.height(20.dp))
                PaperTicket(sticker = "LOCAL ONLY") {
                    PasswordField(
                        value = passphrase,
                        onValueChange = { passphrase = it; localError = null; controller.clearAuthError() },
                        label = "Passphrase",
                        enabled = !controller.busy,
                        modifier = Modifier.fillMaxWidth(),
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
                            style = AxTypography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                    }
                    AxButton(
                        label = "Create vault",
                        onClick = { submit() },
                        enabled = !controller.busy,
                        loading = controller.busy,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }

            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(22.dp))
                AxProofCard(
                    text = "Codes are decrypted on this device only — no account, no server, no network permission.",
                )
                Spacer(Modifier.height(12.dp))
                AxMonoFooter(
                    left = "AuthX v${BuildConfig.VERSION_NAME} / Android Keystore",
                    right = "No telemetry",
                )
            }
        }
    }
}
