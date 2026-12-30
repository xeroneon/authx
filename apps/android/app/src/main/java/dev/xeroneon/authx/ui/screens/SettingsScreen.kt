package dev.xeroneon.authx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.BuildConfig
import dev.xeroneon.authx.ImportStage
import dev.xeroneon.authx.core.Appearance
import dev.xeroneon.authx.core.BackupHealth
import dev.xeroneon.authx.core.ImportKind
import dev.xeroneon.authx.core.KeystoreProtection
import dev.xeroneon.authx.core.KeystoreSecurity
import dev.xeroneon.authx.core.PrivacyMode
import dev.xeroneon.authx.ui.components.AxBusyLine
import dev.xeroneon.authx.ui.components.AxRowDivider
import dev.xeroneon.authx.ui.components.AxSectionCard
import dev.xeroneon.authx.ui.components.AxTag
import dev.xeroneon.authx.ui.components.Glyph
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PaperHeaderRule
import dev.xeroneon.authx.ui.components.PaperScreenHeader
import dev.xeroneon.authx.ui.components.PasswordField
import dev.xeroneon.authx.ui.components.PillToggle
import dev.xeroneon.authx.ui.theme.AxCut
import dev.xeroneon.authx.ui.theme.AxCutSmall
import dev.xeroneon.authx.ui.theme.AxCutTiny
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axField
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
    val colors = LocalAx.current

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
            .axField(colors)
            .systemBarsPadding(),
    ) {
        PaperScreenHeader(
            title = "Settings",
            subtitle = "${controller.accounts.size} ACCOUNT${if (controller.accounts.size == 1) "" else "S"} / UNLOCKED / PAPER SIGNAL",
            onBack = { controller.closeSettings() },
        )
        PaperHeaderRule()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 13.dp)
                .padding(top = 10.dp, bottom = 16.dp),
        ) {
            controller.notice?.let { NoticeCard(text = it, isError = false) }
            controller.transferError?.let { NoticeCard(text = it, isError = true) }
            controller.busyLabel?.let { label -> AxBusyLine(label) }

            AxSectionCard("Security", modifier = Modifier.padding(top = if (controller.notice == null && controller.transferError == null && controller.busyLabel == null) 0.dp else 8.dp)) {
                val biometricOn = controller.biometricEnrolled && controller.biometricAvailable
                ActionRow(
                    title = "Biometric unlock",
                    subtitle = when {
                        biometricOn -> "On — tap to turn off"
                        controller.biometricEnrolled -> "On, but unavailable right now — tap to turn off"
                        !controller.biometricAvailable -> "Not available — needs a screen lock (PIN, pattern, password or biometrics)"
                        else -> "Off — unlock with fingerprint, face or your screen lock instead of the passphrase"
                    },
                    onClick = {
                        if (controller.biometricEnrolled) {
                            controller.disableBiometric()
                        } else if (activity != null) {
                            controller.enrollBiometric(activity)
                        }
                    },
                    enabled = controller.busyLabel == null && (controller.biometricAvailable || controller.biometricEnrolled),
                    trailing = {
                        AxTag(
                            text = if (biometricOn) "On" else "Off",
                            accent = biometricOn,
                        )
                    },
                )
                AxRowDivider()
                InfoRow(
                    title = "Keystore key protection",
                    subtitle = KeystoreProtection.settingsSubtitle(controller.keystoreSecurity, controller.biometricEnrolled),
                    trailing = {
                        AxTag(
                            text = when {
                                !controller.biometricEnrolled -> "Off"
                                else -> controller.keystoreSecurity?.name ?: "Unknown"
                            },
                        )
                    },
                )
                AxRowDivider()
                Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp)) {
                    Text("Auto-lock after leaving the app", style = AxTypography.titleSmall, color = colors.text)
                    PillToggle(
                        options = listOf("Immediately", "15 s", "1 min"),
                        selectedIndex = when {
                            controller.lockDelaySeconds <= 0 -> 0
                            controller.lockDelaySeconds <= 15 -> 1
                            else -> 2
                        },
                        onSelect = { index -> controller.setLockDelay(listOf(0, 15, 60)[index]) },
                        enabled = controller.busyLabel == null,
                        modifier = Modifier.padding(top = 7.dp),
                    )
                    Text(
                        text = "During a delay the vault key stays in memory while the app is in the background. Immediately is the most private.",
                        style = AxTypography.bodySmall,
                        color = colors.textSubtle,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                AxRowDivider()
                ActionRow(
                    title = "Change passphrase",
                    subtitle = "Re-wraps the vault key with a new passphrase (biometric unlock turns off)",
                    onClick = { openChangeDialog() },
                    enabled = controller.busyLabel == null,
                )
            }

            AxSectionCard("Appearance", modifier = Modifier.padding(top = 9.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp)) {
                    Text("Theme", style = AxTypography.titleSmall, color = colors.text)
                    Text(
                        text = Appearance.THEME_SUBTITLE,
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    PillToggle(
                        options = Appearance.ThemeMode.entries.map { it.label },
                        selectedIndex = Appearance.ThemeMode.entries.indexOf(controller.themeMode),
                        onSelect = { index -> controller.updateThemeMode(Appearance.ThemeMode.entries[index]) },
                        modifier = Modifier.padding(top = 9.dp),
                    )
                }
                AxRowDivider()
                SwitchRow(
                    title = "Material You accent",
                    subtitle = Appearance.dynamicAccentSubtitle(
                        supported = controller.dynamicAccentSupported,
                        enabled = controller.dynamicAccent,
                    ),
                    checked = controller.dynamicAccent,
                    enabled = controller.dynamicAccentSupported,
                    onCheckedChange = { controller.setDynamicAccentEnabled(it) },
                )
                AxRowDivider()
                SwitchRow(
                    title = "Privacy screen",
                    subtitle = PrivacyMode.settingsSubtitle(controller.privacyScreen),
                    checked = controller.privacyScreen,
                    enabled = true,
                    onCheckedChange = { controller.setPrivacyScreenEnabled(it) },
                )
            }

            AxSectionCard("Backup", modifier = Modifier.padding(top = 9.dp)) {
                InfoRow(
                    title = "Backup health",
                    subtitle = BackupHealth.status(controller.lastBackupAt, System.currentTimeMillis()),
                )
                AxRowDivider()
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
                AxRowDivider()
                ActionRow(
                    title = "Export plain text (otpauth)",
                    subtitle = "Unencrypted — anyone who gets the file has your secrets",
                    onClick = { showPlainConfirm = true },
                    enabled = controller.busyLabel == null,
                    danger = true,
                )
            }

            AxSectionCard("Restore", modifier = Modifier.padding(top = 9.dp)) {
                ActionRow(
                    title = "Import file",
                    subtitle = "AuthX backup, Ente Auth, Aegis/2FAS plain JSON, Google Authenticator, or otpauth:// text",
                    onClick = {
                        controller.beginExternalFlow()
                        openFileLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = controller.busyLabel == null,
                )
            }

            AxSectionCard("About", modifier = Modifier.padding(top = 9.dp)) {
                ActionRow(
                    title = "About & licenses",
                    subtitle = "AuthX ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) · license, credits and source links",
                    onClick = { controller.openAbout() },
                    enabled = controller.busyLabel == null,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 3.dp, end = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).background(colors.signal))
                Text(
                    text = "LOCAL-ONLY VAULT / NO INTERNET PERMISSION / NO. 001",
                    style = AxTypography.labelSmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(start = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Codes never leave this device except in files you export.",
                style = AxTypography.bodySmall,
                color = colors.textSubtle,
                modifier = Modifier.padding(top = 4.dp, start = 3.dp, end = 3.dp, bottom = 4.dp),
            )
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            shape = AxCut,
            containerColor = colors.surface,
            titleContentColor = colors.text,
            textContentColor = colors.textMuted,
            title = { Text("Encrypt backup", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(
                        text = "Choose a passphrase for this backup file. You'll need it to restore the backup on this or another device.",
                        style = AxTypography.bodyMedium,
                        color = colors.textMuted,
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
                            style = AxTypography.bodySmall,
                            color = colors.danger,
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
                }) { Text("Continue", style = AxTypography.labelLarge, color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted)
                }
            },
        )
    }

    if (showPlainConfirm) {
        AlertDialog(
            onDismissRequest = { showPlainConfirm = false },
            shape = AxCut,
            containerColor = colors.surface,
            titleContentColor = colors.text,
            textContentColor = colors.textMuted,
            title = { Text("Export unencrypted?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "This writes every secret to a plain text file (otpauth:// lines). Anyone who can read the file can generate your codes. Delete it as soon as you have imported it somewhere safe.",
                    style = AxTypography.bodyMedium,
                    color = colors.textMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPlainConfirm = false
                    controller.beginExternalFlow()
                    createPlainLauncher.launch("authx-codes-${stamp()}.txt")
                }) { Text("Export plain text", style = AxTypography.labelLarge, color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showPlainConfirm = false }) {
                    Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted)
                }
            },
        )
    }

    if (showChangeDialog) {
        AlertDialog(
            onDismissRequest = { if (controller.busyLabel == null) showChangeDialog = false },
            shape = AxCut,
            containerColor = colors.surface,
            titleContentColor = colors.text,
            textContentColor = colors.textMuted,
            title = { Text("Change passphrase", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(
                        text = "Enter your current passphrase, then choose a new one (at least 8 characters).",
                        style = AxTypography.bodyMedium,
                        color = colors.textMuted,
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
                            style = AxTypography.bodySmall,
                            color = colors.danger,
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
                ) { Text("Change", style = AxTypography.labelLarge, color = colors.accent) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showChangeDialog = false },
                    enabled = controller.busyLabel == null,
                ) { Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted) }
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
            shape = AxCut,
            containerColor = colors.surface,
            titleContentColor = colors.text,
            textContentColor = colors.textMuted,
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(body, style = AxTypography.bodyMedium, color = colors.textMuted)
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
                            style = AxTypography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { controller.submitImportPassphrase(passphrase) },
                    enabled = passphrase.isNotEmpty() && controller.busyLabel == null,
                ) { Text("Import", style = AxTypography.labelLarge, color = colors.accent) }
            },
            dismissButton = {
                TextButton(
                    onClick = { controller.cancelImportPassphrase() },
                    enabled = controller.busyLabel == null,
                ) { Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted) }
            },
        )
    }
}

