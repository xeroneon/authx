package dev.xeroneon.authx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.core.CodeFormat
import dev.xeroneon.authx.core.GoogleMigration
import dev.xeroneon.authx.core.OtpAlgorithms
import dev.xeroneon.authx.core.OtpAuthParser
import dev.xeroneon.authx.core.OtpType
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.ui.components.AxButton
import dev.xeroneon.authx.ui.components.AxFieldLabel
import dev.xeroneon.authx.ui.components.AxOutlineButton
import dev.xeroneon.authx.ui.components.GlyphButton
import dev.xeroneon.authx.ui.components.GlyphKind
import dev.xeroneon.authx.ui.components.PaperScreenHeader
import dev.xeroneon.authx.ui.components.PaperTicket
import dev.xeroneon.authx.ui.components.PillToggle
import dev.xeroneon.authx.ui.components.authxFieldColors
import dev.xeroneon.authx.ui.theme.AxCut
import dev.xeroneon.authx.ui.theme.AxCutSmall
import dev.xeroneon.authx.ui.theme.AxTypography
import dev.xeroneon.authx.ui.theme.LocalAx
import dev.xeroneon.authx.ui.theme.axField

private enum class FormMode { Manual, PasteLink }

@Composable
fun AccountFormScreen(controller: AuthXController, account: VaultAccount?) {
    val editing = account != null
    BackHandler { controller.closeForm() }
    var mode by remember { mutableStateOf(FormMode.Manual) }
    var issuer by remember(account?.id) { mutableStateOf(account?.issuer ?: "") }
    var label by remember(account?.id) { mutableStateOf(account?.label ?: "") }
    var folder by remember(account?.id) { mutableStateOf(account?.folder ?: "") }
    var secret by remember(account?.id) { mutableStateOf(account?.secret ?: "") }
    var algorithm by remember(account?.id) { mutableStateOf(OtpAlgorithms.normalize(account?.algorithm) ?: OtpAlgorithms.SHA1) }
    var digits by remember(account?.id) { mutableStateOf(account?.digits ?: 6) }
    var period by remember(account?.id) { mutableStateOf(account?.period ?: 30) }
    var otpType by remember(account?.id) { mutableStateOf(account?.type ?: OtpType.TOTP) }
    var counterText by remember(account?.id) { mutableStateOf((account?.counter ?: 0L).toString()) }
    var advanced by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val colors = LocalAx.current

    val algos = OtpAlgorithms.all
    val digitOptions = listOf(6, 8)
    val periodOptions = listOf(30, 60)
    // Keep the chips consistent even if an imported account used a non-preset value.
    val digitChoices = if (digits in digitOptions) digitOptions else digitOptions + digits
    val periodChoices = if (period in periodOptions) periodOptions else periodOptions + period

    fun submitManual() {
        val normalized = try {
            CodeFormat.normalizeSecret(secret)
        } catch (e: IllegalArgumentException) {
            formError = e.message ?: "Secret key isn't valid Base32"
            return
        }
        val counter = if (otpType == OtpType.HOTP) {
            val parsedCounter = counterText.trim().toLongOrNull()
            if (parsedCounter == null || parsedCounter < 0) {
                formError = "Counter must be a whole number (0 or more)"
                return
            }
            parsedCounter
        } else {
            0L
        }
        formError = null
        if (editing && account != null) {
            controller.updateAccount(account.id, issuer, label, normalized, algorithm, digits, period, folder, otpType, counter)
        } else {
            controller.addAccount(issuer, label, normalized, algorithm, digits, period, folder, otpType, counter)
        }
    }

    fun submitLink() {
        if (GoogleMigration.isMigrationUri(linkText)) {
            val error = controller.importMigrationText(linkText)
            if (error != null) formError = error else formError = null
            return
        }
        val parsed = try {
            OtpAuthParser.parse(linkText)
        } catch (e: IllegalArgumentException) {
            formError = e.message ?: "Couldn't read that otpauth:// link"
            return
        }
        formError = null
        controller.addAccountFromParams(parsed)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .axField(colors)
            .systemBarsPadding()
            .imePadding(),
    ) {
        PaperScreenHeader(
            title = if (editing) "Edit account" else "Add account",
            subtitle = if (editing) "UPDATE ACCOUNT / LOCAL VAULT" else "MANUAL / PASTE LINK / SCAN QR",
            onBack = { controller.closeForm() },
            backDescription = "Cancel",
            trailing = {
                if (editing && account != null) {
                    GlyphButton(
                        kind = GlyphKind.Trash,
                        contentDescription = "Delete account",
                        onClick = { confirmDelete = true },
                        tint = colors.danger,
                    )
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 28.dp),
        ) {
            if (!editing) {
                AxOutlineButton(
                    label = "Scan QR code",
                    icon = GlyphKind.Scan,
                    enabled = !controller.busy,
                    onClick = { controller.openScanner() },
                )
                Spacer(Modifier.height(10.dp))
                PillToggle(
                    options = listOf("Manual", "Paste link"),
                    selectedIndex = if (mode == FormMode.Manual) 0 else 1,
                    onSelect = { index ->
                        mode = if (index == 0) FormMode.Manual else FormMode.PasteLink
                        formError = null
                        controller.clearSaveError()
                    },
                )
                Spacer(Modifier.height(12.dp))
            }

            if (mode == FormMode.Manual) {
                PaperTicket(contentPadding = PaddingValues(16.dp)) {
                    OutlinedTextField(
                        value = issuer,
                        onValueChange = { issuer = it; formError = null; controller.clearSaveError() },
                        label = { AxFieldLabel("Issuer (optional)") },
                        singleLine = true,
                        enabled = !controller.busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = AxCutSmall,
                        colors = authxFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it; formError = null; controller.clearSaveError() },
                        label = { AxFieldLabel("Account / label (optional)") },
                        singleLine = true,
                        enabled = !controller.busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = AxCutSmall,
                        colors = authxFieldColors(),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    OutlinedTextField(
                        value = folder,
                        onValueChange = { folder = it; formError = null; controller.clearSaveError() },
                        label = { AxFieldLabel("Folder (optional)") },
                        singleLine = true,
                        enabled = !controller.busy,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        shape = AxCutSmall,
                        colors = authxFieldColors(),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it; formError = null; controller.clearSaveError() },
                        label = { AxFieldLabel("Secret key (Base32)") },
                        singleLine = true,
                        enabled = !controller.busy,
                        textStyle = AxTypography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                        shape = AxCutSmall,
                        colors = authxFieldColors(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitManual() }),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                    Text(
                        text = "TYPE",
                        style = AxTypography.labelSmall,
                        color = colors.textSubtle,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                    )
                    PillToggle(
                        options = listOf("TOTP", "HOTP"),
                        selectedIndex = if (otpType == OtpType.HOTP) 1 else 0,
                        onSelect = { index ->
                            otpType = if (index == 1) OtpType.HOTP else OtpType.TOTP
                            formError = null
                            controller.clearSaveError()
                        },
                        enabled = !controller.busy,
                    )
                    if (otpType == OtpType.HOTP) {
                        OutlinedTextField(
                            value = counterText,
                            onValueChange = { counterText = it.filter { ch -> ch.isDigit() }; formError = null; controller.clearSaveError() },
                            label = { AxFieldLabel("Counter") },
                            singleLine = true,
                            enabled = !controller.busy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitManual() }),
                            shape = AxCutSmall,
                            colors = authxFieldColors(),
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                        Text(
                            text = "Counter-based (RFC 4226). Use \u201cNext code\u201d on the account after each code is used.",
                            style = AxTypography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    TextButton(
                        onClick = { advanced = !advanced },
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Text(
                            text = (if (advanced) "Hide advanced options" else "Advanced options").uppercase(),
                            style = AxTypography.labelLarge,
                            color = colors.accent,
                        )
                    }
                    if (advanced) {
                        Text(
                            text = "ALGORITHM",
                            style = AxTypography.labelSmall,
                            color = colors.textSubtle,
                            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                        )
                        PillToggle(
                            options = algos,
                            selectedIndex = algos.indexOf(algorithm).coerceAtLeast(0),
                            onSelect = { algorithm = algos[it] },
                            enabled = !controller.busy,
                        )
                        Text(
                            text = "DIGITS",
                            style = AxTypography.labelSmall,
                            color = colors.textSubtle,
                            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                        )
                        PillToggle(
                            options = digitChoices.map { it.toString() },
                            selectedIndex = digitChoices.indexOf(digits).coerceAtLeast(0),
                            onSelect = { digits = digitChoices[it] },
                            enabled = !controller.busy,
                        )
                        if (otpType == OtpType.TOTP) {
                            Text(
                                text = "PERIOD (SECONDS)",
                                style = AxTypography.labelSmall,
                                color = colors.textSubtle,
                                modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                            )
                            PillToggle(
                                options = periodChoices.map { "${it}s" },
                                selectedIndex = periodChoices.indexOf(period).coerceAtLeast(0),
                                onSelect = { period = periodChoices[it] },
                                enabled = !controller.busy,
                            )
                        }
                    }
                    val error = formError ?: controller.saveError
                    if (error != null) {
                        Text(
                            text = error,
                            style = AxTypography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                    AxButton(
                        label = if (editing) "Save changes" else "Save account",
                        onClick = { submitManual() },
                        enabled = !controller.busy,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            } else {
                PaperTicket(contentPadding = PaddingValues(16.dp)) {
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it; formError = null; controller.clearSaveError() },
                        label = { AxFieldLabel("Link or migration") },
                        enabled = !controller.busy,
                        textStyle = AxTypography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitLink() }),
                        shape = AxCutSmall,
                        colors = authxFieldColors(),
                        modifier = Modifier.fillMaxWidth().height(128.dp),
                    )
                    Text(
                        text = "Accepts otpauth://totp/… or otpauth://hotp/… links, or a Google Authenticator otpauth-migration:// QR link (multi-account imports are previewed first).",
                        style = AxTypography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    val error = formError ?: controller.saveError
                    if (error != null) {
                        Text(
                            text = error,
                            style = AxTypography.bodySmall,
                            color = colors.danger,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                    AxButton(
                        label = "Import account",
                        onClick = { submitLink() },
                        enabled = !controller.busy && linkText.isNotBlank(),
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            }
        }
    }

    if (confirmDelete && account != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            shape = AxCut,
            containerColor = colors.surface,
            titleContentColor = colors.text,
            textContentColor = colors.textMuted,
            title = { Text("Delete ${account.title()}?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("This removes the account and its secret from the vault. It can't be undone.", style = AxTypography.bodyMedium, color = colors.textMuted) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    controller.deleteAccount(account.id)
                }) {
                    Text("Delete", style = AxTypography.labelLarge, color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", style = AxTypography.labelLarge, color = colors.textMuted)
                }
            },
        )
    }
}
