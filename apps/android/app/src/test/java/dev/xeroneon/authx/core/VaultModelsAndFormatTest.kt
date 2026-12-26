package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class VaultModelsAndFormatTest {

    private val sha1Secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" // RFC 6238 SHA-1 secret
    private val sha256Secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA===="

    // --- CodeFormat ---

    @Test
    fun formatsSixAndEightDigitCodes() {
        assertEquals("123 456", CodeFormat.format("123456"))
        assertEquals("1234 5678", CodeFormat.format("12345678"))
        assertEquals("short", CodeFormat.format("short"))
    }

    @Test
    fun normalizesSecrets() {
        assertEquals("JBSWY3DPEHPK3PXP", CodeFormat.normalizeSecret(" jbsw y3dp-ehpk 3pxp== "))
        assertTrue(CodeFormat.isValidSecret("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
        assertFalse(CodeFormat.isValidSecret("not base32 !!"))
        assertFalse(CodeFormat.isValidSecret(""))
    }

    @Test
    fun invalidSecretGivesFriendlyError() {
        try {
            CodeFormat.normalizeSecret("!!!!")
            fail("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals("Secret key isn't valid Base32", e.message)
        }
        try {
            CodeFormat.normalizeSecret("   ")
            fail("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertEquals("Secret key is required", e.message)
        }
    }

    // --- VaultAccount display & codes ---

    @Test
    fun accountDisplayFallbacks() {
        val both = VaultAccount(id = "1", issuer = "GitHub", label = "octocat", secret = sha1Secret)
        assertEquals("GitHub", both.title())
        assertEquals("octocat", both.subtitle())

        val labelOnly = VaultAccount(id = "2", issuer = "  ", label = "alice@example.com", secret = sha1Secret)
        assertEquals("alice@example.com", labelOnly.title())
        assertEquals("", labelOnly.subtitle())

        val nothing = VaultAccount(id = "3", issuer = "", label = "  ", secret = sha1Secret)
        assertEquals("Account", nothing.title())
        assertEquals("", nothing.subtitle())

        val same = VaultAccount(id = "4", issuer = "GitHub", label = "GitHub", secret = sha1Secret)
        assertEquals("GitHub", same.title())
        assertEquals("", same.subtitle())
    }

    @Test
    fun accountGeneratesRfcCodes() {
        val account = VaultAccount(id = "1", issuer = "RFC", secret = sha1Secret)
        assertEquals("287082", account.codeAt(59))
        assertEquals("081804", account.codeAt(1111111109))
        assertEquals(23L, account.secondsRemainingAt(7))
    }

    @Test
    fun accountHonorsAlgorithmDigitsAndPeriod() {
        val eightDigit = VaultAccount(id = "1", issuer = "RFC", secret = sha1Secret, digits = 8)
        assertEquals("94287082", eightDigit.codeAt(59))

        val sha256 = VaultAccount(id = "2", issuer = "RFC", secret = sha256Secret, algorithm = OtpAlgorithms.SHA256, digits = 8)
        assertEquals("46119246", sha256.codeAt(59))

        val lowerAlgorithm = VaultAccount(id = "3", issuer = "RFC", secret = sha256Secret, algorithm = "sha-256", digits = 8)
        assertEquals("46119246", lowerAlgorithm.codeAt(59))

        // 60s period: epoch 59 is still in step 0 (same as epoch 0..59), epoch 60 is step 1.
        val sixty = VaultAccount(id = "4", issuer = "RFC", secret = sha1Secret, period = 60)
        assertEquals(sixty.codeAt(0), sixty.codeAt(59))
        assertEquals(1L, sixty.secondsRemainingAt(59))
    }

    @Test
    fun algorithmNormalization() {
        assertEquals(OtpAlgorithms.SHA1, OtpAlgorithms.normalize("sha1"))
        assertEquals(OtpAlgorithms.SHA1, OtpAlgorithms.normalize("HMAC-SHA1"))
        assertEquals(OtpAlgorithms.SHA256, OtpAlgorithms.normalize("SHA-256"))
        assertEquals(OtpAlgorithms.SHA512, OtpAlgorithms.normalize("sha_512"))
        assertEquals(null, OtpAlgorithms.normalize("MD5"))
        assertEquals(null, OtpAlgorithms.normalize(null))
        assertEquals(TotpEngine.HMAC_SHA256, OtpAlgorithms.hmacName(OtpAlgorithms.SHA256))
    }

    @Test
    fun sortAccountsIsCaseInsensitiveAndStable() {
        val list = listOf(
            VaultAccount(id = "1", issuer = "zeta", secret = sha1Secret),
            VaultAccount(id = "2", issuer = "Alpha", label = "b", secret = sha1Secret),
            VaultAccount(id = "3", issuer = "alpha", label = "a", secret = sha1Secret),
            VaultAccount(id = "4", issuer = "", label = "Beta", secret = sha1Secret),
        )
        val sorted = sortAccounts(list).map { it.id }
        assertEquals(listOf("3", "2", "4", "1"), sorted)
    }

    // --- HOTP accounts (RFC 4226) ---

    @Test
    fun hotpAccountUsesStoredCounterNotTime() {
        val account = VaultAccount(id = "1", issuer = "RFC", secret = sha1Secret, type = OtpType.HOTP, counter = 0L)
        assertTrue(account.isHotp)
        assertEquals("755224", account.codeAt(0))
        assertEquals("755224", account.codeAt(1_700_000_000)) // time has no effect on HOTP
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489",
        )
        expected.forEachIndexed { counter, code ->
            assertEquals(code, account.copy(counter = counter.toLong()).codeAt(59))
        }
        assertFalse(account.copy(type = OtpType.TOTP).isHotp)
    }

    @Test
    fun hotpHonorsDigitsAndAlgorithm() {
        // RFC 6238 Appendix B values at T=59 correspond to HOTP counter 1.
        val sha1Eight = VaultAccount(id = "1", issuer = "RFC", secret = sha1Secret, digits = 8, type = OtpType.HOTP, counter = 1)
        assertEquals("94287082", sha1Eight.codeAt(0))
        val sha256 = VaultAccount(id = "2", issuer = "RFC", secret = sha256Secret, algorithm = OtpAlgorithms.SHA256, digits = 8, type = OtpType.HOTP, counter = 1)
        assertEquals("46119246", sha256.codeAt(0))
        val sha512 = VaultAccount(
            id = "3", issuer = "RFC",
            secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNA=",
            algorithm = OtpAlgorithms.SHA512, digits = 8, type = OtpType.HOTP, counter = 1,
        )
        assertEquals("90693936", sha512.codeAt(0))
    }
}
