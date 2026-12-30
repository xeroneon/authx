package dev.xeroneon.authx.autofill

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.core.UnlockedVault
import dev.xeroneon.authx.core.VaultManager
import dev.xeroneon.authx.platform.BiometricVault
import dev.xeroneon.authx.ui.components.AxButton
import dev.xeroneon.authx.ui.components.AxInkStrip
import dev.xeroneon.authx.ui.components.AxMonoFooter
import dev.xeroneon.authx.ui.components.AxOutlineButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PaperMasthead
import dev.xeroneon.authx.ui.components.PaperTicket
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.theme.ApplySystemBars
import dev.xeroneon.authx.ui.theme.AuthXTheme
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.ThemeStore
import dev.xeroneon.authx.ui.theme.axField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Autofill authentication activity: launched by the system when the AutofillService offered
 * an "Unlock AuthX" dataset while the vault was locked. Unlocks with passphrase or biometrics,
 * builds the FillResponse with the account datasets, returns it via
 * [AutofillManager.EXTRA_AUTHENTICATION_RESULT] and closes the vault again (nothing is kept in
 * memory and the process-wide session stays locked).
 */
class AutofillAuthActivity : FragmentActivity() {

    private lateinit var manager: VaultManager
    private lateinit var biometric: BiometricVault
    private lateinit var fieldIds: List<AutofillId>
    private var appLabel: String? = null

    private var busy by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        manager = VaultManager(File(filesDir, "vault/authx.vault"))
        biometric = BiometricVault(this)
        fieldIds = intent.getParcelableArrayListExtra<AutofillId>(EXTRA_FIELD_IDS) ?: emptyList()
        appLabel = intent.getStringExtra(EXTRA_APP_LABEL)
        if (!manager.exists() || fieldIds.isEmpty()) {
            cancel()
            return
        }
        setContent {
            AuthXTheme(
                mode = ThemeStore.themeMode(this),
                dynamicAccent = ThemeStore.dynamicAccentEnabled(this),
            ) {
                val colors = LocalAx.current
                ApplySystemBars(colors.dark)
                AutofillUnlockScreen()
            }
        }
    }

    @Composable
    private fun AutofillUnlockScreen() {
        var passphrase by remember { mutableStateOf("") }
        val biometricOffer = remember { biometric.isEnrolled() && biometric.supported() }
        var autoPrompted by remember { mutableStateOf(false) }
        val colors = LocalAx.current
        BackHandler { if (!busy) cancel() }
        LaunchedEffect(biometricOffer) {
            if (biometricOffer && !autoPrompted && !busy) {
                autoPrompted = true
                unlockWithBiometric()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .axField(colors)
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 24.dp),
        ) {
            PaperMasthead(
                tileSize = 62.dp,
                wordSize = 46.sp,
                tagline = "AUTOFILL / LOCAL ONLY",
            )
            Spacer(Modifier.height(12.dp))
            AxInkStrip(text = "Unlock AuthX / autofill request")

            Text(
                text = "UNLOCK AUTHX TO AUTOFILL",
                style = AxTypography.headlineMedium,
                color = colors.text,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                text = appLabel?.let { "Verify it's you to fill a one-time code in $it." }
                    ?: "Verify it's you to fill a one-time code.",
                style = AxTypography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.padding(top = 6.dp),
            )

            Spacer(Modifier.height(16.dp))
            PaperTicket(sticker = "AUTOFILL") {
                if (biometricOffer) {
                    AxOutlineButton(
                        label = "Unlock with biometrics",
                        icon = GlyphKind.Fingerprint,
                        enabled = !busy,
                        onClick = { unlockWithBiometric() },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f).height(1.dp).background(colors.borderStrong))
                        Text(
                            text = "OR",
                            style = AxTypography.labelSmall,
                            color = colors.textMuted,
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                        Box(Modifier.weight(1f).height(1.dp).background(colors.borderStrong))
                    }
                }
                PasswordField(
                    value = passphrase,
                    onValueChange = { passphrase = it; error = null },
                    label = "Passphrase",
                    enabled = !busy,
                    imeAction = ImeAction.Done,
                    onDone = { if (passphrase.isNotEmpty() && !busy) unlockWithPassphrase(passphrase) },
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Text(
                        text = it,
                        style = AxTypography.bodySmall,
                        color = colors.danger,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                }
                AxButton(
                    label = "Unlock",
                    onClick = { unlockWithPassphrase(passphrase) },
                    enabled = !busy && passphrase.isNotEmpty(),
                    loading = busy,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }

            TextButton(
                onClick = { if (!busy) cancel() },
                enabled = !busy,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
            ) {
                Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted)
            }
            Spacer(Modifier.height(12.dp))
            AxMonoFooter(
                left = "AuthX v${BuildConfig.VERSION_NAME} / Android Keystore",
                right = "No telemetry",
            )
        }
    }

    private fun unlockWithPassphrase(passphrase: String) {
        if (busy) return
        busy = true
        error = null
        lifecycleScope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.unlock(passphrase) } }
            busy = false
            result.onSuccess { vault -> finishWithVault(vault) }
                .onFailure { error = "Wrong passphrase or damaged vault" }
        }
    }

    private fun unlockWithBiometric() {
        if (busy) return
        error = null
        biometric.unlock(
            activity = this,
            vaultSalt = manager.currentKdfSalt(),
            onSuccess = { dek ->
                busy = true
                lifecycleScope.launch {
                    val result = withContext(Dispatchers.Default) { runCatching { manager.unlockWithDek(dek) } }
                    busy = false
                    result.onSuccess { vault -> finishWithVault(vault) }
                        .onFailure {
                            biometric.invalidate()
                            error = "Use your passphrase"
                        }
                }
            },
            onError = { message, _ -> if (message != null) error = message },
        )
    }

    private fun finishWithVault(vault: UnlockedVault) {
        try {
            val response = AutofillResponses.build(this, vault.payload.accounts, fieldIds, appLabel)
            if (response == null) {
                setResult(RESULT_CANCELED)
            } else {
                setResult(RESULT_OK, Intent().putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT, response))
            }
        } finally {
            vault.close()
            finish()
        }
    }

    private fun cancel() {
        setResult(RESULT_CANCELED)
        finish()
    }

    companion object {
        const val EXTRA_FIELD_IDS = "dev.xeroneon.authx.extra.AUTOFILL_FIELD_IDS"
        const val EXTRA_APP_LABEL = "dev.xeroneon.authx.extra.AUTOFILL_APP_LABEL"
    }
}
