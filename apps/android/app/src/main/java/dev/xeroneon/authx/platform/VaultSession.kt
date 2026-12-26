package dev.xeroneon.authx.platform

import dev.xeroneon.authx.core.VaultAccount

/**
 * Process-wide snapshot of the currently unlocked vault, shared with the Quick Settings tile
 * and the AutofillService (both are in the same process as MainActivity when it is alive).
 * Holds plaintext account secrets in memory only while the vault is unlocked; [clear] is
 * called whenever the vault locks / the controller is created locked.
 */
object VaultSession {

    @Volatile
    private var accounts: List<VaultAccount>? = null

    /** Publish the account list after an unlock / edit / import. */
    fun update(accounts: List<VaultAccount>) {
        this.accounts = accounts.toList()
    }

    /** Forget the unlocked snapshot (vault locked). */
    fun clear() {
        accounts = null
    }

    /** Null when locked (or process restarted); a snapshot of accounts when unlocked. */
    fun accountsSnapshot(): List<VaultAccount>? = accounts

    val isUnlocked: Boolean get() = accounts != null
}
