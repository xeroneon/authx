package dev.xeroneon.authx.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Any failure locking or unlocking the vault (wrong passphrase, tampered/damaged file, bad format). */
class VaultCryptoException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Vault file envelope (JSON, written to app-private storage):
 *
 *   version: 1
 *   kdf:     pbkdf2-sha256 + per-vault salt + iteration count -> KEK (never stored)
 *   key:     the random 256-bit vault data key (DEK), AES-256-GCM wrapped by the KEK
 *   vault:   the account payload, AES-256-GCM encrypted with the DEK
 *
 * The passphrase derives the KEK; the KEK only unwraps the DEK; the DEK encrypts the data.
 * Every save re-encrypts the payload with a fresh IV and leaves the key wrap untouched.
 * All AEAD tags are 128-bit; wrong passphrase or a flipped bit fails the tag check.
 */
@Serializable
data class VaultEnvelope(
    val version: Int = 1,
    val kdf: KdfParams,
    val key: EncryptedBlob,
    val vault: EncryptedBlob,
)

@Serializable
data class KdfParams(
    val algorithm: String = VaultCrypto.KDF_ALGORITHM,
    val iterations: Int = VaultCrypto.DEFAULT_ITERATIONS,
    val salt: String,
)

@Serializable
data class EncryptedBlob(
    val algorithm: String = VaultCrypto.CIPHER_ALGORITHM,
    val iv: String,
    val ciphertext: String,
)

/** Key material for an unlocked vault: the DEK in memory + how it is wrapped on disk. */
internal class VaultKeyMaterial(
    val dek: ByteArray,
    val kdf: KdfParams,
    val wrappedKey: EncryptedBlob,
)

object VaultCrypto {

    const val KDF_ALGORITHM = "pbkdf2-sha256"
    const val CIPHER_ALGORITHM = "AES-256-GCM"
    const val DEFAULT_ITERATIONS = 210_000
    const val MIN_ITERATIONS = 10_000
    const val MAX_ITERATIONS = 5_000_000
    const val SALT_BYTES = 16
    const val IV_BYTES = 12
    const val KEY_BYTES = 32

    private const val TAG_BITS = 128
    private const val KEY_AAD = "authx:vault:v1:key"
    private const val DATA_AAD = "authx:vault:v1:data"

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val random = SecureRandom()

    private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    private fun unb64(text: String): ByteArray = Base64.getDecoder().decode(text)

    internal fun randomBytes(count: Int): ByteArray = ByteArray(count).also { random.nextBytes(it) }

    /** PBKDF2-HMAC-SHA256 -> 256-bit KEK. */
    fun deriveKek(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        require(passphrase.isNotEmpty()) { "passphrase must not be empty" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "PBKDF2 iterations out of range" }
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_BYTES * 8)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Fresh random salt; wrap an existing 256-bit DEK under a key derived from [passphrase]. */
    internal fun wrapDek(passphrase: String, dek: ByteArray, iterations: Int): Pair<KdfParams, EncryptedBlob> {
        require(passphrase.isNotEmpty()) { "passphrase must not be empty" }
        require(dek.size == KEY_BYTES) { "DEK must be $KEY_BYTES bytes" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) { "PBKDF2 iterations out of range" }
        val salt = randomBytes(SALT_BYTES)
        val kek = deriveKek(passphrase, salt, iterations)
        try {
            val wrapped = encrypt(kek, dek, KEY_AAD)
            return KdfParams(iterations = iterations, salt = b64(salt)) to wrapped
        } finally {
            kek.fill(0)
        }
    }

    /** Fresh random DEK + salt, DEK wrapped by the passphrase-derived KEK. */
    internal fun newKeyMaterial(passphrase: String, iterations: Int): VaultKeyMaterial {
        val dek = randomBytes(KEY_BYTES)
        return try {
            val (kdf, wrapped) = wrapDek(passphrase, dek, iterations)
            VaultKeyMaterial(dek = dek, kdf = kdf, wrappedKey = wrapped)
        } catch (e: IllegalArgumentException) {
            dek.fill(0)
            throw e
        } catch (e: Exception) {
            dek.fill(0)
            throw if (e is VaultCryptoException) e else VaultCryptoException("Couldn't create vault key", e)
        }
    }

