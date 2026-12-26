package dev.xeroneon.authx.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Base64

class VaultCryptoTest {

    private val payload = """{"version":1,"accounts":[]}"""
    private val passphrase = "correct horse battery staple"

    private fun flipBase64(b64: String): String {
        val bytes = Base64.getDecoder().decode(b64)
        bytes[bytes.size / 2] = (bytes[bytes.size / 2].toInt() xor 1).toByte()
        return Base64.getEncoder().encodeToString(bytes)
    }

    private fun mutateSection(env: String, sectionName: String, edit: (MutableMap<String, JsonElement>) -> Unit): String {
        val root = Json.parseToJsonElement(env).jsonObject.toMutableMap()
        val sectionMap = root.getValue(sectionName).jsonObject.toMutableMap()
        edit(sectionMap)
        root[sectionName] = JsonObject(sectionMap)
        return JsonObject(root).toString()
    }

    private fun assertCryptoFailure(block: () -> Unit) {
        try {
            block()
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            assertTrue(e.message!!.isNotBlank())
        }
    }

    @Test
    fun roundTrip() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)
        assertEquals(payload, VaultCrypto.decryptVaultJson(passphrase, envelope))
    }

    @Test
    fun envelopeHasExpectedShapeAndDefaultIterations() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload)
        val root = Json.parseToJsonElement(envelope).jsonObject
        assertEquals(1, root.getValue("version").jsonPrimitive.content.toInt())
        assertEquals("pbkdf2-sha256", root.getValue("kdf").jsonObject.getValue("algorithm").jsonPrimitive.content)
        assertEquals(210_000, root.getValue("kdf").jsonObject.getValue("iterations").jsonPrimitive.content.toInt())
        assertEquals("AES-256-GCM", root.getValue("vault").jsonObject.getValue("algorithm").jsonPrimitive.content)
        val iv = Base64.getDecoder().decode(root.getValue("vault").jsonObject.getValue("iv").jsonPrimitive.content)
        assertEquals(VaultCrypto.IV_BYTES, iv.size)
        val salt = Base64.getDecoder().decode(root.getValue("kdf").jsonObject.getValue("salt").jsonPrimitive.content)
        assertEquals(VaultCrypto.SALT_BYTES, salt.size)
        // The plaintext payload must not appear anywhere in the envelope.
        assertTrue(!envelope.contains("accounts"))
    }

    @Test
    fun wrongPassphraseFails() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)
        assertCryptoFailure { VaultCrypto.decryptVaultJson("wrong passphrase", envelope) }
    }

    @Test
    fun saltsAndIvsAreUniquePerVault() {
        val a = Json.parseToJsonElement(VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)).jsonObject
        val b = Json.parseToJsonElement(VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)).jsonObject
        val saltA = a.getValue("kdf").jsonObject.getValue("salt").jsonPrimitive.content
        val saltB = b.getValue("kdf").jsonObject.getValue("salt").jsonPrimitive.content
        val ivA = a.getValue("vault").jsonObject.getValue("iv").jsonPrimitive.content
        val ivB = b.getValue("vault").jsonObject.getValue("iv").jsonPrimitive.content
        assertNotEquals(saltA, saltB)
        assertNotEquals(ivA, ivB)
        // Same passphrase + same payload + different salt => completely different ciphertext.
        assertNotEquals(
            a.getValue("vault").jsonObject.getValue("ciphertext").jsonPrimitive.content,
            b.getValue("vault").jsonObject.getValue("ciphertext").jsonPrimitive.content,
        )
    }

    @Test
    fun tamperedVaultCiphertextFails() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)
        val tampered = mutateSection(envelope, "vault") { vault ->
            vault["ciphertext"] = JsonPrimitive(flipBase64(vault.getValue("ciphertext").jsonPrimitive.content))
        }
        assertCryptoFailure { VaultCrypto.decryptVaultJson(passphrase, tampered) }
    }

    @Test
    fun tamperedWrappedKeyFails() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)
        val tampered = mutateSection(envelope, "key") { key ->
            key["ciphertext"] = JsonPrimitive(flipBase64(key.getValue("ciphertext").jsonPrimitive.content))
        }
        assertCryptoFailure { VaultCrypto.decryptVaultJson(passphrase, tampered) }
    }

    @Test
    fun tamperedKdfFails() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload, iterations = 40_000)
        val tampered = mutateSection(envelope, "kdf") { kdf ->
            kdf["iterations"] = JsonPrimitive(20_000)
        }
        assertCryptoFailure { VaultCrypto.decryptVaultJson(passphrase, tampered) }
    }

    @Test
    fun unsupportedVersionRejected() {
        val envelope = VaultCrypto.createVaultJson(passphrase, payload, iterations = 12_000)
        val root = Json.parseToJsonElement(envelope).jsonObject.toMutableMap()
        root["version"] = JsonPrimitive(2)
        assertCryptoFailure { VaultCrypto.decryptVaultJson(passphrase, JsonObject(root).toString()) }
    }

    @Test
    fun garbageEnvelopeRejected() {
        assertCryptoFailure { VaultCrypto.decryptVaultJson(passphrase, "not json at all") }
        assertCryptoFailure { VaultCrypto.decryptVaultJson(passphrase, "{}") }
    }

    @Test
    fun emptyPassphraseRejected() {
        try {
            VaultCrypto.createVaultJson("", payload, iterations = 12_000)
            fail("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun iterationsBelowFloorRejected() {
        try {
            VaultCrypto.createVaultJson(passphrase, payload, iterations = 1_000)
            fail("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }
}
