package dev.xeroneon.authx.core

/**
 * Search + folder filtering helpers for the account list. Pure functions so the vault UI's
 * query semantics are unit-tested on the JVM.
 */

/** Distinct non-empty folder names (trimmed), sorted case-insensitively, deduped case-insensitively. */
fun foldersOf(accounts: List<VaultAccount>): List<String> {
    val seen = HashSet<String>()
    val result = ArrayList<String>()
    for (account in accounts) {
        val folder = account.folder.trim()
        if (folder.isEmpty()) continue
        val key = folder.lowercase()
        if (seen.add(key)) result.add(folder)
    }
    return result.sortedBy { it.lowercase() }
}

/**
 * Filter accounts by a free-text [query] (matches issuer, label or folder, case-insensitive)
 * and an optional [folder] (exact folder name, case-insensitive; null = all folders).
 * Order is preserved.
 */
fun filterAccounts(accounts: List<VaultAccount>, query: String, folder: String?): List<VaultAccount> {
    val q = query.trim().lowercase()
    val wantedFolder = folder?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
    return accounts.filter { account ->
        val folderOk = wantedFolder == null || account.folder.trim().lowercase() == wantedFolder
        val queryOk = q.isEmpty() ||
            account.issuer.lowercase().contains(q) ||
            account.label.lowercase().contains(q) ||
            account.folder.lowercase().contains(q)
        folderOk && queryOk
    }
}
