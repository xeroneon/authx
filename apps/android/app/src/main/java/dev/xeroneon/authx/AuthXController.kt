package dev.xeroneon.authx

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import dev.xeroneon.authx.core.AegisImport
import dev.xeroneon.authx.core.Appearance
import dev.xeroneon.authx.core.BackupHealth
import dev.xeroneon.authx.core.EnteBackup
import dev.xeroneon.authx.core.EnteImportException
import dev.xeroneon.authx.core.GoogleMigration
import dev.xeroneon.authx.core.ImportDetector
import dev.xeroneon.authx.core.ImportKind
import dev.xeroneon.authx.core.OtpAuthExporter
import dev.xeroneon.authx.core.OtpAuthParams
import dev.xeroneon.authx.core.OtpAuthTextParser
import dev.xeroneon.authx.core.OtpType
import dev.xeroneon.authx.core.ParsedOtpAccounts
import dev.xeroneon.authx.core.PrivacyMode
import dev.xeroneon.authx.core.TwoFasImport
import dev.xeroneon.authx.core.UnlockedVault
import dev.xeroneon.authx.core.UnlockThrottle
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.VaultBackup
import dev.xeroneon.authx.core.VaultCryptoException
import dev.xeroneon.authx.core.VaultManager
import dev.xeroneon.authx.core.VaultPayload
import dev.xeroneon.authx.core.accountFromParams
import dev.xeroneon.authx.core.mergeAccounts
import dev.xeroneon.authx.core.planImport
import dev.xeroneon.authx.platform.BiometricVault
import dev.xeroneon.authx.platform.ClipboardSupport
import dev.xeroneon.authx.platform.VaultSession
import dev.xeroneon.authx.ui.theme.ThemeStore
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
    data object About : AppScreen
    data object ScanQr : AppScreen
}

sealed interface ImportStage {
    data object Idle : ImportStage
    /** An encrypted file was picked; waiting for its passphrase (with an optional retry error). */
    data class NeedsPassphrase(val kind: ImportKind, val error: String? = null) : ImportStage
}

/** Preview of a pending import: what would be added vs. skipped, awaiting confirmation. */
data class ImportPreview(
    val newCount: Int,
    val duplicateCount: Int,
    val sampleTitles: List<String>,
    val note: String? = null,
)

/**
 * Holds the unlocked vault in memory and drives every screen transition. The vault is
 * re-locked by the Activity when the app is stopped (except while a system file picker we
 * launched is briefly in front of us).
 */
