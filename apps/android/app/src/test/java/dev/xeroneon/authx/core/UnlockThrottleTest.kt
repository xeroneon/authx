package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockThrottleTest {

    @Test
    fun firstTwoFailuresHaveNoDelay() {
        val throttle = UnlockThrottle(clock = { 1_000L })
        assertEquals(0L, throttle.onFailure(1_000L))
        assertEquals(0L, throttle.onFailure(1_000L))
        assertEquals(2, throttle.failures)
        assertEquals(0L, throttle.remainingMs(1_000L))
    }

    @Test
    fun thirdFourthAndFifthFailuresEscalate() {
        val throttle = UnlockThrottle(clock = { 1_000L })
        throttle.onFailure(1_000L)
        throttle.onFailure(1_000L)
        assertEquals(5_000L, throttle.onFailure(1_000L))
        assertEquals(5_000L, throttle.remainingMs(1_000L))
        assertEquals(4_000L, throttle.remainingMs(2_000L))
        assertEquals(0L, throttle.remainingMs(6_000L))
        assertEquals(15_000L, throttle.onFailure(6_000L))
        assertEquals(30_000L, throttle.onFailure(30_000L))
        assertEquals(30_000L, throttle.onFailure(60_000L))
        assertEquals(30_000L, throttle.remainingMs(60_000L))
        assertEquals(0L, throttle.remainingMs(90_000L))
    }

    @Test
    fun successResetsFailuresAndLockout() {
        val throttle = UnlockThrottle(clock = { 1_000L })
        throttle.onFailure(1_000L)
        throttle.onFailure(1_000L)
        throttle.onFailure(1_000L)
        assertTrue(throttle.remainingMs(1_000L) > 0L)
        throttle.onSuccess()
        assertEquals(0, throttle.failures)
        assertEquals(0L, throttle.remainingMs(1_000L))
        assertEquals(0L, throttle.onFailure(1_000L))
    }

    @Test
    fun clockIsInjectable() {
        var now = 100L
        val throttle = UnlockThrottle { now }
        throttle.onFailure()
        throttle.onFailure()
        throttle.onFailure()
        assertEquals(5_000L, throttle.remainingMs())
        now = 5_099L
        assertEquals(1L, throttle.remainingMs())
        now = 5_100L
        assertEquals(0L, throttle.remainingMs())
        throttle.onFailure()
        assertEquals(15_000L, throttle.remainingMs())
    }
}
