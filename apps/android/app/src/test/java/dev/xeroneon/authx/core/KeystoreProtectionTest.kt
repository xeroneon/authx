package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeystoreProtectionTest {

    @Test
    fun labelsCoverAllSecurityLevels() {
        assertEquals("StrongBox", KeystoreProtection.label(KeystoreSecurity.STRONGBOX))
        assertEquals("Hardware-backed (TEE)", KeystoreProtection.label(KeystoreSecurity.TEE))
        assertEquals("Software-backed", KeystoreProtection.label(KeystoreSecurity.SOFTWARE))
        assertEquals("Unknown", KeystoreProtection.label(KeystoreSecurity.UNKNOWN))
        assertEquals("Unknown", KeystoreProtection.label(null))
        assertNotEquals(KeystoreProtection.label(KeystoreSecurity.TEE), KeystoreProtection.label(KeystoreSecurity.STRONGBOX))
    }

    @Test
    fun settingsSubtitleExplainsWhenNotEnrolled() {
        val off = KeystoreProtection.settingsSubtitle(KeystoreSecurity.TEE, enrolled = false)
        assertTrue(off.contains("Off"))
        assertTrue(off.contains("biometric unlock"))
        assertFalse(off.contains("TEE"))
        assertFalse(off.contains("Unknown"))
    }

    @Test
    fun settingsSubtitleNamesEachBacking() {
        assertTrue(
            KeystoreProtection.settingsSubtitle(KeystoreSecurity.STRONGBOX, enrolled = true)
                .startsWith("StrongBox"),
        )
        assertTrue(
            KeystoreProtection.settingsSubtitle(KeystoreSecurity.TEE, enrolled = true)
                .startsWith("Hardware-backed (TEE)"),
        )
        val software = KeystoreProtection.settingsSubtitle(KeystoreSecurity.SOFTWARE, enrolled = true)
        assertTrue(software.startsWith("Software-backed"))
        assertTrue(software.contains("no hardware keystore"))
        assertTrue(
            KeystoreProtection.settingsSubtitle(KeystoreSecurity.UNKNOWN, enrolled = true)
                .startsWith("Unknown"),
        )
        assertTrue(
            KeystoreProtection.settingsSubtitle(null, enrolled = true).startsWith("Unknown"),
        )
    }
}
