package dev.xeroneon.authx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.ui.components.AxButton
import dev.xeroneon.authx.ui.components.AxInkStrip
import dev.xeroneon.authx.ui.components.AxMonoFooter
import dev.xeroneon.authx.ui.components.AxOutlineButton
import dev.xeroneon.authx.ui.components.AxProofCard
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PaperMasthead
import dev.xeroneon.authx.ui.components.PaperTicket
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.theme.AxDisplay
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axField

@Composable
fun UnlockScreen(controller: AuthXController) {
    var passphrase by remember { mutableStateOf("") }
    val activity = LocalContext.current as? FragmentActivity
    val offerBiometric = controller.biometricOffer
    var autoPrompted by remember { mutableStateOf(false) }
    val colors = LocalAx.current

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
                PaperMasthead(tileSize = 70.dp, wordSize = 52.sp)

                Spacer(Modifier.height(14.dp))
                AxInkStrip(text = "Vault locked / passphrase required")

                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "UNLOCK",
                        style = AxTypography.displayMedium,
                        color = colors.text,
                        fontFamily = AxDisplay,
                        lineHeight = 44.sp,
                    )
                    Text(
                        text = if (offerBiometric) {
                            "Vault locked — unlock with biometrics or your passphrase."
                        } else {
                            "Vault locked — enter your passphrase."
                        },
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(start = 14.dp, bottom = 4.dp).weight(1f),
                    )
                }

                Spacer(Modifier.height(20.dp))
                PaperTicket(sticker = "LOCAL ONLY") {
                    PasswordField(
                        value = passphrase,
                        onValueChange = { passphrase = it; controller.clearAuthError() },
                        label = "Passphrase",
                        enabled = !controller.busy,
                        imeAction = ImeAction.Done,
                        onDone = { submit() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val error = controller.authError
                    if (error != null) {
                        Text(
                            text = error,
                            style = AxTypography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                    }
                    AxButton(
                        label = "Unlock",
                        onClick = { submit() },
                        enabled = !controller.busy && passphrase.isNotEmpty(),
                        loading = controller.busy,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                    if (offerBiometric && activity != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f).height(1.dp).background(colors.borderStrong))
                            Text(
                                text = "OR",
                                style = AxTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textMuted,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                            Box(Modifier.weight(1f).height(1.dp).background(colors.borderStrong))
                        }
                        AxOutlineButton(
                            label = "Unlock with biometrics",
                            icon = GlyphKind.Fingerprint,
                            enabled = !controller.busy,
                            onClick = { controller.unlockBiometric(activity) },
                        )
                    }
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
