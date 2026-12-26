package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VaultManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val rfcSecret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" // RFC 6238 SHA-1 secret ("12345678901234567890")
    private val passphrase = "s3cret-passphrase!"

    private fun manager() = VaultManager(File(tmp.root, "vault/authx.vault"))

    @Test
    fun createWritesFileAndUnlocksEmptyVault() {
        val m = manager()
        assertFalse(m.exists())
        val created = m.create(passphrase, iterations = 12_000)
        assertTrue(m.exists())
        assertEquals(emptyList<VaultAccount>(), created.payload.accounts)

        val reopened = manager().unlock(passphrase)
        assertEquals(1, reopened.payload.version)
        assertEquals(emptyList<VaultAccount>(), reopened.payload.accounts)
        reopened.close()
    }

    @Test
    fun wrongPassphraseIsRejected() {
        val m = manager()
        m.create(passphrase, iterations = 12_000)
        try {
            manager().unlock("not the passphrase")
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            // expected
        }
    }

    @Test
    fun savedAccountsSurviveReload() {
        val m = manager()
        val vault = m.create(passphrase, iterations = 12_000)
        val account = VaultAccount(
            id = "acc-1",
            issuer = "GitHub",
            label = "octocat",
            secret = rfcSecret,
            algorithm = OtpAlgorithms.SHA1,
            digits = 6,
            period = 30,
            createdAt = 1234L,
        )
        val updated = vault.withPayload(vault.payload.copy(accounts = listOf(account)))
        m.write(updated)
        vault.close()

        val reopened = manager().unlock(passphrase)
        assertEquals(listOf(account), reopened.payload.accounts)
        assertEquals("287082", reopened.payload.accounts.single().codeAt(59))
        reopened.close()
    }

    @Test
    fun tamperedFileIsRejected() {
        val m = manager()
        val vault = m.create(passphrase, iterations = 12_000)
        m.write(vault.withPayload(vault.payload.copy(accounts = listOf(VaultAccount(id = "1", issuer = "X", secret = rfcSecret)))))
        val file = File(tmp.root, "vault/authx.vault")
        val text = file.readText()
        // Flip one character inside the vault ciphertext value (middle of the base64, not padding).
        val marker = "\"ciphertext\":\""
        val vaultIdx = text.lastIndexOf(marker)
        val pos = vaultIdx + marker.length + 12
        val original = text[pos]
        val replacement = if (original == 'A') 'B' else 'A'
        file.writeText(text.substring(0, pos) + replacement + text.substring(pos + 1))
        try {
            manager().unlock(passphrase)
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            // expected
        }
    }

    @Test
    fun truncatedOrEmptyFileIsRejected() {
        val m = manager()
        m.create(passphrase, iterations = 12_000)
        val file = File(tmp.root, "vault/authx.vault")
        file.writeText("")
        try {
            manager().unlock(passphrase)
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            // expected
        }
    }

    @Test
    fun missingFileIsRejected() {
        try {
            manager().unlock(passphrase)
            fail("expected VaultCryptoException")
        } catch (e: VaultCryptoException) {
            // expected
        }
    }

    @Test
    fun writeReplacesFileAtomicallyWithoutLeavingTempBehind() {
        val m = manager()
        val vault = m.create(passphrase, iterations = 12_000)
        m.write(vault.withPayload(vault.payload.copy(accounts = listOf(VaultAccount(id = "a", issuer = "A", secret = rfcSecret)))))
        m.write(vault.withPayload(vault.payload.copy(accounts = listOf(VaultAccount(id = "b", issuer = "B", secret = rfcSecret)))))
        val dir = File(tmp.root, "vault")
        assertFalse(File(dir, "authx.vault.tmp").exists())
        val reopened = manager().unlock(passphrase)
        assertEquals(listOf("b"), reopened.payload.accounts.map { it.id })
        reopened.close()
    }

    @Test
    fun keyWrapIsPreservedAcrossSaves() {
        val m = manager()
        val vault = m.create(passphrase, iterations = 12_000)
        val file = File(tmp.root, "vault/authx.vault")
        val before = kotlinx.serialization.json.Json.parseToJsonElement(file.readText())
            .let { (it as kotlinx.serialization.json.JsonObject)["key"].toString() }
        m.write(vault.withPayload(vault.payload.copy(accounts = listOf(VaultAccount(id = "x", issuer = "X", secret = rfcSecret)))))
        val after = kotlinx.serialization.json.Json.parseToJsonElement(file.readText())
            .let { (it as kotlinx.serialization.json.JsonObject)["key"].toString() }
        assertEquals(before, after)
    }

    @Test
    fun savedHotpAccountKeepsCounterAcrossReload() {
        val m = manager()
        val vault = m.create(passphrase, iterations = 12_000)
        val hotp = VaultAccount(
            id = "hotp-1",
            issuer = "HOTP Co",
            label = "alice",
            secret = rfcSecret,
            type = OtpType.HOTP,
            counter = 7L,
            createdAt = 99L,
        )
        m.write(vault.withPayload(vault.payload.copy(accounts = listOf(hotp))))
        vault.close()

        val reopened = manager().unlock(passphrase)
        val loaded = reopened.payload.accounts.single()
        assertEquals(OtpType.HOTP, loaded.type)
        assertEquals(7L, loaded.counter)
        assertEquals("162583", loaded.codeAt(59)) // RFC 4226 counter 7
        reopened.close()
    }

    @Test
    fun legacyPayloadWithoutTypeOrCounterLoadsAsTotp() {
        val payloadJson = """{"version":1,"accounts":[{"id":"old","issuer":"Legacy","label":"old","secret":"$rfcSecret"}]}"""
        val envelope = VaultCrypto.createVaultJson(passphrase, payloadJson, iterations = 12_000)
        val file = File(tmp.root, "vault/authx.vault")
        file.parentFile.mkdirs()
        file.writeText(envelope)

        val vault = manager().unlock(passphrase)
        val loaded = vault.payload.accounts.single()
        assertEquals(OtpType.TOTP, loaded.type)
        assertEquals(0L, loaded.counter)
        assertEquals("287082", loaded.codeAt(59))
        vault.close()
    }
}
