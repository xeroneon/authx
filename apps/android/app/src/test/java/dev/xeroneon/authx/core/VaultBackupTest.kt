package dev.xeroneon.authx.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class VaultBackupTest {

    private val accounts = listOf(
        VaultAccount(
            id = "a1",
            issuer = "GitHub",
            label = "octocat",
            secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ",
            algorithm = OtpAlgorithms.SHA1,
            digits = 6,
            period = 30,
            createdAt = 1000L,
        ),
        VaultAccount(
            id = "a2",
            issuer = "ACME Co",
            label = "john@example.com",
            secret = "HXDMVJECJJWSRB3HWIZR4IFUGFTMXBOZ",
            algorithm = OtpAlgorithms.SHA256,
            digits = 8,
            period = 60,
            createdAt = 2000L,
        ),
    )
    private val payload = VaultPayload(version = 1, accounts = accounts)
    private val passphrase = "backup-passphrase-123"

    private fun flipCiphertext(backupJson: String): String {
        val root = Json.parseToJsonElement(backupJson).jsonObject.toMutableMap()
        val vault = root.getValue("vault").jsonObject.toMutableMap()
        val ct = vault.getValue("ciphertext").jsonPrimitive.content
        val flipped = if (ct[10] == 'A') 'B' else 'A'
        vault["ciphertext"] = JsonPrimitive(ct.substring(0, 10) + flipped + ct.substring(11))
        root["vault"] = JsonObject(vault)
        return JsonObject(root).toString()
    }

    @Test
    fun roundTripWithFastIterations() {
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 123456L, iterations = 12_000)
        val decoded = VaultBackup.decode(encoded, passphrase)
        assertEquals(payload, decoded)
    }

    @Test
    fun envelopeShapeAndNoPlaintextLeak() {
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 123456L, iterations = 12_000)
        val root = Json.parseToJsonElement(encoded).jsonObject
        assertEquals("authx-backup", root.getValue("format").jsonPrimitive.content)
        assertEquals(1, root.getValue("version").jsonPrimitive.content.toInt())
        assertEquals(123456L, root.getValue("createdAt").jsonPrimitive.content.toLong())
        assertEquals("AES-256-GCM", root.getValue("vault").jsonObject.getValue("algorithm").jsonPrimitive.content)
        assertFalse(encoded.contains("GitHub"))
        assertFalse(encoded.contains("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"))
    }

    @Test
    fun wrongPassphraseIsRejected() {
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 1L, iterations = 12_000)
        try {
            VaultBackup.decode(encoded, "not-the-backup-passphrase")
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            assertTrue(e.message!!.contains("Wrong backup passphrase"))
        }
    }

    @Test
    fun tamperedCiphertextIsRejected() {
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 1L, iterations = 12_000)
        try {
            VaultBackup.decode(flipCiphertext(encoded), passphrase)
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            assertTrue(e.message!!.contains("Wrong backup passphrase"))
        }
    }

    @Test
    fun wrongFormatAndVersionAreRejected() {
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 1L, iterations = 12_000)
        val wrongFormat = encoded.replace("\"format\":\"authx-backup\"", "\"format\":\"something-else\"")
        try {
            VaultBackup.decode(wrongFormat, passphrase); fail()
        } catch (e: VaultCryptoException) {
            assertTrue(e.message!!.contains("valid AuthX backup"))
        }
        val wrongVersion = encoded.replace("\"version\":1", "\"version\":2")
        try {
            VaultBackup.decode(wrongVersion, passphrase); fail()
        } catch (e: VaultCryptoException) {
            assertTrue(e.message!!.contains("Unsupported backup version"))
        }
        try {
            VaultBackup.decode("not json", passphrase); fail()
        } catch (e: VaultCryptoException) {
            assertTrue(e.message!!.contains("valid AuthX backup"))
        }
    }

    @Test
    fun detectorRecognisesBackup() {
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 1L, iterations = 12_000)
        assertEquals(ImportKind.AuthxBackup, ImportDetector.detect(encoded))
        assertEquals(ImportKind.AuthxBackup, ImportDetector.detect("\uFEFF  \n" + encoded))
    }

    @Test
    fun emptyPayloadRoundTrips() {
        val encoded = VaultBackup.encode(VaultPayload(), passphrase, createdAt = 5L, iterations = 12_000)
        assertEquals(emptyList<VaultAccount>(), VaultBackup.decode(encoded, passphrase).accounts)
    }

    @Test
    fun hotpAccountRoundTripsThroughEncryptedBackup() {
        val hotp = VaultAccount(
            id = "h1",
            issuer = "HOTP Co",
            label = "alice",
            secret = "JBSWY3DPEHPK3PXP",
            type = OtpType.HOTP,
            counter = 1234567890123L,
            createdAt = 7L,
        )
        val payload = VaultPayload(version = 1, accounts = listOf(hotp))
        val encoded = VaultBackup.encode(payload, passphrase, createdAt = 1L, iterations = 12_000)
        val decoded = VaultBackup.decode(encoded, passphrase)
        assertEquals(payload, decoded)
        assertEquals(OtpType.HOTP, decoded.accounts.single().type)
        assertEquals(1234567890123L, decoded.accounts.single().counter)
    }
}
