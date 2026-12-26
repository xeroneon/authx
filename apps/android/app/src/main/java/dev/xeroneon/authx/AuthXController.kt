package dev.xeroneon.authx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.xeroneon.authx.core.EnteBackup
import dev.xeroneon.authx.core.EnteImportException
import dev.xeroneon.authx.core.ImportDetector
import dev.xeroneon.authx.core.ImportKind
import dev.xeroneon.authx.core.OtpAuthExporter
import dev.xeroneon.authx.core.OtpAuthParams
import dev.xeroneon.authx.core.OtpAuthTextParser
import dev.xeroneon.authx.core.UnlockedVault
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.VaultBackup
import dev.xeroneon.authx.core.VaultCryptoException
import dev.xeroneon.authx.core.VaultManager
import dev.xeroneon.authx.core.VaultPayload
import dev.xeroneon.authx.core.accountFromParams
import dev.xeroneon.authx.core.mergeAccounts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID

sealed interface AppScreen {
    data object Setup : AppScreen
    data object Unlock : AppScreen
    data object VaultList : AppScreen
    data object AddAccount : AppScreen
    data class EditAccount(val id: String) : AppScreen
    data object Settings : AppScreen
    data object ScanQr : AppScreen
}

sealed interface ImportStage {
    data object Idle : ImportStage
    /** An encrypted file was picked; waiting for its passphrase (with an optional retry error). */
    data class NeedsPassphrase(val kind: ImportKind, val error: String? = null) : ImportStage
}

/**
 * Holds the unlocked vault in memory and drives every screen transition. The vault is
 * re-locked by the Activity when the app is stopped (except while a system file picker we
 * launched is briefly in front of us).
 */
