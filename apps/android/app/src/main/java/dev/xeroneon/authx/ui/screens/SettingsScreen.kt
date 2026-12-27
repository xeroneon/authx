package dev.xeroneon.authx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.ImportStage
import dev.xeroneon.authx.core.Appearance
import dev.xeroneon.authx.core.BackupHealth
import dev.xeroneon.authx.core.ImportKind
import dev.xeroneon.authx.core.KeystoreProtection
import dev.xeroneon.authx.core.PrivacyMode
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.components.PillToggle
import dev.xeroneon.authx.ui.theme.vaultBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(controller: AuthXController) {
    BackHandler { controller.closeSettings() }

    var showExportDialog by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportConfirm by remember { mutableStateOf("") }
    var exportDialogError by remember { mutableStateOf<String?>(null) }
    var pendingBackupPassphrase by remember { mutableStateOf("") }
    var showPlainConfirm by remember { mutableStateOf(false) }
    var showChangeDialog by remember { mutableStateOf(false) }
    var curPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var changeError by remember { mutableStateOf<String?>(null) }
    val activity = LocalContext.current as? FragmentActivity

    fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

    fun openChangeDialog() {
        curPass = ""
        newPass = ""
        confirmPass = ""
        changeError = null
        showChangeDialog = true
    }

    fun submitChange() {
        changeError = when {
            newPass.length < 8 -> "Use at least 8 characters"
            confirmPass != newPass -> "Passphrases don't match"
            else -> null
        }
        if (changeError != null) return
        controller.changePassphrase(
            current = curPass,
            new = newPass,
            onError = { message -> changeError = message },
            onDone = {
                showChangeDialog = false
                curPass = ""
                newPass = ""
                confirmPass = ""
            },
        )
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        controller.endExternalFlow()
        val passphrase = pendingBackupPassphrase
        pendingBackupPassphrase = ""
        if (uri != null && passphrase.isNotEmpty()) controller.exportEncryptedBackup(uri, passphrase)
    }
    val createPlainLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        controller.endExternalFlow()
        if (uri != null) controller.exportPlaintext(uri)
    }
    val openFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        controller.endExternalFlow()
        if (uri != null) controller.beginImport(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .vaultBackground()
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(GlyphKind.Back, "Back", onClick = { controller.closeSettings() })
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 6.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            controller.notice?.let { NoticeCard(text = it, isError = false) }
            controller.transferError?.let { NoticeCard(text = it, isError = true) }
            controller.busyLabel?.let { label ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }

            SectionLabel("Security")
            ActionRow(
                title = "Biometric unlock",
                subtitle = when {
                    controller.biometricEnrolled && controller.biometricAvailable ->
                        "On — tap to turn off"
                    controller.biometricEnrolled ->
                        "On, but unavailable right now — tap to turn off"
                    !controller.biometricAvailable ->
                        "Not available — needs a screen lock (PIN, pattern, password or biometrics)"
                    else ->
                        "Off — unlock with fingerprint, face or your screen lock instead of the passphrase"
                },
                onClick = {
                    if (controller.biometricEnrolled) {
                        controller.disableBiometric()
                    } else if (activity != null) {
                        controller.enrollBiometric(activity)
                    }
                },
                enabled = controller.busyLabel == null && (controller.biometricAvailable || controller.biometricEnrolled),
            )
            InfoRow(
                title = "Keystore key protection",
                subtitle = KeystoreProtection.settingsSubtitle(controller.keystoreSecurity, controller.biometricEnrolled),
            )
            Text(
                text = "Auto-lock after leaving the app",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
            PillToggle(
                options = listOf("Immediately", "15 s", "1 min"),
                selectedIndex = when {
                    controller.lockDelaySeconds <= 0 -> 0
                    controller.lockDelaySeconds <= 15 -> 1
                    else -> 2
                },
                onSelect = { index -> controller.setLockDelay(listOf(0, 15, 60)[index]) },
                enabled = controller.busyLabel == null,
            )
            Text(
                text = "During a delay the vault key stays in memory while the app is in the background. Immediately is the most private.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp),
            )
            ActionRow(
                title = "Change passphrase",
                subtitle = "Re-wraps the vault key with a new passphrase (biometric unlock turns off)",
                onClick = { openChangeDialog() },
                enabled = controller.busyLabel == null,
            )

            SectionLabel("Appearance")
            SwitchRow(
                title = "Material You colors",
                subtitle = Appearance.dynamicColorSubtitle(
                    supported = controller.dynamicColorSupported,
                    enabled = controller.dynamicColor,
                ),
                checked = controller.dynamicColor,
                enabled = controller.dynamicColorSupported,
                onCheckedChange = { controller.setDynamicColorEnabled(it) },
            )
            SwitchRow(
                title = "Privacy screen",
                subtitle = PrivacyMode.settingsSubtitle(controller.privacyScreen),
                checked = controller.privacyScreen,
                enabled = true,
                onCheckedChange = { controller.setPrivacyScreenEnabled(it) },
            )

            SectionLabel("Backup")
            InfoRow(
                title = "Backup health",
                subtitle = BackupHealth.status(controller.lastBackupAt, System.currentTimeMillis()),
            )
            ActionRow(
                title = "Export encrypted backup",
                subtitle = "AES-256-GCM file protected by a backup passphrase you choose",
                onClick = {
                    exportPassphrase = ""
                    exportConfirm = ""
                    exportDialogError = null
                    showExportDialog = true
                },
                enabled = controller.busyLabel == null,
            )
            ActionRow(
                title = "Export plain text (otpauth)",
                subtitle = "Unencrypted — anyone who gets the file has your secrets",
                onClick = { showPlainConfirm = true },
                enabled = controller.busyLabel == null,
            )

            SectionLabel("Restore")
            ActionRow(
                title = "Import file",
                subtitle = "AuthX backup, Ente Auth, Aegis/2FAS plain JSON, Google Authenticator, or otpauth:// text",
                onClick = {
                    controller.beginExternalFlow()
                    openFileLauncher.launch(arrayOf("*/*"))
                },
                enabled = controller.busyLabel == null,
            )

            SectionLabel("About")
            ActionRow(
                title = "About & licenses",
                subtitle = "AuthX ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · license, credits and source links",
                onClick = { controller.openAbout() },
                enabled = controller.busyLabel == null,
            )
            Text(
                text = "Local-only vault · no INTERNET permission · codes never leave this device except in files you export.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Encrypt backup") },
            text = {
                Column {
                    Text(
                        text = "Choose a passphrase for this backup file. You'll need it to restore the backup on this or another device.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    PasswordField(
                        value = exportPassphrase,
                        onValueChange = { exportPassphrase = it; exportDialogError = null },
                        label = "Backup passphrase",
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    PasswordField(
                        value = exportConfirm,
                        onValueChange = { exportConfirm = it; exportDialogError = null },
                        label = "Confirm passphrase",
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    exportDialogError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    exportDialogError = when {
                        exportPassphrase.length < 8 -> "Use at least 8 characters"
                        exportConfirm != exportPassphrase -> "Passphrases don't match"
                        else -> null
                    }
                    if (exportDialogError == null) {
                        pendingBackupPassphrase = exportPassphrase
                        showExportDialog = false
                        controller.beginExternalFlow()
                        createBackupLauncher.launch("authx-backup-${stamp()}.json")
                    }
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showPlainConfirm) {
        AlertDialog(
            onDismissRequest = { showPlainConfirm = false },
            title = { Text("Export unencrypted?") },
            text = {
                Text(
                    "This writes every secret to a plain text file (otpauth:// lines). Anyone who can read the file can generate your codes. Delete it as soon as you have imported it somewhere safe.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPlainConfirm = false
                    controller.beginExternalFlow()
                    createPlainLauncher.launch("authx-codes-${stamp()}.txt")
                }) { Text("Export plain text", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showPlainConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showChangeDialog) {
        AlertDialog(
            onDismissRequest = { if (controller.busyLabel == null) showChangeDialog = false },
            title = { Text("Change passphrase") },
            text = {
                Column {
                    Text(
                        text = "Enter your current passphrase, then choose a new one (at least 8 characters).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    PasswordField(
                        value = curPass,
                        onValueChange = { curPass = it; changeError = null },
                        label = "Current passphrase",
                        enabled = controller.busyLabel == null,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    PasswordField(
                        value = newPass,
                        onValueChange = { newPass = it; changeError = null },
                        label = "New passphrase",
                        enabled = controller.busyLabel == null,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    PasswordField(
                        value = confirmPass,
                        onValueChange = { confirmPass = it; changeError = null },
                        label = "Confirm new passphrase",
                        imeAction = ImeAction.Done,
                        onDone = { submitChange() },
                        enabled = controller.busyLabel == null,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    changeError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { submitChange() },
                    enabled = controller.busyLabel == null &&
                        curPass.isNotEmpty() && newPass.isNotEmpty() && confirmPass.isNotEmpty(),
                ) { Text("Change") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showChangeDialog = false },
                    enabled = controller.busyLabel == null,
                ) { Text("Cancel") }
            },
        )
    }

    val stage = controller.importStage
    if (stage is ImportStage.NeedsPassphrase) {
        var passphrase by remember(stage.kind) { mutableStateOf("") }
        val title = if (stage.kind == ImportKind.EnteEncrypted) "Ente export password" else "Backup passphrase"
        val body = if (stage.kind == ImportKind.EnteEncrypted) {
            "Enter the password you chose when exporting from Ente Auth. Argon2id decryption can take a few seconds."
        } else {
            "Enter the passphrase that protected this AuthX backup."
        }
        AlertDialog(
            onDismissRequest = { controller.cancelImportPassphrase() },
            title = { Text(title) },
            text = {
                Column {
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                    PasswordField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = "Passphrase",
                        imeAction = ImeAction.Done,
                        onDone = { if (passphrase.isNotEmpty()) controller.submitImportPassphrase(passphrase) },
                        enabled = controller.busyLabel == null,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    stage.error?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { controller.submitImportPassphrase(passphrase) },
                    enabled = passphrase.isNotEmpty() && controller.busyLabel == null,
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(
                    onClick = { controller.cancelImportPassphrase() },
                    enabled = controller.busyLabel == null,
                ) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun NoticeCard(text: String, isError: Boolean) {
    val tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 14.dp, start = 4.dp, bottom = 2.dp),
    )
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.70f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