    internal fun encryptPayload(dek: ByteArray, payloadJson: String): EncryptedBlob =
        encrypt(dek, payloadJson.toByteArray(Charsets.UTF_8), DATA_AAD)

    internal fun decryptPayload(dek: ByteArray, blob: EncryptedBlob): String =
        String(decrypt(dek, blob, DATA_AAD), Charsets.UTF_8)

    internal fun encodeEnvelope(envelope: VaultEnvelope): String = json.encodeToString(envelope)

    internal fun decodeEnvelope(text: String): VaultEnvelope =
        try {
            json.decodeFromString<VaultEnvelope>(text)
        } catch (e: Exception) {
            throw VaultCryptoException("Vault file is damaged", e)
        }

    /** Derive the KEK from the passphrase and unwrap the DEK; throws VaultCryptoException on mismatch. */
    internal fun unwrapDek(passphrase: String, envelope: VaultEnvelope): ByteArray {
        if (envelope.version != 1) throw VaultCryptoException("Unsupported vault version ${envelope.version}")
        if (envelope.kdf.algorithm != KDF_ALGORITHM) throw VaultCryptoException("Unsupported key derivation: ${envelope.kdf.algorithm}")
        if (envelope.kdf.iterations !in MIN_ITERATIONS..MAX_ITERATIONS) throw VaultCryptoException("Unsupported key derivation settings")
        val salt = try {
            unb64(envelope.kdf.salt)
        } catch (e: Exception) {
            throw VaultCryptoException("Vault file is damaged", e)
        }
        if (salt.size < 8) throw VaultCryptoException("Vault file is damaged")
        val kek = deriveKek(passphrase, salt, envelope.kdf.iterations)
        try {
            val dek = decrypt(kek, envelope.key, KEY_AAD)
            if (dek.size != KEY_BYTES) throw VaultCryptoException("Vault file is damaged")
            return dek
        } catch (e: VaultCryptoException) {
            throw e
        } catch (e: Exception) {
            throw VaultCryptoException("Wrong passphrase or damaged vault", e)
        } finally {
            kek.fill(0)
        }
    }

    internal fun encrypt(key: ByteArray, plaintext: ByteArray, aad: String): EncryptedBlob {
        val iv = randomBytes(IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedBlob(iv = b64(iv), ciphertext = b64(ciphertext))
    }

    internal fun decrypt(key: ByteArray, blob: EncryptedBlob, aad: String): ByteArray {
        if (blob.algorithm != CIPHER_ALGORITHM) throw VaultCryptoException("Unsupported cipher: ${blob.algorithm}")
        val iv = unb64(blob.iv)
        val ciphertext = unb64(blob.ciphertext)
        if (iv.size != IV_BYTES || ciphertext.size < TAG_BITS / 8) throw VaultCryptoException("Vault file is damaged")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(aad.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(ciphertext)
    }

    // --- high-level helpers (handy for tests and one-shot use) ---

    fun createVaultJson(
        passphrase: String,
        payloadJson: String,
        iterations: Int = DEFAULT_ITERATIONS,
    ): String {
        val material = newKeyMaterial(passphrase, iterations)
        try {
            val vault = encryptPayload(material.dek, payloadJson)
            return encodeEnvelope(VaultEnvelope(version = 1, kdf = material.kdf, key = material.wrappedKey, vault = vault))
        } finally {
            material.dek.fill(0)
        }
    }

    fun decryptVaultJson(passphrase: String, envelopeJson: String): String {
        val envelope = decodeEnvelope(envelopeJson)
        val dek = unwrapDek(passphrase, envelope)
        try {
            return decryptPayload(dek, envelope.vault)
        } catch (e: Exception) {
            throw VaultCryptoException("Wrong passphrase or damaged vault", e)
        } finally {
            dek.fill(0)
        }
    }
}