@Composable
private fun NoticeCard(text: String, isError: Boolean) {
    val colors = LocalAx.current
    Surface(
        shape = AxCutSmall,
        color = if (isError) colors.dangerSoft else colors.surface,
        border = BorderStroke(1.dp, if (isError) colors.danger.copy(alpha = 0.55f) else colors.borderStrong),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(3.dp).height(18.dp).background(if (isError) colors.danger else colors.signal))
            Text(
                text = text,
                style = AxTypography.bodySmall,
                color = colors.text,
                modifier = Modifier.padding(start = 9.dp),
            )
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean,
    danger: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalAx.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = AxTypography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = when {
                    !enabled -> colors.textSubtle
                    danger -> colors.danger
                    else -> colors.text
                },
            )
            Text(
                text = subtitle,
                style = AxTypography.bodySmall,
                color = if (enabled) colors.textMuted else colors.textSubtle,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) {
            trailing()
        } else {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(AxCutTiny)
                    .background(if (danger) colors.danger else colors.slab),
                contentAlignment = Alignment.Center,
            ) {
                Glyph(GlyphKind.ChevronRight, tint = if (danger) colors.surface else colors.signal, size = 12.dp)
            }
        }
    }
}

@Composable
private fun InfoRow(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) {
    val colors = LocalAx.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = AxTypography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = colors.text,
            )
            Text(
                text = subtitle,
                style = AxTypography.bodySmall,
                color = colors.textMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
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
    val colors = LocalAx.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = AxTypography.titleSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = if (enabled) colors.text else colors.textSubtle,
            )
            Text(
                text = subtitle,
                style = AxTypography.bodySmall,
                color = if (enabled) colors.textMuted else colors.textSubtle,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        PaperSwitch(checked = checked, enabled = enabled)
    }
}

@Composable
private fun PaperSwitch(checked: Boolean, enabled: Boolean) {
    val colors = LocalAx.current
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(AxCutTiny)
            .background(if (checked && enabled) colors.signal else colors.surface)
            .border(1.3.dp, if (enabled) colors.borderStrong else colors.border, AxCutTiny)
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = if (checked) 17.dp else 0.dp)
                .size(15.dp)
                .background(
                    when {
                        !enabled -> colors.textSubtle.copy(alpha = 0.55f)
                        checked -> colors.slab
                        else -> colors.textMuted
                    },
                ),
        )
    }
}