class AuthXController(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val manager = VaultManager(File(appContext.filesDir, "vault/authx.vault"))
    private var active: UnlockedVault? = null
    private var externalFlowDepth = 0
    private var pendingImportText: String? = null
    private var pendingImportAccounts: List<VaultAccount>? = null
    private var pendingImportNote: String? = null
    private val unlockThrottle = UnlockThrottle()
    private val prefs = appContext.getSharedPreferences("authx_prefs", Context.MODE_PRIVATE)
    private val biometric = BiometricVault(appContext)
    private var appStopped = false
    private var pendingLockJob: Job? = null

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
    var importPreview by mutableStateOf<ImportPreview?>(null)
        private set

    // Security settings / environment state
    var lockDelaySeconds by mutableStateOf(prefs.getInt(KEY_LOCK_DELAY, 0))
        private set
    /** Epoch millis of the last successful encrypted backup export (0 = never). */
    var lastBackupAt by mutableStateOf(prefs.getLong(BackupHealth.KEY_LAST_BACKUP_AT, 0L))
        private set
    /** Hide codes in the account list / tile until each account is tapped (off by default). */
    var privacyScreen by mutableStateOf(prefs.getBoolean(PrivacyMode.KEY_PRIVACY_SCREEN, false))
        private set
    /** Appearance: System / Paper / Carbon (Paper Signal), followed across the app. */
    var themeMode by mutableStateOf(ThemeStore.themeMode(appContext))
        private set
    /** Material You wallpaper accent (Android 12+; default on; recolors only the signal accent). */
    val dynamicAccentSupported: Boolean get() = Appearance.dynamicAccentSupported(Build.VERSION.SDK_INT)
    var dynamicAccent by mutableStateOf(ThemeStore.dynamicAccentEnabled(appContext))
        private set
    var autoTimeOff by mutableStateOf(isAutoTimeOff())
        private set
    var biometricAvailable by mutableStateOf(biometric.supported())
        private set
    var biometricEnrolled by mutableStateOf(biometric.isEnrolled())
        private set
    /** KeyInfo-reported backing of the biometric-unlock Keystore key (null when no key). */
    var keystoreSecurity by mutableStateOf(if (biometric.isEnrolled()) biometric.keySecurity() else null)
        private set

    /** True when the unlock screen should offer (and auto-launch) biometric unlock. */
    val biometricOffer: Boolean get() = biometricEnrolled && biometricAvailable

    val isUnlocked: Boolean get() = active != null
    val hasVault: Boolean get() = manager.exists()

    init {
        // A newly created controller always starts locked; drop any stale unlocked snapshot
        // (Quick Settings tile / autofill session) left from a previous controller instance.
        VaultSession.clear()
    }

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
                VaultSession.update(vault.payload.accounts)
                screen = AppScreen.VaultList
            }.onFailure {
                authError = "Couldn't create the vault on this device"
            }
        }
    }

    fun unlock(passphrase: String) {
        if (busy) return
        val waitMs = unlockThrottle.remainingMs()
        if (waitMs > 0L) {
            authError = "Too many attempts — try again in ${retrySeconds(waitMs)} s"
            return
        }
        busy = true
        authError = null
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.unlock(passphrase) } }
            busy = false
            result.onSuccess { vault ->
                unlockThrottle.onSuccess()
                active = vault
                accounts = vault.payload.accounts
                VaultSession.update(vault.payload.accounts)
                screen = AppScreen.VaultList
            }.onFailure {
                val delayMs = unlockThrottle.onFailure()
                authError = if (delayMs > 0L) {
                    "Wrong passphrase or damaged vault — try again in ${delayMs / 1000L} s"
                } else {
                    "Wrong passphrase or damaged vault"
                }
            }
        }
    }

    private fun retrySeconds(ms: Long): Long = ((ms + 999L) / 1000L).coerceAtLeast(1L)

    /** Forget the data key, drop the payload and go back to the lock screen. */
    fun lock() {
        VaultSession.clear()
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
        pendingImportAccounts = null
        pendingImportNote = null
        importPreview = null
        externalFlowDepth = 0
        appStopped = false
        pendingLockJob?.cancel()
        pendingLockJob = null
        screen = if (manager.exists()) AppScreen.Unlock else AppScreen.Setup
    }

    /** Called from Activity.onStop: skips locking while a file picker we opened is in front. */
    fun lockIfAllowed() {
        if (externalFlowDepth == 0) lock()
    }

    /**
     * Called from Activity.onStop. Locks immediately by default, or after the configured
     * auto-lock delay (the vault stays unlocked in memory during the grace period).
     */
    fun onAppStopped() {
        appStopped = true
        if (externalFlowDepth > 0) return
        val delaySeconds = lockDelaySeconds
        if (delaySeconds <= 0) {
            lockIfAllowed()
            return
        }
        if (!isUnlocked) return
        pendingLockJob?.cancel()
        pendingLockJob = scope.launch {
            delay(delaySeconds * 1000L)
            if (appStopped) lockIfAllowed()
        }
    }

    fun beginExternalFlow() {
        externalFlowDepth++
    }

    fun endExternalFlow() {
        externalFlowDepth = maxOf(0, externalFlowDepth - 1)
    }

    /**
     * Called from Activity.onResume: cancels a pending auto-lock timer, marks any file-picker
     * flow as resolved (an abandoned picker can never disable auto-lock) and refreshes
     * environment-dependent state (auto-time setting, biometric availability).
     */
    fun onAppResumed() {
        appStopped = false
        pendingLockJob?.cancel()
        pendingLockJob = null
        externalFlowDepth = 0
        refreshEnvironment()
    }

    private fun refreshEnvironment() {
        autoTimeOff = isAutoTimeOff()
        biometricAvailable = biometric.supported()
        biometricEnrolled = biometric.isEnrolled()
        keystoreSecurity = if (biometricEnrolled) biometric.keySecurity() else null
    }

    private fun isAutoTimeOff(): Boolean = try {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.AUTO_TIME, 1) == 0
    } catch (_: Exception) {
        false
    }

    // --- security: auto-lock delay, biometric unlock, passphrase change -------------------

    fun setLockDelay(seconds: Int) {
        val clamped = when {
            seconds <= 0 -> 0
            seconds <= 15 -> 15
            else -> 60
        }
        lockDelaySeconds = clamped
        prefs.edit().putInt(KEY_LOCK_DELAY, clamped).apply()
    }

    /** Switch between System / Paper (light) / Carbon (dark). */
    fun updateThemeMode(mode: Appearance.ThemeMode) {
        themeMode = mode
        ThemeStore.setThemeMode(appContext, mode)
    }

    /** Toggle the Material You wallpaper accent. No-op on Android 11 and older. */
    fun setDynamicAccentEnabled(enabled: Boolean) {
        if (!dynamicAccentSupported) return
        dynamicAccent = enabled
        ThemeStore.setDynamicAccentEnabled(appContext, enabled)
    }

    /** Toggle privacy screen (hide codes until tapped) in the vault list and tile. */
    fun setPrivacyScreenEnabled(enabled: Boolean) {
        privacyScreen = enabled
        prefs.edit().putBoolean(PrivacyMode.KEY_PRIVACY_SCREEN, enabled).apply()
    }

    /** Wrap the in-memory DEK under a new Keystore key (runs the system auth prompt). */
    fun enrollBiometric(activity: FragmentActivity) {
        if (!isUnlocked || busyLabel != null) return
        val current = active ?: return
        notice = null
        transferError = null
        if (!biometricAvailable) {
            transferError = "Biometric unlock isn't available on this device"
            return
        }
        val dekCopy = current.dek.copyOf()
        biometric.enroll(activity, dekCopy, current.vaultSalt) { ok, message ->
            dekCopy.fill(0)
            if (ok) {
                biometricEnrolled = true
                keystoreSecurity = biometric.keySecurity()
                notice = "Biometric unlock enabled"
            } else if (message != null) {
                transferError = message
            }
        }
    }

    fun disableBiometric() {
        if (!isUnlocked) return
        notice = null
        transferError = null
        biometric.invalidate()
        biometricEnrolled = false
        keystoreSecurity = null
        notice = "Biometric unlock turned off"
    }

    /** Unlock screen: prompt and unlock with the Keystore-wrapped DEK. Call on the main thread. */
    fun unlockBiometric(activity: FragmentActivity) {
        if (busy || isUnlocked) return
        authError = null
        val salt = manager.currentKdfSalt()
        biometric.unlock(
            activity = activity,
            vaultSalt = salt,
            onSuccess = { dek -> unlockWithDek(dek) },
            onError = { message, invalidated ->
                if (invalidated) biometricEnrolled = false
                if (message != null) authError = message
            },
        )
    }

    private fun unlockWithDek(dek: ByteArray) {
        if (busy) {
            dek.fill(0)
            return
        }
        busy = true
        authError = null
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { manager.unlockWithDek(dek) } }
            busy = false
            result.onSuccess { vault ->
                unlockThrottle.onSuccess()
                active = vault
                accounts = vault.payload.accounts
                VaultSession.update(vault.payload.accounts)
                screen = AppScreen.VaultList
                refreshEnvironment()
            }.onFailure {
                // The unwrapped key didn't decrypt this vault: drop the stale biometric binding.
                biometric.invalidate()
                biometricEnrolled = false
                keystoreSecurity = null
                authError = "Biometric unlock no longer matches this vault — use your passphrase"
            }
        }
    }

    /**
     * Verify [current] and re-wrap the DEK under [newPassphrase]. On success the vault stays
     * unlocked under the new passphrase; biometric unlock is turned off (its blob is bound to
     * the old salt) and the notice says so.
     */
    fun changePassphrase(
        current: String,
        new: String,
        onError: (String) -> Unit,
        onDone: () -> Unit,
    ) {
        if (!isUnlocked || busyLabel != null) return
        notice = null
        transferError = null
        busyLabel = "Changing passphrase…"
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching { manager.changePassphrase(current, new) }
            }
            busyLabel = null
            result.onSuccess { vault ->
                active?.close()
                active = vault
                accounts = vault.payload.accounts
                VaultSession.update(vault.payload.accounts)
                var text = "Passphrase changed"
                if (biometricEnrolled) {
                    biometric.invalidate()
                    biometricEnrolled = false
                    text += " · biometric unlock turned off — re-enable it in Settings"
                }
                notice = text
                onDone()
            }.onFailure { e ->
                onError(
                    if (e is VaultCryptoException) "Current passphrase is incorrect"
                    else "Couldn't save the vault on this device",
                )
            }
        }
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
        pendingImportAccounts = null
        pendingImportNote = null
        importPreview = null
        screen = AppScreen.VaultList
    }

    fun openAbout() {
        if (!isUnlocked) return
        screen = AppScreen.About
    }

    fun closeAbout() {
        if (!isUnlocked) return
        screen = AppScreen.Settings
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

    fun addAccount(
        issuer: String,
        label: String,
        secret: String,
        algorithm: String,
        digits: Int,
        period: Int,
        folder: String = "",
        type: OtpType = OtpType.TOTP,
        counter: Long = 0L,
    ) {
        if (!isUnlocked) return
        val account = VaultAccount(
            id = UUID.randomUUID().toString(),
            issuer = issuer.trim(),
            label = label.trim(),
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            period = period,
            folder = folder.trim(),
            createdAt = System.currentTimeMillis(),
            type = type,
            counter = if (type == OtpType.HOTP) counter.coerceAtLeast(0L) else 0L,
        )
        persist(accounts + account) { screen = AppScreen.VaultList }
    }

    /** Add an account decoded from a QR code or link (already validated by OtpAuthParser). */
    fun addAccountFromParams(params: OtpAuthParams) {
        if (!isUnlocked) return
        persist(accounts + accountFromParams(params)) { screen = AppScreen.VaultList }
    }

    fun updateAccount(
        id: String,
        issuer: String,
        label: String,
        secret: String,
        algorithm: String,
        digits: Int,
        period: Int,
        folder: String = "",
        type: OtpType = OtpType.TOTP,
        counter: Long = 0L,
    ) {
        if (!isUnlocked) return
        val existing = accounts.firstOrNull { it.id == id } ?: return
        val updated = existing.copy(
            issuer = issuer.trim(),
            label = label.trim(),
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            period = period,
            folder = folder.trim(),
            type = type,
            counter = if (type == OtpType.HOTP) counter.coerceAtLeast(0L) else 0L,
        )
        persist(accounts.map { if (it.id == id) updated else it }) { screen = AppScreen.VaultList }
    }

    fun deleteAccount(id: String) {
        if (!isUnlocked) return
        persist(accounts.filterNot { it.id == id }) { screen = AppScreen.VaultList }
    }

    /**
     * Advance a HOTP account's counter by one and persist the vault. Older codes stop being
     * valid; the next code is generated from the new counter. No-op for TOTP accounts or at
     * the Long.MAX_VALUE limit.
     */
    fun advanceHotpCounter(id: String) {
        if (!isUnlocked) return
        val existing = accounts.firstOrNull { it.id == id } ?: return
        if (!existing.isHotp || existing.counter >= Long.MAX_VALUE) return
        val next = accounts.map { if (it.id == id) it.copy(counter = it.counter + 1) else it }
        persist(next) { }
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
                VaultSession.update(updated.payload.accounts)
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
                val now = System.currentTimeMillis()
                lastBackupAt = now
                prefs.edit().putLong(BackupHealth.KEY_LAST_BACKUP_AT, now).apply()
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
                    ImportKind.GoogleMigration -> processStructuredImport {
                        GoogleMigration.parse(text)
                    }
                    ImportKind.AegisPlain -> processStructuredImport { AegisImport.parse(text) }
                    ImportKind.TwoFasPlain -> processStructuredImport { TwoFasImport.parse(text) }
                    ImportKind.AegisEncrypted ->
                        transferError = "Encrypted Aegis backups aren't supported — export an unencrypted Aegis backup from Aegis"
                    ImportKind.Unknown ->
                        transferError = "Unrecognized file — pick an AuthX backup, Ente Auth export, Aegis/2FAS plain JSON, or otpauth:// text export"
                }
            }
        }
    }

    fun cancelImportPassphrase() {
        importStage = ImportStage.Idle
        pendingImportText = null
    }

    fun confirmImportPreview() {
        val incoming = pendingImportAccounts ?: return
        val note = pendingImportNote
        importPreview = null
        pendingImportAccounts = null
        pendingImportNote = null
        mergeIntoVault(incoming, note)
    }

    fun cancelImportPreview() {
        importPreview = null
        pendingImportAccounts = null
        pendingImportNote = null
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
                    queueImport(payload.accounts, null)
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

    private fun skippedNote(skipped: Int): String? =
        if (skipped > 0) "${skipped} unsupported or unreadable entr${if (skipped == 1) "y" else "ies"} skipped" else null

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
                queueImport(parsed.params.map { accountFromParams(it) }, skippedNote(parsed.skipped))
            }
        }
    }

    /** Parse a structured bulk export (Google migration / Aegis / 2FAS) off the main thread. */
    private fun processStructuredImport(parse: () -> ParsedOtpAccounts) {
        busyLabel = "Reading codes…"
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { parse() } }
            busyLabel = null
            result.onSuccess { parsed ->
                if (parsed.params.isEmpty()) {
                    transferError = if (parsed.skipped > 0) {
                        "No supported accounts found (${parsed.skipped} entr${if (parsed.skipped == 1) "y" else "ies"} skipped)"
                    } else {
                        "No accounts found in that file"
                    }
                } else {
                    queueImport(parsed.params.map { accountFromParams(it) }, skippedNote(parsed.skipped))
                }
            }.onFailure { e ->
                transferError = e.message?.takeIf { it.isNotBlank() } ?: "Couldn't import that file"
            }
        }
    }

    /**
     * Import a Google Authenticator migration URI scanned/pasted from the Add-account flow.
     * Returns a user-facing error message, or null when a preview is shown (navigation moves
     * to the vault list so the dialog appears over it).
     */
    fun importMigrationText(raw: String): String? {
        if (!isUnlocked) return "Unlock AuthX first"
        val parsed = try {
            GoogleMigration.parse(raw)
        } catch (e: IllegalArgumentException) {
            return e.message ?: "Couldn't read that Google Authenticator QR code"
        }
        if (parsed.params.isEmpty()) {
            return "No supported accounts found in that Google Authenticator QR code"
        }
        val current = active ?: return "Unlock AuthX first"
        val incoming = parsed.params.map { accountFromParams(it) }
        val plan = planImport(current.payload.accounts, incoming)
        if (plan.toImport.isEmpty()) {
            return "Nothing new — all ${plan.duplicates} account${if (plan.duplicates != 1) "s" else ""} already in the vault"
        }
        screen = AppScreen.VaultList
        queueImport(incoming, skippedNote(parsed.skipped))
        return null
    }

    /**
     * Show the import preview for new accounts; when every incoming account is already in
     * the vault (or the list is empty), set the same summary notice as before instead.
     */
    private fun queueImport(incoming: List<VaultAccount>, extraNote: String?) {
        val current = active ?: return
        if (incoming.isEmpty()) {
            notice = "No accounts found"
            return
        }
        val plan = planImport(current.payload.accounts, incoming)
        if (plan.toImport.isEmpty()) {
            notice = if (plan.duplicates > 0) {
                "Nothing new — all ${plan.duplicates} account${if (plan.duplicates != 1) "s" else ""} already in the vault"
            } else {
                "No accounts found"
            }
            return
        }
        pendingImportAccounts = incoming
        pendingImportNote = extraNote
        importPreview = ImportPreview(
            newCount = plan.toImport.size,
            duplicateCount = plan.duplicates,
            sampleTitles = plan.toImport.take(6).map { previewTitle(it) },
            note = extraNote,
        )
    }

    private fun previewTitle(account: VaultAccount): String {
        val title = account.title()
        val subtitle = account.subtitle()
        return if (subtitle.isNotEmpty()) "$title — $subtitle" else title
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
                VaultSession.update(updated.payload.accounts)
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

    /** Copy a code; the shared helper clears the clipboard again after 30s if it still holds it. */
    fun copyCode(code: String) {
        ClipboardSupport.copyCode(appContext, code)
    }

    companion object {
        const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
        private const val KEY_LOCK_DELAY = "lock_delay_seconds"
    }
}
