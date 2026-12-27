package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

/**
 * Robustness checks for the untrusted-input surfaces (imports, parsers, backups, QR).
 * Fuzz-style loops are deterministic (fixed seed) and only assert the documented failure
 * mode: malformed input must throw the typed IllegalArgumentException / VaultCryptoException
 * / EnteImportException (never an unexpected crash), and total functions must never throw.
 */
class RobustnessTest {

    private val random = Random(0x41757468) // deterministic

    private fun fuzzyString(maxLen: Int = 160): String {
        val alphabet = "otpauth://hotpmigration0123456789?&=%,ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz:/+ -_\n\t{}\"\\<>[]"
        val len = random.nextInt(maxLen + 1)
        return buildString(len) {
            repeat(len) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    private inline fun expectIllegalArgument(label: String, block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalArgumentException) {
            assertNotNull(e.message)
        } catch (e: Throwable) {
            fail("$label threw unexpected ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    @Test
    fun planImportMatchesMergeSemantics() {
        val secret = "JBSWY3DPEHPK3PXP"
        val existing = listOf(
            VaultAccount(id = "e1", issuer = "GitHub", label = "octocat", secret = secret),
            VaultAccount(id = "e2", issuer = "HOTP", label = "alice", secret = secret, type = OtpType.HOTP, counter = 3),
        )
        val incoming = listOf(
            VaultAccount(id = "a", issuer = " github ", label = "OCTOCAT", secret = secret.lowercase()),
            VaultAccount(id = "b", issuer = "GitHub", label = "octocat", secret = secret),
            VaultAccount(id = "c", issuer = "GitHub", label = "new", secret = secret),
            VaultAccount(id = "d", issuer = "GitHub", label = "new", secret = secret), // duplicate within batch
            VaultAccount(id = "e", issuer = "NewCo", label = "", secret = secret),
        )
        val plan = planImport(existing, incoming)
        assertEquals(2, plan.toImport.size)
        assertEquals(3, plan.duplicates)
        assertEquals(listOf("c", "e"), plan.toImport.map { it.id })
        val merged = mergeAccounts(existing, incoming, nowMillis = 42, newId = { "gen" })
        assertEquals(plan.toImport.size, merged.imported)
        assertEquals(plan.duplicates, merged.skippedDuplicates)
        assertEquals(existing.size + plan.toImport.size, merged.accounts.size)
    }

    @Test
    fun detectorNeverThrowsOnFuzzyInput() {
        repeat(600) {
            val input = fuzzyString()
            val kind = ImportDetector.detect(input)
            assertNotNull(kind)
        }
        // A deeply nested JSON opener must be classified safely, never crash.
        assertEquals(ImportKind.Unknown, ImportDetector.detect("{\"a\":".repeat(5000)))
    }

    @Test
    fun otpAuthParserOnlyThrowsIllegalArgumentExceptionOnFuzzyInput() {
        repeat(800) {
            val prefix = if (it % 2 == 0) "otpauth://" else ""
            val input = prefix + fuzzyString(90)
            expectIllegalArgument("OtpAuthParser") { OtpAuthParser.parse(input) }
        }
    }

    @Test
    fun otpAuthTextParserNeverThrowsOnFuzzyInput() {
        repeat(400) {
            val parsed = OtpAuthTextParser.parseMany(fuzzyString(240))
            assertTrue(parsed.params.size >= 0)
            assertTrue(parsed.skipped >= 0)
        }
    }

    @Test
    fun googleMigrationOnlyThrowsIllegalArgumentExceptionOnFuzzyInput() {
        repeat(600) {
            val raw = when (it % 3) {
                0 -> fuzzyString(120)
                1 -> "otpauth-migration://offline?data=" + fuzzyString(120)
                else -> "otpauth-migration://" + fuzzyString(120)
            }
            expectIllegalArgument("GoogleMigration") { GoogleMigration.parse(raw) }
        }
        // Random bytes that are valid base64url but arbitrary protobuf.
        repeat(100) {
            val bytes = ByteArray(random.nextInt(64))
            random.nextBytes(bytes)
            val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
            expectIllegalArgument("GoogleMigration(raw bytes)") {
                GoogleMigration.parse("otpauth-migration://offline?data=$b64")
            }
        }
    }

    @Test
    fun aegisAndTwoFasOnlyThrowIllegalArgumentExceptionOnFuzzyJson() {
        repeat(300) {
            val json = when (it % 4) {
                0 -> fuzzyString(200)
                1 -> """{"db":{"entries":[{"type":"${fuzzyString(15)}","name":"${fuzzyString(20)}","info":{"secret":"${fuzzyString(20)}","algo":"${fuzzyString(10)}","digits":${random.nextInt(20)},"period":${random.nextInt(400)}}}]}}"""
                2 -> """{"services":[{"otp":{"token":"${fuzzyString(30)}","issuer":"${fuzzyString(20)}","digits":${random.nextInt(20)},"period":${random.nextInt(400)}}}]}"""
                else -> """{"db":{"entries":[${
                    (0 until random.nextInt(5)).joinToString(",") { "\"${fuzzyString(20)}\"" }
                }]}}"""
            }
            expectIllegalArgument("AegisImport") { AegisImport.parse(json) }
            expectIllegalArgument("TwoFasImport") { TwoFasImport.parse(json) }
        }
    }

    @Test
    fun malformedBackupsAndEnteFilesFailWithTypedErrors() {
        val samples = listOf(
            "",
            "{",
            "null",
            "[]",
            """{"format":"authx-backup"}""",
            """{"format":"authx-backup","version":99}""",
            """{"format":"authx-backup","version":1,"kdf":{},"key":{},"vault":{}}""",
            """{"version":1,"kdfParams":{"memLimit":0,"opsLimit":0,"salt":"x"},"encryptedData":"x","encryptionNonce":"x"}""",
            """{"version":1,"kdfParams":{"memLimit":8192,"opsLimit":1,"salt":"AAAA"},"encryptedData":"AAAA","encryptionNonce":"AAAA"}""",
        )
        for (sample in samples) {
            try {
                VaultBackup.decode(sample, "irrelevant")
                fail("Expected VaultCryptoException for: $sample")
            } catch (e: VaultCryptoException) {
                assertNotNull(e.message)
            } catch (e: Exception) {
                fail("Unexpected ${e.javaClass.simpleName} for VaultBackup: ${e.message}")
            }
        }
        for (sample in samples) {
            try {
                EnteBackup.decrypt(sample, "irrelevant")
                fail("Expected EnteImportException for: $sample")
            } catch (e: EnteImportException) {
                assertNotNull(e.message)
            } catch (e: Exception) {
                fail("Unexpected ${e.javaClass.simpleName} for EnteBackup: ${e.message}")
            }
        }
    }

    @Test
    fun qrDecoderReturnsNullForRandomOrShortBuffers() {
        repeat(80) {
            val w = random.nextInt(120)
            val h = random.nextInt(120)
            val buf = ByteArray((w * h).coerceAtLeast(0))
            random.nextBytes(buf)
            val result = QrDecoder.decode(buf, w, h)
            // Random noise may decode to nothing (or, exceedingly rarely, some QR-like text),
            // but it must never throw or hang.
            if (result != null) assertTrue(result.isNotEmpty())
        }
        assertEquals(null, QrDecoder.decode(ByteArray(0), -1, 10))
        assertEquals(null, QrDecoder.decode(ByteArray(10), 10, 10)) // shorter than width*height
        assertEquals(null, QrDecoder.decode(ByteArray(100), 10, 10)) // noise/black
    }
}
