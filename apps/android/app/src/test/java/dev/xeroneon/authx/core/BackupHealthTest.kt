package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupHealthTest {

    private val now = 1_800_000_000_000L
    private val hour = 60L * 60L * 1000L
    private val day = BackupHealth.DAY_MS

    @Test
    fun neverBackedUpShowsGuidance() {
        assertEquals("Never — export an encrypted backup you can restore from", BackupHealth.status(0L, now))
        assertTrue(BackupHealth.isStale(0L, now))
        assertEquals("No encrypted backup yet — create one in Settings → Backup", BackupHealth.nudge(0L, now))
    }

    @Test
    fun formatsRelativeStatus() {
        assertEquals("Last backup: just now", BackupHealth.status(now - 10_000L, now))
        assertEquals("Last backup: 1 hour ago", BackupHealth.status(now - hour, now))
        assertEquals("Last backup: 5 hours ago", BackupHealth.status(now - 5 * hour, now))
        assertEquals("Last backup: 1 day ago", BackupHealth.status(now - day, now))
        assertEquals("Last backup: 12 days ago", BackupHealth.status(now - 12 * day, now))
        // Clock skew (timestamp in the future) is treated as just now.
        assertEquals("Last backup: just now", BackupHealth.status(now + 9 * hour, now))
    }

    @Test
    fun staleNudgeOnlyAfterSevenDays() {
        assertFalse(BackupHealth.isStale(now - 6 * day, now))
        assertNull(BackupHealth.nudge(now - 6 * day, now))
        assertTrue(BackupHealth.isStale(now - 7 * day, now))
        assertEquals(
            "Last encrypted backup was 7 days ago — create a fresh one in Settings",
            BackupHealth.nudge(now - 7 * day, now),
        )
        assertTrue(BackupHealth.nudge(now - 7 * day - 1, now)!!.contains("7 days ago"))
        assertTrue(BackupHealth.nudge(now - 14 * day, now)!!.contains("14 days ago"))
        assertTrue(BackupHealth.nudge(now - 2 * day, now) == null)
    }

    @Test
    fun staleThresholdIsSevenDays() {
        assertEquals(7, BackupHealth.STALE_AFTER_DAYS)
        assertEquals(0L, BackupHealth.DAY_MS % 3_600_000L)
    }
}
