package dev.xeroneon.authx.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.util.Base64

/** User-facing failure while importing an Ente Auth encrypted export. */
class EnteImportException(
    message: String,
    val incorrectPassword: Boolean = false,
) : Exception(message)

@Serializable
internal data class EnteBackupFile(
    val version: Int = 0,
    val kdfParams: EnteKdfParams,
    val encryptedData: String = "",
    val encryptionNonce: String = "",
)

@Serializable
internal data class EnteKdfParams(
    val memLimit: Long = 0,
    val opsLimit: Int = 0,
    val salt: String = "",
)

/**
 * Decrypts Ente Auth's encrypted export (`.json` / `.ente`), version 1:
 *   JSON { version, kdfParams { memLimit (bytes), opsLimit, salt (b64, 16 B) },
 *          encryptedData (b64), encryptionNonce (b64, 24-byte secretstream header) }
 *   key = Argon2id(password, salt, m = memLimit/1024 KiB, t = opsLimit, p = 1, 32 bytes)
 *   plaintext = XChaCha20-Poly1305 secretstream (libsodium crypto_secretstream) -> otpauth:// lines
 *
 * Matches Ente's Rust implementation (ente_core::crypto::argon + blob::decrypt_legacy).
 */
object EnteBackup {

    private val json = Json { ignoreUnknownKeys = true }

    private const val MIN_MEM_LIMIT = 8_192L
    private const val MAX_MEM_LIMIT = 4L * 1024 * 1024 * 1024 // Ente hard cap: 4 × SENSITIVE (1 GiB)
    private const val MAX_OPS = 4L
    private const val PHONE_MEMORY_LIMIT = 600L * 1024 * 1024 // leave headroom for the rest of the app

    fun looksLike(text: String): Boolean {
        val t = text.trimStart(' ', '\n', '\r', '\t', '\uFEFF')
        return t.startsWith("{") && ImportDetector.detect(text) == ImportKind.EnteEncrypted
    }

    /** Returns the decrypted otpauth text. Throws [EnteImportException] with a friendly message. */
    fun decrypt(text: String, password: String): String {
        val backup = try {
            json.decodeFromString<EnteBackupFile>(text.trim())
        } catch (e: Exception) {
            throw EnteImportException("This isn't a valid Ente Auth encrypted export")
        }
        if (backup.version != 1) throw EnteImportException("Unsupported Ente export version ${backup.version}")

        val memLimit = backup.kdfParams.memLimit
        val opsLimit = backup.kdfParams.opsLimit
        if (memLimit < MIN_MEM_LIMIT || memLimit % 1024L != 0L) {
            throw EnteImportException("Unsupported Ente export key-derivation settings")
        }
        if (memLimit > MAX_MEM_LIMIT || opsLimit < 1 || opsLimit > MAX_OPS) {
            throw EnteImportException("Unsupported Ente export key-derivation settings")
        }
        // Ente's own hard work limit: mem ≤ 4 GiB and mem × ops ≤ 16 GiB.
        if (memLimit.toBigInteger().multiply(opsLimit.toBigInteger()) > (MAX_MEM_LIMIT * MAX_OPS).toBigInteger()) {
            throw EnteImportException("Unsupported Ente export key-derivation settings")
        }
        if (memLimit > PHONE_MEMORY_LIMIT) {
            throw EnteImportException(
                "This export needs " + (memLimit / (1024 * 1024)) + " MiB of memory for key derivation, which is too much for this device",
            )
        }

        val salt = decodeBase64(backup.kdfParams.salt) ?: throw EnteImportException("The export file is damaged (salt)")
        val header = decodeBase64(backup.encryptionNonce) ?: throw EnteImportException("The export file is damaged (nonce)")
        val ciphertext = decodeBase64(backup.encryptedData) ?: throw EnteImportException("The export file is damaged (data)")
        if (salt.size != 16) throw EnteImportException("The export file is damaged (salt length)")
        if (header.size != SecretStream.HEADER_BYTES) throw EnteImportException("The export file is damaged (nonce length)")

        val key = try {
            argon2id(password, salt, (memLimit / 1024).toInt(), opsLimit)
        } catch (e: OutOfMemoryError) {
            throw EnteImportException("Not enough memory to decrypt this export on this device")
        }
        try {
            val plain = SecretStream.decrypt(key, header, ciphertext)
            return String(plain, Charsets.UTF_8)
        } catch (e: SecretStreamException) {
            throw EnteImportException("Incorrect password for this Ente export (or the file is damaged)", incorrectPassword = true)
        } finally {
            key.fill(0)
        }
    }

    /** Argon2id v1.3, p=1, 32-byte output — identical to Ente's argon::derive_key. */
    internal fun argon2id(password: String, salt: ByteArray, memLimitKib: Int, iterations: Int): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withSalt(salt)
            .withIterations(iterations)
            .withMemoryAsKB(memLimitKib)
            .withParallelism(1)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(params)
        val out = ByteArray(32)
        generator.generateBytes(password.toByteArray(Charsets.UTF_8), out)
        return out
    }

    private fun decodeBase64(value: String): ByteArray? =
        try {
            if (value.isBlank()) null else Base64.getDecoder().decode(value.trim())
        } catch (e: IllegalArgumentException) {
            null
        }
}
