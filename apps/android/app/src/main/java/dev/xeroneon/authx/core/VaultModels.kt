package dev.xeroneon.authx.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Whether an account is time-based (RFC 6238) or counter-based (RFC 4226). */
@Serializable
enum class OtpType {
    @SerialName("totp") TOTP,
    @SerialName("hotp") HOTP,
}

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
 * One OTP account as stored inside the (encrypted) vault payload.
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
    /** Time-based (TOTP, default — the pre-HOTP vault layout) or counter-based (HOTP). */
    val type: OtpType = OtpType.TOTP,
    /** Current counter for HOTP accounts; ignored for TOTP. */
    val counter: Long = 0L,
) {
    val isHotp: Boolean get() = type == OtpType.HOTP

    /** Primary display line: issuer, else label, else a generic fallback. */
    fun title(): String = issuer.trim().ifEmpty { label.trim().ifEmpty { "Account" } }

    /** Secondary display line (account label) when it adds information beyond the title. */
    fun subtitle(): String {
        val trimmed = label.trim()
        return if (trimmed.isNotEmpty() && trimmed != title()) trimmed else ""
    }

    fun normalizedAlgorithm(): String = OtpAlgorithms.normalize(algorithm) ?: OtpAlgorithms.SHA1

    /** Live TOTP code for [epochSeconds], or the current HOTP code for the stored counter. */
    fun codeAt(epochSeconds: Long): String {
        val key = Base32.decode(secret)
        val algorithmName = OtpAlgorithms.hmacName(normalizedAlgorithm())
        val digitCount = digits.coerceIn(6, 10)
        return if (isHotp) {
            TotpEngine.hotp(key, counter.coerceAtLeast(0L), digitCount, algorithmName)
        } else {
            TotpEngine.totp(key, epochSeconds, period.toLong().coerceAtLeast(1), digitCount, algorithmName)
        }
    }

    /** TOTP seconds until the current code rolls over (not meaningful for HOTP). */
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
