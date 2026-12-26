package dev.xeroneon.authx.autofill

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.view.autofill.AutofillId
import android.view.autofill.AutofillManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.xeroneon.authx.core.UnlockedVault
import dev.xeroneon.authx.core.VaultManager
import dev.xeroneon.authx.platform.BiometricVault
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.components.VaultMark
import dev.xeroneon.authx.ui.theme.AuthXTheme
import dev.xeroneon.authx.ui.theme.ThemeStore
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
            AuthXTheme(dynamicColor = ThemeStore.dynamicColorEnabled(this)) {
                AutofillUnlockScreen()
            }
        }
    }

    @Composable
    private fun AutofillUnlockScreen() {
        var passphrase by remember { mutableStateOf("") }
        val biometricOffer = remember { biometric.isEnrolled() && biometric.supported() }
        var autoPrompted by remember { mutableStateOf(false) }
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
                .background(MaterialTheme.colorScheme.background)
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp)
                .padding(top = 56.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VaultMark(Modifier.size(72.dp))
            Text(
                text = "Unlock AuthX to autofill",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                text = appLabel?.let { "Verify it's you to fill a one-time code in $it." }
                    ?: "Verify it's you to fill a one-time code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (biometricOffer) {
                OutlinedButton(
                    onClick = { unlockWithBiometric() },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp).height(52.dp),
                ) {
                    Glyph(GlyphKind.Fingerprint, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Unlock with biometrics")
                }
                Text(
                    text = "or enter your passphrase",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            PasswordField(
                value = passphrase,
                onValueChange = { passphrase = it; error = null },
                label = "Passphrase",
                enabled = !busy,
                imeAction = ImeAction.Done,
                onDone = { if (passphrase.isNotEmpty() && !busy) unlockWithPassphrase(passphrase) },
                modifier = Modifier.fillMaxWidth().padding(top = if (biometricOffer) 10.dp else 28.dp),
            )
            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                )
            }
            Button(
                onClick = { unlockWithPassphrase(passphrase) },
                enabled = !busy && passphrase.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(52.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Unlock")
                }
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                TextButton(onClick = { if (!busy) cancel() }, enabled = !busy) {
                    Text("Cancel")
                }
            }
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
