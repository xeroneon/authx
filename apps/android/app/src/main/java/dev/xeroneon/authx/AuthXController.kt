package dev.xeroneon.authx

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.xeroneon.authx.core.UnlockedVault
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.VaultManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface AppScreen {
    data object Setup : AppScreen
    data object Unlock : AppScreen
    data object VaultList : AppScreen
    data object AddAccount : AppScreen
    data class EditAccount(val id: String) : AppScreen
}

/**
 * Holds the unlocked vault in memory and drives every screen transition. The vault is
 * re-locked by the Activity on stop (app backgrounded / screen off); nothing secret is
 * persisted outside the encrypted vault file.
 */
class AuthXController(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val manager = VaultManager(File(appContext.filesDir, "vault/authx.vault"))
    private var active: UnlockedVault? = null
    private var clipboardJob: Job? = null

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

    val isUnlocked: Boolean get() = active != null
    val hasVault: Boolean get() = manager.exists()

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
        screen = if (manager.exists()) AppScreen.Unlock else AppScreen.Setup
    }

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

    fun clearAuthError() {
        authError = null
    }

    fun clearSaveError() {
        saveError = null
    }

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
    }
}
