package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Fixtures `ente_backup_small.json` and `ente_backup_interactive.json` were produced with
 * PyNaCl's libsodium `crypto_secretstream_xchacha20poly1305` + argon2-cffi (Argon2id v1.3),
 * i.e. independently of this implementation, matching Ente Auth's export v1 layout.
 */
class EnteBackupTest {

    private val password = "ente-export-password"

    private fun fixture(name: String): String =
        javaClass.classLoader!!.getResourceAsStream(name)!!.bufferedReader(Charsets.UTF_8).readText()

    @Test
    fun decryptsSmallFixture() {
        val text = fixture("ente_backup_small.json")
        assertEquals(ImportKind.EnteEncrypted, ImportDetector.detect(text))
        assertTrue(EnteBackup.looksLike(text))
        val plain = EnteBackup.decrypt(text, password)
        val expected = "otpauth://totp/GitHub:octocat?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=GitHub\n" +
            "otpauth://totp/ACME%20Co:john@example.com?secret=HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ&issuer=ACME%20Co&algorithm=SHA256&digits=8&period=60\n"
        assertEquals(expected, plain)
        val parsed = OtpAuthTextParser.parseMany(plain)
        assertEquals(2, parsed.params.size)
        assertEquals("GitHub", parsed.params[0].issuer)
        assertEquals("octocat", parsed.params[0].label)
        assertEquals("ACME Co", parsed.params[1].issuer)
        assertEquals(OtpAlgorithms.SHA256, parsed.params[1].algorithm)
        assertEquals(8, parsed.params[1].digits)
        assertEquals(60, parsed.params[1].period)
    }

    @Test
    fun decryptsInteractiveParamsFixture() {
        // Real-world Ente params: memLimit 64 MiB, opsLimit 2 (Argon2 INTERACTIVE-ish).
        val text = fixture("ente_backup_interactive.json")
        val plain = EnteBackup.decrypt(text, password)
        assertTrue(plain.startsWith("otpauth://totp/GitHub:octocat?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
        assertEquals(2, OtpAuthTextParser.parseMany(plain).params.size)
    }

    @Test
    fun wrongPasswordFails() {
        val text = fixture("ente_backup_small.json")
        try {
            EnteBackup.decrypt(text, "wrong-password")
            fail("expected EnteImportException")
        } catch (e: EnteImportException) {
            assertTrue(e.incorrectPassword)
            assertTrue(e.message!!.contains("Incorrect password"))
        }
    }

    @Test
    fun tamperedCiphertextFails() {
        val text = fixture("ente_backup_small.json")
        val marker = "\"encryptedData\": \""
        val start = text.indexOf(marker) + marker.length
        val pos = start + 20
        val original = text[pos]
        val replacement = if (original == 'A') 'B' else 'A'
        val tampered = text.substring(0, pos) + replacement + text.substring(pos + 1)
        try {
            EnteBackup.decrypt(tampered, password)
            fail("expected EnteImportException")
        } catch (e: EnteImportException) {
            assertTrue(e.incorrectPassword)
        }
    }

    @Test
    fun tamperedHeaderFails() {
        val text = fixture("ente_backup_small.json")
        val marker = "\"encryptionNonce\": \""
        val pos = text.indexOf(marker) + marker.length + 4
        val original = text[pos]
        val tampered = text.substring(0, pos) + (if (original == 'A') 'B' else 'A') + text.substring(pos + 1)
        try {
            EnteBackup.decrypt(tampered, password)
            fail("expected EnteImportException")
        } catch (e: EnteImportException) {
            assertTrue(e.incorrectPassword)
        }
    }

    @Test
    fun rejectsBadShapeAndUnsupportedVersionsAndParams() {
        val text = fixture("ente_backup_small.json")
        try {
            EnteBackup.decrypt("not json", password); fail()
        } catch (e: EnteImportException) {
            assertTrue(e.message!!.contains("valid Ente Auth"))
        }
        try {
            EnteBackup.decrypt(text.replace("\"version\": 1", "\"version\": 2"), password); fail()
        } catch (e: EnteImportException) {
            assertTrue(e.message!!.contains("Unsupported Ente export version"))
        }
        try {
            EnteBackup.decrypt(text.replace("\"memLimit\": 65536", "\"memLimit\": 1000"), password); fail()
        } catch (e: EnteImportException) {
            assertTrue(e.message!!.contains("key-derivation"))
        }
        try {
            EnteBackup.decrypt(text.replace("\"opsLimit\": 1", "\"opsLimit\": 0"), password); fail()
        } catch (e: EnteImportException) {
            assertTrue(e.message!!.contains("key-derivation"))
        }
        try {
            EnteBackup.decrypt(text.replace("\"memLimit\": 65536", "\"memLimit\": 900000000"), password); fail()
        } catch (e: EnteImportException) {
            assertTrue(e.message!!.contains("memory") || e.message!!.contains("key-derivation"))
        }
    }

    @Test
    fun detectorAndLooksLikeRejectOtherJson() {
        assertFalse(EnteBackup.looksLike("{\"hello\":1}"))
        assertFalse(EnteBackup.looksLike("otpauth://totp/A:b?secret=JBSWY3DPEHPK3PXP"))
    }
}
