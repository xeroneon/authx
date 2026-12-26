package dev.xeroneon.authx.core

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * An unlocked vault held in memory: the decrypted payload plus the data key (DEK) used to
 * re-encrypt on save. The passphrase-derived key is never kept — only the DEK, and only while
 * the vault is unlocked. Call [close] to zero it when locking.
 */
class UnlockedVault internal constructor(
    val payload: VaultPayload,
    internal val dek: ByteArray,
    private val kdf: KdfParams,
    private val wrappedKey: EncryptedBlob,
) {
    /** Base64 KDF salt of the vault envelope (the biometric blob's AAD is bound to it). */
    val vaultSalt: String get() = kdf.salt

    /** Copy carrying a new payload; the DEK is copied so closing this vault never breaks the copy. */
    fun withPayload(newPayload: VaultPayload): UnlockedVault =
        UnlockedVault(newPayload, dek.copyOf(), kdf, wrappedKey)

    /** Copy with the same DEK wrapped under a new passphrase-derived key (fresh salt); DEK is copied. */
    internal fun rekeyed(newPassphrase: String, iterations: Int = VaultCrypto.DEFAULT_ITERATIONS): UnlockedVault {
        val (newKdf, newWrapped) = VaultCrypto.wrapDek(newPassphrase, dek, iterations)
        return UnlockedVault(payload, dek.copyOf(), newKdf, newWrapped)
    }

    internal fun toEnvelopeJson(): String {
        val blob = VaultCrypto.encryptPayload(dek, payloadJson.encodeToString(payload))
        return VaultCrypto.encodeEnvelope(VaultEnvelope(version = 1, kdf = kdf, key = wrappedKey, vault = blob))
    }

    /** Zero the in-memory data key. */
    fun close() {
        dek.fill(0)
    }

    private companion object {
        val payloadJson = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    }
}

/**
 * Reads/writes the encrypted vault file in app-private storage. Pure java.io so the whole
 * lifecycle (create / unlock / save / reload / tamper / passphrase change / DEK unlock) is
 * exercised by JVM unit tests.
 */
class VaultManager(private val file: File) {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    fun exists(): Boolean = file.isFile

    /** Create the vault file with an empty payload and return the unlocked vault. */
    fun create(passphrase: String, iterations: Int = VaultCrypto.DEFAULT_ITERATIONS): UnlockedVault {
        require(passphrase.isNotEmpty()) { "passphrase must not be empty" }
        val material = VaultCrypto.newKeyMaterial(passphrase, iterations)
        val payload = VaultPayload(version = PAYLOAD_VERSION, accounts = emptyList())
        val vault = UnlockedVault(payload, material.dek, material.kdf, material.wrappedKey)
        write(vault)
        return vault
    }

    /** Decrypt the vault file with the passphrase. Throws VaultCryptoException on mismatch/damage. */
    fun unlock(passphrase: String): UnlockedVault {
        val envelope = readEnvelope()
        val dek = VaultCrypto.unwrapDek(passphrase, envelope)
        try {
            val payload = decodePayload(VaultCrypto.decryptPayload(dek, envelope.vault))
            return UnlockedVault(payload, dek, envelope.kdf, envelope.key)
        } catch (e: Exception) {
            dek.fill(0)
            throw if (e is VaultCryptoException) e else VaultCryptoException("Wrong passphrase or damaged vault", e)
        }
    }

    /**
     * Decrypt the vault with a raw DEK obtained from Android Keystore/biometric unlock.
     * Takes ownership of [dek] and zeroes it on failure (and in [UnlockedVault.close] later).
     */
    fun unlockWithDek(dek: ByteArray): UnlockedVault {
        if (dek.size != VaultCrypto.KEY_BYTES) throw VaultCryptoException("Vault key is damaged")
        val envelope = readEnvelope()
        try {
            val payload = decodePayload(VaultCrypto.decryptPayload(dek, envelope.vault))
            return UnlockedVault(payload, dek, envelope.kdf, envelope.key)
        } catch (e: Exception) {
            dek.fill(0)
            throw if (e is VaultCryptoException) e else VaultCryptoException("Vault key doesn't match — use your passphrase", e)
        }
    }

    /**
     * Verify [currentPassphrase] and re-wrap the same DEK under [newPassphrase] with a fresh
     * salt + KEK, re-encrypting and atomically replacing the vault file. Returns the unlocked
     * vault under the new key material. Throws VaultCryptoException for a wrong current
     * passphrase / damaged file and IOException if the file cannot be written.
     */
    fun changePassphrase(
        currentPassphrase: String,
        newPassphrase: String,
        iterations: Int = VaultCrypto.DEFAULT_ITERATIONS,
    ): UnlockedVault {
        require(newPassphrase.isNotEmpty()) { "passphrase must not be empty" }
        val envelope = readEnvelope()
        val dek = VaultCrypto.unwrapDek(currentPassphrase, envelope)
        try {
            val payload = decodePayload(VaultCrypto.decryptPayload(dek, envelope.vault))
            val rekeyed = UnlockedVault(payload, dek.copyOf(), envelope.kdf, envelope.key)
                .rekeyed(newPassphrase, iterations)
            try {
                write(rekeyed)
            } catch (e: IOException) {
                rekeyed.close()
                throw e
            }
            return rekeyed
        } catch (e: VaultCryptoException) {
            throw e
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw VaultCryptoException("Wrong passphrase or damaged vault", e)
        } finally {
            dek.fill(0)
        }
    }

    /** Base64 KDF salt of the stored vault envelope, or null when there is no readable vault. */
    fun currentKdfSalt(): String? {
        if (!file.isFile) return null
        return try {
            VaultCrypto.decodeEnvelope(file.readText(Charsets.UTF_8)).kdf.salt
        } catch (_: Exception) {
            null
        }
    }

    /** Encrypt the payload with the held DEK and atomically replace the vault file. */
    @Throws(IOException::class)
    fun write(vault: UnlockedVault) {
        val text = vault.toEnvelopeJson()
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        val tmp = File(parent, file.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        val tmpPath = tmp.toPath()
        val targetPath = file.toPath()
        try {
            try {
                Files.move(tmpPath, targetPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(tmpPath, targetPath, StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            tmp.delete()
            throw e
        }
    }

    private fun readEnvelope(): VaultEnvelope {
        if (!file.isFile) throw VaultCryptoException("No vault on this device")
        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (e: IOException) {
            throw VaultCryptoException("Couldn't read the vault file", e)
        }
        return VaultCrypto.decodeEnvelope(text)
    }

    private fun decodePayload(payloadText: String): VaultPayload {
        val payload = try {
            json.decodeFromString<VaultPayload>(payloadText)
        } catch (e: Exception) {
            throw VaultCryptoException("Wrong passphrase or damaged vault", e)
        }
        if (payload.version != PAYLOAD_VERSION) {
            throw VaultCryptoException("Unsupported vault payload version ${payload.version}")
        }
        return payload
    }

    private companion object {
        const val PAYLOAD_VERSION = 1
    }
}