class AuthXController(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val manager = VaultManager(File(appContext.filesDir, "vault/authx.vault"))
    private var active: UnlockedVault? = null
    private var clipboardJob: Job? = null
    private var externalFlowDepth = 0
    private var pendingImportText: String? = null

    var screen by mutableStateOf<AppScreen>(if (manager.exists()) AppScreen.Unlock else AppScreen.Setup)
        private set
    var accounts by mutableStateOf<List<VaultAccount>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set

    // Settings / backup & restore state
    var busyLabel by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var transferError by mutableStateOf<String?>(null)
        private set
    var importStage by mutableStateOf<ImportStage>(ImportStage.Idle)
        private set

    val isUnlocked: Boolean get() = active != null
    val hasVault: Boolean get() = manager.exists()

    // --- vault lifecycle -----------------------------------------------------------------

    fun createVault(passphrase: String) {
        if (busy) return
        busy = true
        authError = null
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.create(passphrase) } }
            busy = false
            result.onSuccess { vault ->
                active = vault
                accounts = vault.payload.accounts
                screen = AppScreen.VaultList
            }.onFailure {
                authError = "Couldn't create the vault on this device"
            }
        }
    }

    fun unlock(passphrase: String) {
        if (busy) return
        busy = true
        authError = null
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.unlock(passphrase) } }
            busy = false
            result.onSuccess { vault ->
                active = vault
                accounts = vault.payload.accounts
                screen = AppScreen.VaultList
            }.onFailure {
                authError = "Wrong passphrase or damaged vault"
            }
        }
    }

    /** Forget the data key, drop the payload and go back to the lock screen. */
    fun lock() {
        clipboardJob?.cancel()
        clipboardJob = null
        active?.close()
        active = null
        accounts = emptyList()
        authError = null
        saveError = null
        busy = false
        busyLabel = null
        notice = null
        transferError = null
        importStage = ImportStage.Idle
        pendingImportText = null
        externalFlowDepth = 0
        screen = if (manager.exists()) AppScreen.Unlock else AppScreen.Setup
    }

    /** Called from Activity.onStop: skips locking while a file picker we opened is in front. */
    fun lockIfAllowed() {
        if (externalFlowDepth == 0) lock()
    }

    fun beginExternalFlow() {
        externalFlowDepth++
    }

    fun endExternalFlow() {
        externalFlowDepth = maxOf(0, externalFlowDepth - 1)
    }

    /** Called from Activity.onResume: any file-picker flow has resolved (or was abandoned) by now. */
    fun onResumed() {
        externalFlowDepth = 0
    }

    // --- navigation ----------------------------------------------------------------------

    fun openAdd() {
        if (!isUnlocked) return
        saveError = null
        screen = AppScreen.AddAccount
    }

    fun openEdit(id: String) {
        if (!isUnlocked) return
        saveError = null
        screen = AppScreen.EditAccount(id)
    }

    fun closeForm() {
        if (!isUnlocked) return
        saveError = null
        screen = AppScreen.VaultList
    }

    fun openSettings() {
        if (!isUnlocked) return
        notice = null
        transferError = null
        importStage = ImportStage.Idle
        screen = AppScreen.Settings
    }

    fun closeSettings() {
        if (!isUnlocked) return
        notice = null
        transferError = null
        busyLabel = null
        importStage = ImportStage.Idle
        pendingImportText = null
        screen = AppScreen.VaultList
    }

    fun openScanner() {
        if (!isUnlocked) return
        screen = AppScreen.ScanQr
    }

    fun closeScanner() {
        if (!isUnlocked) return
        screen = AppScreen.AddAccount
    }

    fun clearAuthError() {
        authError = null
    }

    fun clearSaveError() {
        saveError = null
    }

    // --- accounts ------------------------------------------------------------------------

    fun addAccount(issuer: String, label: String, secret: String, algorithm: String, digits: Int, period: Int) {
        if (!isUnlocked) return
        val account = VaultAccount(
            id = UUID.randomUUID().toString(),
            issuer = issuer.trim(),
            label = label.trim(),
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            period = period,
            createdAt = System.currentTimeMillis(),
        )
        persist(accounts + account) { screen = AppScreen.VaultList }
    }

    /** Add an account decoded from a QR code (already validated by OtpAuthParser). */
    fun addAccountFromParams(params: OtpAuthParams) {
        if (!isUnlocked) return
        persist(accounts + accountFromParams(params)) { screen = AppScreen.VaultList }
    }

    fun updateAccount(id: String, issuer: String, label: String, secret: String, algorithm: String, digits: Int, period: Int) {
        if (!isUnlocked) return
        val existing = accounts.firstOrNull { it.id == id } ?: return
        val updated = existing.copy(
            issuer = issuer.trim(),
            label = label.trim(),
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            period = period,
        )
        persist(accounts.map { if (it.id == id) updated else it }) { screen = AppScreen.VaultList }
    }

    fun deleteAccount(id: String) {
        if (!isUnlocked) return
        persist(accounts.filterNot { it.id == id }) { screen = AppScreen.VaultList }
    }

    /** Re-encrypt + atomically save the new account list; UI updates only after the write lands. */
    private fun persist(next: List<VaultAccount>, onSaved: () -> Unit) {
        val current = active ?: return
        saveError = null
        val updated = current.withPayload(current.payload.copy(accounts = next))
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.write(updated) } }
            result.onSuccess {
                active?.close()
                active = updated
                accounts = updated.payload.accounts
                onSaved()
            }.onFailure {
                saveError = "Couldn't save the vault on this device"
            }
        }
    }

    // --- backup / restore ----------------------------------------------------------------

    fun clearTransferNotice() {
        notice = null
        transferError = null
    }

    fun exportEncryptedBackup(uri: Uri, backupPassphrase: String) {
        if (!isUnlocked || busyLabel != null) return
        val current = active ?: return
        notice = null
        transferError = null
        busyLabel = "Encrypting backup…"
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val json = VaultBackup.encode(current.payload, backupPassphrase, System.currentTimeMillis())
                    withContext(Dispatchers.IO) { writeTextToUri(uri, json) }
                    current.payload.accounts.size
                }
            }
            busyLabel = null
            result.onSuccess { count ->
                notice = "Encrypted backup saved (${count} account${if (count != 1) "s" else ""})"
            }.onFailure {
                transferError = "Couldn't write the backup file"
            }
        }
    }

    fun exportPlaintext(uri: Uri) {
        if (!isUnlocked || busyLabel != null) return
        val current = active ?: return
        notice = null
        transferError = null
        busyLabel = "Exporting…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = OtpAuthExporter.export(current.payload.accounts)
                    writeTextToUri(uri, text)
                    current.payload.accounts.size
                }
            }
            busyLabel = null
            result.onSuccess { count ->
                notice = "Plain-text export saved (${count} account${if (count != 1) "s" else ""}) — unencrypted, delete it when done"
            }.onFailure {
                transferError = "Couldn't write the export file"
            }
        }
    }

    /** Read a picked file, detect its format, and either import it now or ask for a passphrase. */
    fun beginImport(uri: Uri) {
        if (!isUnlocked || busyLabel != null) return
        notice = null
        transferError = null
        importStage = ImportStage.Idle
        pendingImportText = null
        busyLabel = "Reading file…"
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { readTextFromUri(uri) } }
            busyLabel = null
            result.onFailure {
                transferError = "Couldn't read that file"
            }.onSuccess { text ->
                when (val kind = ImportDetector.detect(text)) {
                    ImportKind.AuthxBackup, ImportKind.EnteEncrypted -> {
                        pendingImportText = text
                        importStage = ImportStage.NeedsPassphrase(kind, null)
                    }
                    ImportKind.OtpAuthText -> processTextImport(text)
                    ImportKind.Unknown ->
                        transferError = "Unrecognized file — pick an AuthX backup, an Ente Auth export, or an otpauth:// text export"
                }
            }
        }
    }

    fun cancelImportPassphrase() {
        importStage = ImportStage.Idle
        pendingImportText = null
    }

    fun submitImportPassphrase(passphrase: String) {
        val stage = importStage as? ImportStage.NeedsPassphrase ?: return
        val text = pendingImportText ?: return
        if (busyLabel != null) return
        val kind = stage.kind
        transferError = null
        busyLabel = if (kind == ImportKind.EnteEncrypted) "Decrypting Ente export — this can take a moment…" else "Decrypting backup…"
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val payload: VaultPayload = when (kind) {
                        ImportKind.AuthxBackup -> VaultBackup.decode(text, passphrase)
                        ImportKind.EnteEncrypted -> {
                            val plainText = EnteBackup.decrypt(text, passphrase)
                            val parsed = OtpAuthTextParser.parseMany(plainText)
                            VaultPayload(version = 1, accounts = parsed.params.map { accountFromParams(it) })
                        }
                        else -> throw VaultCryptoException("Unsupported import")
                    }
                    payload
                }
            }
            busyLabel = null
            result.onSuccess { payload ->
                pendingImportText = null
                importStage = ImportStage.Idle
                if (payload.accounts.isEmpty()) {
                    notice = "No accounts found in that file"
                } else {
                    mergeIntoVault(payload.accounts)
                }
            }.onFailure { e ->
                when {
                    e is EnteImportException && e.incorrectPassword ->
                        importStage = ImportStage.NeedsPassphrase(kind, "Incorrect password — try again")
                    e is VaultCryptoException && e.message?.contains("Wrong backup passphrase") == true ->
                        importStage = ImportStage.NeedsPassphrase(kind, "Wrong passphrase — try again")
                    else -> {
                        importStage = ImportStage.Idle
                        pendingImportText = null
                        transferError = e.message ?: "Couldn't import that file"
                    }
                }
            }
        }
    }

    private fun processTextImport(text: String) {
        busyLabel = "Reading codes…"
        scope.launch {
            val parsed = withContext(Dispatchers.Default) { OtpAuthTextParser.parseMany(text) }
            busyLabel = null
            if (parsed.params.isEmpty()) {
                transferError = if (parsed.skipped > 0) {
                    "No valid otpauth:// accounts found (${parsed.skipped} unreadable entr${if (parsed.skipped == 1) "y" else "ies"} skipped)"
                } else {
                    "No otpauth:// accounts found in that file"
                }
            } else {
                val extra = if (parsed.skipped > 0) {
                    "${parsed.skipped} unreadable entr${if (parsed.skipped == 1) "y" else "ies"} skipped"
                } else {
                    null
                }
                mergeIntoVault(parsed.params.map { accountFromParams(it) }, extra)
            }
        }
    }

    private fun mergeIntoVault(incoming: List<VaultAccount>, extraNote: String? = null) {
        val current = active ?: return
        val merged = mergeAccounts(current.payload.accounts, incoming, System.currentTimeMillis())
        if (merged.imported == 0) {
            notice = if (merged.skippedDuplicates > 0) {
                "Nothing new — all ${merged.skippedDuplicates} account${if (merged.skippedDuplicates != 1) "s" else ""} already in the vault"
            } else {
                "No accounts found"
            }
            return
        }
        val updated = current.withPayload(current.payload.copy(accounts = merged.accounts))
        busyLabel = "Saving…"
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.write(updated) } }
            busyLabel = null
            result.onSuccess {
                active?.close()
                active = updated
                accounts = updated.payload.accounts
                val text = StringBuilder(
                    "Imported ${merged.imported} account${if (merged.imported != 1) "s" else ""}",
                )
                if (merged.skippedDuplicates > 0) {
                    text.append(" · skipped ${merged.skippedDuplicates} duplicate${if (merged.skippedDuplicates != 1) "s" else ""}")
                }
                if (!extraNote.isNullOrBlank()) text.append(" · $extraNote")
                notice = text.toString()
            }.onFailure {
                transferError = "Couldn't save the vault on this device"
            }
        }
    }

    private fun readTextFromUri(uri: Uri): String {
        val resolver = appContext.contentResolver
        val stream = resolver.openInputStream(uri) ?: throw IOException("No input stream")
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_IMPORT_BYTES) throw IOException("File is too large")
                out.write(buffer, 0, n)
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        }
    }

    private fun writeTextToUri(uri: Uri, text: String) {
        val resolver = appContext.contentResolver
        val stream = resolver.openOutputStream(uri) ?: throw IOException("No output stream")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }

    // --- clipboard -----------------------------------------------------------------------

    /** Copy a code and clear the clipboard again after 30s if it still holds that code. */
    fun copyCode(code: String) {
        val clipboard = appContext.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("AuthX code", code))
        clipboardJob?.cancel()
        clipboardJob = scope.launch {
            delay(CLIPBOARD_CLEAR_MS)
            val current = try {
                clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(appContext)?.toString()
            } catch (_: Exception) {
                null
            }
            if (current == code) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip()
                } else {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
    }

    companion object {
        const val CLIPBOARD_CLEAR_MS = 30_000L
        const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
    }
}
