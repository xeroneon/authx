package dev.xeroneon.authx.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Encrypted AuthX backup file (portable, independent of the device vault passphrase). */
@Serializable
data class BackupEnvelope(
    val format: String = VaultBackup.FORMAT,
    val version: Int = VaultBackup.VERSION,
    val createdAt: Long = 0L,
    val kdf: KdfParams,
    val key: EncryptedBlob,
    val vault: EncryptedBlob,
)

/**
 * AuthX's own encrypted backup: same envelope cryptography as the vault (PBKDF2-SHA256 ->
 * 256-bit KEK wraps a fresh random DEK; the account payload is AES-256-GCM under that DEK),
 * but with its own backup passphrase and a `format` marker. Can be restored on any AuthX
 * install; importing merges by (secret, issuer, label) and skips duplicates.
 */
object VaultBackup {

    const val FORMAT = "authx-backup"
    const val VERSION = 1

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    fun encode(
        payload: VaultPayload,
        backupPassphrase: String,
        createdAt: Long,
        iterations: Int = VaultCrypto.DEFAULT_ITERATIONS,
    ): String {
        require(backupPassphrase.isNotEmpty()) { "passphrase must not be empty" }
        val material = VaultCrypto.newKeyMaterial(backupPassphrase, iterations)
        try {
            val blob = VaultCrypto.encryptPayload(material.dek, json.encodeToString(payload))
            val envelope = BackupEnvelope(
                createdAt = createdAt,
                kdf = material.kdf,
                key = material.wrappedKey,
                vault = blob,
            )
            return json.encodeToString(envelope)
        } finally {
            material.dek.fill(0)
        }
    }

    /** Decrypts a backup with its backup passphrase. Throws [VaultCryptoException] on failure. */
    fun decode(text: String, backupPassphrase: String): VaultPayload {
        val envelope = try {
            json.decodeFromString<BackupEnvelope>(text.trim())
        } catch (e: Exception) {
            throw VaultCryptoException("This isn't a valid AuthX backup file")
        }
        if (envelope.format != FORMAT) throw VaultCryptoException("This isn't a valid AuthX backup file")
        if (envelope.version != VERSION) throw VaultCryptoException("Unsupported backup version ${envelope.version}")

        val inner = VaultEnvelope(version = 1, kdf = envelope.kdf, key = envelope.key, vault = envelope.vault)
        val dek = try {
            VaultCrypto.unwrapDek(backupPassphrase, inner)
        } catch (e: VaultCryptoException) {
            throw VaultCryptoException("Wrong backup passphrase or damaged file", e)
        }
        try {
            val payloadText = try {
                VaultCrypto.decryptPayload(dek, envelope.vault)
            } catch (e: Exception) {
                throw VaultCryptoException("Wrong backup passphrase or damaged file", e)
            }
            val payload = try {
                json.decodeFromString<VaultPayload>(payloadText)
            } catch (e: Exception) {
                throw VaultCryptoException("Backup file is damaged", e)
            }
            if (payload.version != 1) throw VaultCryptoException("Unsupported backup payload version ${payload.version}")
            return payload
        } finally {
            dek.fill(0)
        }
    }
}
