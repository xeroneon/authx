package dev.xeroneon.authx.core

/**
 * In-memory passphrase throttling for the unlock screen. The first two wrong entries fail
 * immediately; the 3rd imposes a 5 s wait, the 4th 15 s, and the 5th onward 30 s. The wait
 * only blocks new attempts until it elapses — it never modifies or wipes the vault, and a
 * successful unlock resets the counters. Pure Kotlin with an injectable clock for tests.
 */
class UnlockThrottle(private val clock: () -> Long = { System.currentTimeMillis() }) {

    var failures: Int = 0
        private set
    private var lockedUntilMs: Long = 0L

    /** Remaining wait before another passphrase attempt is allowed. */
    fun remainingMs(now: Long = clock()): Long = (lockedUntilMs - now).coerceAtLeast(0L)

    /** Record a failed unlock and return the delay (ms) imposed before the next attempt. */
    fun onFailure(now: Long = clock()): Long {
        failures++
        val delay = when {
            failures < 3 -> 0L
            failures == 3 -> 5_000L
            failures == 4 -> 15_000L
            else -> 30_000L
        }
        if (delay > 0L) lockedUntilMs = now + delay
        return delay
    }

    fun onSuccess() {
        failures = 0
        lockedUntilMs = 0L
    }
}
