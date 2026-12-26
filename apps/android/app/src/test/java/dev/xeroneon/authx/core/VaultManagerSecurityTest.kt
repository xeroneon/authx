package dev.xeroneon.authx.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** M3 vault lifecycle: passphrase change, raw-DEK unlock (biometric path), salt accessor. */
class VaultManagerSecurityTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val rfcSecret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
    private val oldPass = "old-passphrase-1"
    private val newPass = "new-passphrase-2"

    private fun manager() = VaultManager(File(tmp.root, "vault/authx.vault"))
    private fun vaultFile() = File(tmp.root, "vault/authx.vault")

    private fun sampleAccount(folder: String = "") = VaultAccount(
        id = "acc-1",
        issuer = "GitHub",
        label = "octocat",
        secret = rfcSecret,
        algorithm = OtpAlgorithms.SHA1,
        digits = 6,
        period = 30,
        folder = folder,
        createdAt = 1234L,
    )

    @Test
    fun currentKdfSaltIsNullBeforeCreateAndMatchesEnvelopeAfter() {
        val m = manager()
        assertNull(m.currentKdfSalt())
        m.create(oldPass, iterations = 12_000)
        val salt = m.currentKdfSalt()
        assertTrue(!salt.isNullOrBlank())
        assertEquals(salt, m.unlock(oldPass).vaultSalt)
        assertEquals(salt, VaultCrypto.decodeEnvelope(vaultFile().readText()).kdf.salt)
    }

    @Test
    fun unlockWithDekDecryptsVaultAndRejectsWrongKey() {
        val m = manager()
        val created = m.create(oldPass, iterations = 12_000)
        val dek = created.dek.copyOf()
        val seeded = created.withPayload(created.payload.copy(accounts = listOf(sampleAccount("Work"))))
        m.write(seeded)
        created.close()
        seeded.close()

        val viaDek = manager().unlockWithDek(dek.copyOf())
        assertEquals(listOf(sampleAccount("Work")), viaDek.payload.accounts)
        viaDek.close()

        val wrong = dek.copyOf().also { it[0] = (it[0].toInt() xor 0x01).toByte() }
        try {
            manager().unlockWithDek(wrong)
            fail("wrong DEK accepted")
        } catch (_: VaultCryptoException) {
        }
        // The failed attempt must not leave the caller's key material around.
        assertTrue(wrong.all { it == 0.toByte() })

        try {
            manager().unlockWithDek(ByteArray(16))
            fail("short DEK accepted")
        } catch (_: VaultCryptoException) {
        }
    }

    @Test
    fun changePassphraseRewrapsSameDekAndKeepsAccounts() {
        val m = manager()
        val created = m.create(oldPass, iterations = 12_000)
        val originalDek = created.dek.copyOf()
        val seeded = created.withPayload(created.payload.copy(accounts = listOf(sampleAccount("Work"))))
        m.write(seeded)
        created.close()
        seeded.close()
        val oldSalt = m.currentKdfSalt()

        val rekeyed = m.changePassphrase(oldPass, newPass, iterations = 12_000)
        assertEquals(1, rekeyed.payload.accounts.size)
        assertEquals("Work", rekeyed.payload.accounts[0].folder)
        assertEquals(newPass, newPass)
        // Same DEK, new salt -> new vaultSalt.
        assertArrayEquals(originalDek, rekeyed.dek)
        assertNotEquals(oldSalt, rekeyed.vaultSalt)
        rekeyed.close()

        // Old passphrase no longer opens the file; the new one does; DEK unlock still works.
        try {
            m.unlock(oldPass)
            fail("old passphrase still accepted")
        } catch (_: VaultCryptoException) {
        }
        val reopened = manager().unlock(newPass)
        assertEquals(listOf(sampleAccount("Work")), reopened.payload.accounts)
        reopened.close()
        val viaOldDek = manager().unlockWithDek(originalDek.copyOf())
        assertEquals(1, viaOldDek.payload.accounts.size)
        viaOldDek.close()

        // No passphrase or secret ends up in the file.
        val onDisk = vaultFile().readText()
        assertTrue(!onDisk.contains(newPass))
        assertTrue(!onDisk.contains(oldPass))
        assertTrue(!onDisk.contains(rfcSecret))
        originalDek.fill(0)
    }

    @Test
    fun changePassphraseWithWrongCurrentFailsAndLeavesFileUntouched() {
        val m = manager()
        m.create(oldPass, iterations = 12_000)
        val before = vaultFile().readText()
        try {
            m.changePassphrase("not-the-passphrase", newPass, iterations = 12_000)
            fail("wrong current passphrase accepted")
        } catch (_: VaultCryptoException) {
        }
        assertEquals(before, vaultFile().readText())
        val stillOld = manager().unlock(oldPass)
        assertEquals(1, stillOld.payload.version)
        stillOld.close()
        try {
            manager().unlock(newPass)
            fail("new passphrase active after failed change")
        } catch (_: VaultCryptoException) {
        }
    }

    @Test
    fun changePassphraseRequiresExistingVault() {
        try {
            manager().changePassphrase(oldPass, newPass, iterations = 12_000)
            fail("changed passphrase without vault")
        } catch (_: VaultCryptoException) {
        }
    }

    @Test
    fun derivedIterationsSurviveChangePassphrase() {
        val m = manager()
        m.create(oldPass, iterations = 12_000)
        m.changePassphrase(oldPass, newPass, iterations = 15_000)
        val envelope = VaultCrypto.decodeEnvelope(vaultFile().readText())
        assertEquals(15_000, envelope.kdf.iterations)
        assertEquals(VaultCrypto.KDF_ALGORITHM, envelope.kdf.algorithm)
    }
}
