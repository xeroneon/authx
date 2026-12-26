package dev.xeroneon.authx.core

import java.net.URLDecoder

/**
 * Parsed `otpauth://` link. `label` is the account name, `issuer` the service name.
 * `type` is "totp" or "hotp"; `counter` is only meaningful for hotp links.
 */
data class OtpAuthParams(
    val type: String,
    val issuer: String,
    val label: String,
    val secret: String,
    val algorithm: String,
    val digits: Int,
    val period: Int,
    val counter: Long = 0L,
)

/**
 * Forgiving `otpauth://totp/...` / `otpauth://hotp/...` parser (RFC-style key URI used by
 * Google Authenticator, Aegis, Ente, etc.). Pure Kotlin so it can be unit-tested on the JVM.
 * Throws IllegalArgumentException with a short user-facing message on bad input.
 * HOTP links must carry a non-negative integer `counter`; period is ignored for them.
 */
object OtpAuthParser {

    fun parse(raw: String): OtpAuthParams {
        val text = raw.trim()
        if (!text.regionMatches(0, "otpauth://", 0, "otpauth://".length, ignoreCase = true)) {
            throw IllegalArgumentException("That isn't an otpauth:// link")
        }
        val body = text.substring("otpauth://".length)
        val queryIndex = body.indexOf('?')
        val pathPart = if (queryIndex >= 0) body.substring(0, queryIndex) else body
        val queryPart = if (queryIndex >= 0) body.substring(queryIndex + 1) else ""

        val slash = pathPart.indexOf('/')
        val type = (if (slash >= 0) pathPart.substring(0, slash) else pathPart).trim().lowercase()
        if (type != "totp" && type != "hotp") {
            throw IllegalArgumentException(
                "Unsupported otpauth type: ${type.ifEmpty { "(none)" }}",
            )
        }
        val rawLabel = if (slash >= 0) decodeComponent(pathPart.substring(slash + 1)).trim() else ""

        val params = parseQuery(queryPart)
        val secretRaw = params["secret"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Missing secret in link")
        val secret = CodeFormat.normalizeSecret(secretRaw)

        var issuer = params["issuer"]?.trim().orEmpty()
        var label = rawLabel
        val colon = label.indexOf(':')
        if (issuer.isEmpty()) {
            if (colon >= 0) {
                issuer = label.substring(0, colon).trim()
                label = label.substring(colon + 1).trim()
            }
        } else if (colon >= 0 && label.substring(0, colon).trim().equals(issuer, ignoreCase = true)) {
            label = label.substring(colon + 1).trim()
        }

        val algorithm = params["algorithm"]?.takeIf { it.isNotBlank() }?.let { rawAlg ->
            OtpAlgorithms.normalize(rawAlg) ?: throw IllegalArgumentException("Unsupported algorithm: $rawAlg")
        } ?: OtpAlgorithms.SHA1
        val digits = parseDigits(params["digits"])
        val hotp = type == "hotp"
        val period = if (hotp) TotpEngine.DEFAULT_PERIOD.toInt() else parsePeriod(params["period"])
        val counter = if (hotp) parseCounter(params["counter"]) else 0L
        return OtpAuthParams(
            type = type,
            issuer = issuer,
            label = label,
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            period = period,
            counter = counter,
        )
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = decodeComponent(pair.substring(0, eq)).trim().lowercase()
            val value = decodeComponent(pair.substring(eq + 1))
            if (key.isNotEmpty()) out[key] = value
        }
        return out
    }

    /** Percent-decode; a literal '+' is kept as '+' (otpauth labels aren't form-encoded). */
    private fun decodeComponent(value: String): String =
        try {
            URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
        } catch (e: Exception) {
            value
        }

    private fun parseDigits(raw: String?): Int {
        if (raw.isNullOrBlank()) return TotpEngine.DEFAULT_DIGITS
        val value = raw.trim().toIntOrNull() ?: throw IllegalArgumentException("Digits must be a number")
        if (value !in 6..10) throw IllegalArgumentException("Digits must be between 6 and 10")
        return value
    }

    private fun parsePeriod(raw: String?): Int {
        if (raw.isNullOrBlank()) return TotpEngine.DEFAULT_PERIOD.toInt()
        val value = raw.trim().toIntOrNull() ?: throw IllegalArgumentException("Period must be a number")
        if (value !in 1..300) throw IllegalArgumentException("Period must be between 1 and 300 seconds")
        return value
    }

    private fun parseCounter(raw: String?): Long {
        if (raw.isNullOrBlank()) throw IllegalArgumentException("HOTP link is missing its counter")
        val value = raw.trim().toLongOrNull() ?: throw IllegalArgumentException("Counter must be a whole number")
        if (value < 0) throw IllegalArgumentException("Counter can't be negative")
        return value
    }
}
