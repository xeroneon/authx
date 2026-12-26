package dev.xeroneon.authx.core

import kotlinx.serialization.Serializable

/** Canonical OTP algorithm names stored in the vault. */
object OtpAlgorithms {
    const val SHA1 = "SHA1"
    const val SHA256 = "SHA256"
    const val SHA512 = "SHA512"

    val all = listOf(SHA1, SHA256, SHA512)

    /** Accepts "SHA1", "sha-256", "HMAC-SHA512", etc. Returns the canonical name or null. */
    fun normalize(raw: String?): String? {
        val token = raw?.trim()?.uppercase()
            ?.removePrefix("HMAC")
            ?.replace("-", "")
            ?.replace("_", "")
            ?.trim()
            ?: return null
        return when (token) {
            "SHA1" -> SHA1
            "SHA256" -> SHA256
            "SHA512" -> SHA512
            else -> null
        }
    }

    fun hmacName(canonical: String): String = when (canonical) {
        SHA256 -> TotpEngine.HMAC_SHA256
        SHA512 -> TotpEngine.HMAC_SHA512
        else -> TotpEngine.HMAC_SHA1
    }
}

/**
 * One TOTP account as stored inside the (encrypted) vault payload.
 * `secret` is canonical Base32 (uppercase, no spaces or padding).
 */
@Serializable
data class VaultAccount(
    val id: String,
    val issuer: String = "",
    val label: String = "",
    val secret: String,
    val algorithm: String = OtpAlgorithms.SHA1,
    val digits: Int = TotpEngine.DEFAULT_DIGITS,
    val period: Int = TotpEngine.DEFAULT_PERIOD.toInt(),
    /** Optional folder/tag for grouping; empty means unfiled. */
    val folder: String = "",
    val createdAt: Long = 0L,
) {
    /** Primary display line: issuer, else label, else a generic fallback. */
    fun title(): String = issuer.trim().ifEmpty { label.trim().ifEmpty { "Account" } }

    /** Secondary display line (account label) when it adds information beyond the title. */
    fun subtitle(): String {
        val trimmed = label.trim()
        return if (trimmed.isNotEmpty() && trimmed != title()) trimmed else ""
    }

    fun normalizedAlgorithm(): String = OtpAlgorithms.normalize(algorithm) ?: OtpAlgorithms.SHA1

    fun codeAt(epochSeconds: Long): String = TotpEngine.totp(
        secret = Base32.decode(secret),
        epochSeconds = epochSeconds,
        period = period.toLong().coerceAtLeast(1),
        digits = digits.coerceIn(6, 10),
        algorithm = OtpAlgorithms.hmacName(normalizedAlgorithm()),
    )

    fun secondsRemainingAt(epochSeconds: Long): Long =
        TotpEngine.secondsRemaining(epochSeconds, period.toLong().coerceAtLeast(1))
}

/** The decrypted vault payload. */
@Serializable
data class VaultPayload(
    val version: Int = 1,
    val accounts: List<VaultAccount> = emptyList(),
)

/** Display order: case-insensitive by title, then subtitle, then id (stable for ties). */
fun sortAccounts(accounts: List<VaultAccount>): List<VaultAccount> =
    accounts.sortedWith(
        compareBy(
            { it.title().lowercase() },
            { it.subtitle().lowercase() },
            { it.id },
        ),
    )
