package dev.xeroneon.authx.core

/**
 * Pure rules for the backup-health indicator in Settings and the stale-backup nudge on the
 * vault list. Timestamps are epoch milliseconds; `lastBackupAt <= 0` means "never".
 */
object BackupHealth {

    const val KEY_LAST_BACKUP_AT = "last_backup_at"
    const val STALE_AFTER_DAYS = 7
    const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val HOUR_MS = 60L * 60L * 1000L

    fun status(lastBackupAt: Long, now: Long): String {
        if (lastBackupAt <= 0L) return "Never — export an encrypted backup you can restore from"
        val elapsed = (now - lastBackupAt).coerceAtLeast(0L)
        return when {
            elapsed < HOUR_MS -> "Last backup: just now"
            elapsed < DAY_MS -> {
                val hours = (elapsed / HOUR_MS).coerceAtLeast(1L)
                "Last backup: $hours hour${if (hours == 1L) "" else "s"} ago"
            }
            else -> {
                val days = elapsed / DAY_MS
                "Last backup: $days day${if (days == 1L) "" else "s"} ago"
            }
        }
    }

    fun isStale(lastBackupAt: Long, now: Long): Boolean =
        lastBackupAt <= 0L || now - lastBackupAt >= STALE_AFTER_DAYS * DAY_MS

    /** Banner text for the vault list, or null when a recent encrypted backup exists. */
    fun nudge(lastBackupAt: Long, now: Long): String? {
        if (!isStale(lastBackupAt, now)) return null
        if (lastBackupAt <= 0L) {
            return "No encrypted backup yet — create one in Settings → Backup"
        }
        val days = ((now - lastBackupAt) / DAY_MS).coerceAtLeast(1L)
        return "Last encrypted backup was $days day${if (days == 1L) "" else "s"} ago — create a fresh one in Settings"
    }
}
