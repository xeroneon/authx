package dev.xeroneon.authx.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * RFC test vectors. If this file ever goes red, the authenticator is wrong — stop.
 * - RFC 4226 Appendix D: HOTP SHA-1 vectors (secret "12345678901234567890").
 * - RFC 6238 Appendix B: TOTP SHA-1 / SHA-256 / SHA-512 vectors (8-digit codes).
 */
class TotpEngineTest {

    private val sha1Secret = "12345678901234567890".toByteArray()
    private val sha256Secret = "12345678901234567890123456789012".toByteArray()
    private val sha512Secret =
        "1234567890123456789012345678901234567890123456789012345678901234".toByteArray()

    @Test
    fun base32DecodesRfcSha1Secret() {
        assertArrayEquals(
            sha1Secret,
            Base32.decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"),
        )
    }

    @Test
    fun base32IsCaseInsensitiveAndIgnoresPaddingAndSpaces() {
        assertArrayEquals(sha1Secret, Base32.decode("gezd gnbv gy3t qojq gezd gnbv gy3t qojq===="))
        // Classic vector: "JBSWY3DPEHPK3PXP" == "Hello!\xDE\xAD\xBE\xEF"
        assertArrayEquals(
            byteArrayOf(0x48, 0x65, 0x6c, 0x6c, 0x6f, 0x21, 0xde.toByte(), 0xad.toByte(), 0xbe.toByte(), 0xef.toByte()),
            Base32.decode("jbsw y3dp ehpk 3pxp"),
        )
    }

    @Test
    fun hotpRfc4226Vectors() {
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489",
        )
        expected.forEachIndexed { counter, code ->
            assertEquals(
                "counter=$counter",
                code,
                TotpEngine.hotp(sha1Secret, counter.toLong()),
            )
        }
    }

    @Test
    fun totpRfc6238Sha1Vectors() {
        val vectors = listOf(
            59L to "94287082",
            1111111109L to "07081804",
            1111111111L to "14050471",
            1234567890L to "89005924",
            2000000000L to "69279037",
            20000000000L to "65353130",
        )
        for ((epoch, code) in vectors) {
            assertEquals(
                "sha1 @ $epoch",
                code,
                TotpEngine.totp(sha1Secret, epoch, digits = 8, algorithm = TotpEngine.HMAC_SHA1),
            )
        }
    }

    @Test
    fun totpRfc6238Sha256Vectors() {
        val vectors = listOf(
            59L to "46119246",
            1111111109L to "68084774",
            1111111111L to "67062674",
            1234567890L to "91819424",
            2000000000L to "90698825",
            20000000000L to "77737706",
        )
        for ((epoch, code) in vectors) {
            assertEquals(
                "sha256 @ $epoch",
                code,
                TotpEngine.totp(sha256Secret, epoch, digits = 8, algorithm = TotpEngine.HMAC_SHA256),
            )
        }
    }

    @Test
    fun totpRfc6238Sha512Vectors() {
        val vectors = listOf(
            59L to "90693936",
            1111111109L to "25091201",
            1111111111L to "99943326",
            1234567890L to "93441116",
            2000000000L to "38618901",
            20000000000L to "47863826",
        )
        for ((epoch, code) in vectors) {
            assertEquals(
                "sha512 @ $epoch",
                code,
                TotpEngine.totp(sha512Secret, epoch, digits = 8, algorithm = TotpEngine.HMAC_SHA512),
            )
        }
    }

    @Test
    fun defaultCodeIsSixDigitsAndPeriodIsThirtySeconds() {
        assertEquals("287082", TotpEngine.totp(sha1Secret, 59))
        assertEquals(23L, TotpEngine.secondsRemaining(7, 30))
    }
}
