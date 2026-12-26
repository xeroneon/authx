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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.ImportStage
import dev.xeroneon.authx.core.ImportKind
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PasswordField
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

    fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())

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
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphButton(GlyphKind.Back, "Back", onClick = { controller.closeSettings() })
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 2.dp),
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

            SectionLabel("Backup")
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
                subtitle = "AuthX backup, Ente Auth encrypted export, or otpauth:// text export",
                onClick = {
                    controller.beginExternalFlow()
                    openFileLauncher.launch(arrayOf("*/*"))
                },
                enabled = controller.busyLabel == null,
            )

            SectionLabel("About")
            Text(
                text = "AuthX ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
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
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 10.dp, start = 4.dp),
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
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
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
