package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ExtraImportsTest {

    private val secret = "JBSWY3DPEHPK3PXP"

    @Test
    fun detectsAegis2FasAndEncryptedAegisJson() {
        val aegisPlain = """{"version":1,"header":{},"db":{"version":2,"entries":[]}}"""
        val aegisEncrypted = """{"version":1,"header":{"slots":[]},"db":"QUJDRA=="}"""
        val twoFas = """{"schemaVersion":3,"services":[]}"""
        val other = """{"services":"nope"}"""
        assertEquals(ImportKind.AegisPlain, ImportDetector.detect(aegisPlain))
        assertEquals(ImportKind.AegisEncrypted, ImportDetector.detect(aegisEncrypted))
        assertEquals(ImportKind.TwoFasPlain, ImportDetector.detect(twoFas))
        assertEquals(ImportKind.Unknown, ImportDetector.detect(other))
        assertEquals(
            ImportKind.GoogleMigration,
            ImportDetector.detect("otpauth-migration://offline?data=AAAA"),
        )
    }

    @Test
    fun parsesAegisPlainEntries() {
        val json = """
        {
          "version": 1,
          "header": {"slots": null, "params": null},
          "db": {
            "version": 2,
            "entries": [
              {
                "type": "totp",
                "uuid": "u1",
                "name": "GitHub:octocat",
                "issuer": "GitHub",
                "info": {"secret": "JBSWY3DPEHPK3PXP", "algo": "SHA256", "digits": 8, "period": 60}
              },
              {
                "type": "hotp",
                "uuid": "u2",
                "name": "HOTP Co:alice",
                "issuer": "HOTP Co",
                "info": {"secret": "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", "algo": "SHA1", "digits": 6, "counter": 4}
              },
              {
                "type": "steam",
                "uuid": "u3",
                "name": "Steam:alice",
                "info": {"secret": "JBSWY3DPEHPK3PXP"}
              },
              {
                "type": "totp",
                "uuid": "u4",
                "name": "Broken",
                "info": {"secret": "not base32!!", "algo": "SHA1", "digits": 6, "period": 30}
              },
              {
                "type": "totp",
                "uuid": "u5",
                "name": "BadAlgo",
                "info": {"secret": "JBSWY3DPEHPK3PXP", "algo": "MD5", "digits": 6, "period": 30}
              }
            ]
          }
        }
        """.trimIndent()
        val result = AegisImport.parse(json)
        assertEquals(2, result.params.size)
        assertEquals(3, result.skipped)

        val totp = result.params[0]
        assertEquals("totp", totp.type)
        assertEquals("GitHub", totp.issuer)
        assertEquals("octocat", totp.label)
        assertEquals(OtpAlgorithms.SHA256, totp.algorithm)
        assertEquals(8, totp.digits)
        assertEquals(60, totp.period)

        val hotp = result.params[1]
        assertEquals("hotp", hotp.type)
        assertEquals("HOTP Co", hotp.issuer)
        assertEquals("alice", hotp.label)
        assertEquals(4L, hotp.counter)
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", hotp.secret)
    }

    @Test
    fun aegisNameWithoutIssuerSplitsOnColon() {
        val json = """{"db":{"entries":[{"type":"totp","name":"ACME Co:jane@example.com","info":{"secret":"$secret"}}]}}"""
        val result = AegisImport.parse(json)
        assertEquals(1, result.params.size)
        assertEquals("ACME Co", result.params[0].issuer)
        assertEquals("jane@example.com", result.params[0].label)
        assertEquals(6, result.params[0].digits)
        assertEquals(30, result.params[0].period)
    }

    @Test
    fun rejectsEncryptedAegisWithClearMessage() {
        val encrypted = """{"version":1,"header":{"slots":[]},"db":"QUJDRA=="}"""
        try {
            AegisImport.parse(encrypted)
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("Encrypted Aegis backups aren't supported"))
        }
    }

    @Test
    fun parsesTwoFasServices() {
        val json = """
        {
          "schemaVersion": 3,
          "services": [
            {
              "id": "s1",
              "name": "GitHub",
              "secret": "JBSWY3DPEHPK3PXP",
              "updatedAt": 1700000000,
              "otp": {
                "token": "JBSWY3DPEHPK3PXP",
                "account": "octocat",
                "issuer": "GitHub",
                "period": 30,
                "digits": 6,
                "algorithm": "SHA1"
              },
              "order": 1
            },
            {
              "id": "s2",
              "name": "HOTP Co",
              "updatedAt": 1700000000,
              "otp": {
                "token": "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
                "account": "alice",
                "issuer": "HOTP Co",
                "type": "hotp",
                "counter": 9,
                "digits": 8,
                "algorithm": "SHA512"
              }
            },
            {
              "id": "s3",
              "name": "Legacy",
              "secret": "JBSWY3DPEHPK3PXP"
            },
            {
              "id": "s4",
              "name": "EncryptedOrBroken",
              "data": "xyz"
            }
          ]
        }
        """.trimIndent()
        val result = TwoFasImport.parse(json)
        assertEquals(3, result.params.size)
        assertEquals(1, result.skipped)

        val github = result.params[0]
        assertEquals("GitHub", github.issuer)
        assertEquals("octocat", github.label)
        assertEquals("totp", github.type)
        assertEquals(OtpAlgorithms.SHA1, github.algorithm)

        val hotp = result.params[1]
        assertEquals("hotp", hotp.type)
        assertEquals("HOTP Co", hotp.issuer)
        assertEquals("alice", hotp.label)
        assertEquals(9L, hotp.counter)
        assertEquals(8, hotp.digits)
        assertEquals(OtpAlgorithms.SHA512, hotp.algorithm)

        val legacy = result.params[2]
        assertEquals("Legacy", legacy.issuer)
        assertEquals("", legacy.label)
        assertEquals("totp", legacy.type)
    }

    @Test
    fun rejectsNonJsonAndEmptyExports() {
        for (text in listOf("", "not json", "{", "[]", """{"db":{}}""", """{"db":{"entries":[]}}""", """{"services":[]}""")) {
            try {
                AegisImport.parse(text)
                fail("Expected IllegalArgumentException for $text")
            } catch (e: IllegalArgumentException) {
                assertNotNull(e.message)
            }
        }
        for (text in listOf("", "not json", "{}", """{"db":{"entries":[]}}""", """{"services":[]}""")) {
            try {
                TwoFasImport.parse(text)
                fail("Expected IllegalArgumentException for $text")
            } catch (e: IllegalArgumentException) {
                assertNotNull(e.message)
            }
        }
    }

    @Test
    fun base32EncoderMatchesDecoderAndRfcSecret() {
        assertEquals("JBSWY3DPEHPK3PXP", Base32.encode(Base32.decode("JBSWY3DPEHPK3PXP")))
        assertEquals(
            "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
            Base32.encode("12345678901234567890".toByteArray(Charsets.US_ASCII)),
        )
        assertEquals("", Base32.encode(ByteArray(0)))
    }
}
