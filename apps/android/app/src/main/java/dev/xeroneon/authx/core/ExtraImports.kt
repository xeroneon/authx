package dev.xeroneon.authx.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Plain-JSON importers for Aegis Authenticator (unencrypted export) and 2FAS (unencrypted
 * JSON export). Pure Kotlin over kotlinx.serialization's JsonElement tree; tolerant of
 * extra fields and per-entry damage (bad entries are counted as skipped, not fatal).
 * Encrypted Aegis exports are rejected with a clear message (no Argon2/scrypt layer here).
 * Throws IllegalArgumentException for "not this format" / "can't read this file".
 */
internal fun normalizeIssuerAndLabel(issuerRaw: String?, labelRaw: String?): Pair<String, String> {
    var issuer = issuerRaw?.trim().orEmpty()
    var label = labelRaw?.trim().orEmpty()
    val colon = label.indexOf(':')
    if (issuer.isEmpty()) {
        if (colon >= 0) {
            issuer = label.substring(0, colon).trim()
            label = label.substring(colon + 1).trim()
        }
    } else if (colon >= 0 && label.substring(0, colon).trim().equals(issuer, ignoreCase = true)) {
        label = label.substring(colon + 1).trim()
    }
    return issuer to label
}

private fun parseJsonObject(text: String): JsonObject? {
    val trimmed = text.trim()
    if (!trimmed.startsWith("{")) return null
    return try {
        Json.parseToJsonElement(trimmed) as? JsonObject
    } catch (e: Exception) {
        null
    } catch (e: StackOverflowError) {
        null
    }
}

private fun JsonObject?.str(key: String): String? {
    val prim = this?.get(key) as? JsonPrimitive ?: return null
    if (prim.isString) return prim.content
    return prim.contentOrNull
}

private fun JsonObject?.int(key: String): Int? = str(key)?.trim()?.toIntOrNull()

private fun JsonObject?.long(key: String): Long? = str(key)?.trim()?.toLongOrNull()

private fun buildParams(
    typeRaw: String?,
    issuerRaw: String?,
    labelRaw: String?,
    secretRaw: String?,
    algorithmRaw: String?,
    digitsRaw: Int?,
    periodRaw: Int?,
    counterRaw: Long?,
): OtpAuthParams? {
    val type = (typeRaw ?: "totp").trim().lowercase()
    if (type != "totp" && type != "hotp") return null
    val secret = try {
        CodeFormat.normalizeSecret(secretRaw ?: return null)
    } catch (e: IllegalArgumentException) {
        return null
    }
    val algorithm = if (algorithmRaw.isNullOrBlank()) OtpAlgorithms.SHA1 else {
        OtpAlgorithms.normalize(algorithmRaw) ?: return null
    }
    val digits = digitsRaw ?: TotpEngine.DEFAULT_DIGITS
    if (digits !in 6..10) return null
    val period = if (type == "hotp") {
        TotpEngine.DEFAULT_PERIOD.toInt()
    } else {
        val value = periodRaw ?: TotpEngine.DEFAULT_PERIOD.toInt()
        if (value !in 1..300) return null
        value
    }
    val counter = if (type == "hotp") {
        val value = counterRaw ?: 0L
        if (value < 0) return null
        value
    } else {
        0L
    }
    val (issuer, label) = normalizeIssuerAndLabel(issuerRaw, labelRaw)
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

/** Aegis Authenticator plain (unencrypted) JSON export: `{"db":{"entries":[...]}}`. */
object AegisImport {

    fun parse(text: String): ParsedOtpAccounts {
        val root = parseJsonObject(text)
            ?: throw IllegalArgumentException("This isn't an Aegis JSON export")
        val dbElement = root["db"]
            ?: throw IllegalArgumentException("This isn't an Aegis JSON export")
        if (dbElement is JsonPrimitive) {
            throw IllegalArgumentException(
                "Encrypted Aegis backups aren't supported — export an unencrypted Aegis backup from Aegis",
            )
        }
        val db = dbElement as? JsonObject
            ?: throw IllegalArgumentException("This isn't an Aegis JSON export")
        val entries = db["entries"] as? JsonArray
            ?: throw IllegalArgumentException("This Aegis export has no accounts")
        val params = ArrayList<OtpAuthParams>()
        var skipped = 0
        for (entry in entries) {
            val obj = entry as? JsonObject
            if (obj == null) {
                skipped++
                continue
            }
            val info = (obj["info"] as? JsonObject) ?: obj
            val parsed = try {
                buildParams(
                    typeRaw = obj.str("type"),
                    issuerRaw = obj.str("issuer"),
                    labelRaw = obj.str("name") ?: obj.str("label"),
                    secretRaw = info.str("secret") ?: obj.str("secret"),
                    algorithmRaw = info.str("algo") ?: info.str("algorithm"),
                    digitsRaw = info.int("digits"),
                    periodRaw = info.int("period"),
                    counterRaw = info.long("counter") ?: obj.long("counter"),
                )
            } catch (e: Exception) {
                null
            }
            if (parsed != null) params.add(parsed) else skipped++
        }
        if (params.isEmpty() && skipped == 0) {
            throw IllegalArgumentException("No accounts found in that Aegis export")
        }
        if (params.isEmpty()) {
            throw IllegalArgumentException("No readable accounts found in that Aegis export ($skipped skipped)")
        }
        return ParsedOtpAccounts(params, skipped)
    }
}

/** 2FAS JSON export: `{"services":[{"name":...,"secret":...,"otp":{...}}]}`. */
object TwoFasImport {

    fun parse(text: String): ParsedOtpAccounts {
        val root = parseJsonObject(text)
            ?: throw IllegalArgumentException("This isn't a 2FAS JSON export")
        val services = root["services"] as? JsonArray
            ?: throw IllegalArgumentException("This isn't a 2FAS JSON export")
        val params = ArrayList<OtpAuthParams>()
        var skipped = 0
        for (service in services) {
            val obj = service as? JsonObject
            if (obj == null) {
                skipped++
                continue
            }
            val otp = obj["otp"] as? JsonObject
            val parsed = try {
                buildParams(
                    typeRaw = otp.str("type") ?: obj.str("type"),
                    issuerRaw = otp.str("issuer") ?: obj.str("issuer") ?: obj.str("name"),
                    labelRaw = otp.str("account") ?: otp.str("label") ?: obj.str("account"),
                    secretRaw = otp.str("token") ?: otp.str("secret") ?: obj.str("secret"),
                    algorithmRaw = otp.str("algorithm") ?: obj.str("algorithm"),
                    digitsRaw = otp.int("digits") ?: obj.int("digits"),
                    periodRaw = otp.int("period") ?: obj.int("period"),
                    counterRaw = otp.long("counter") ?: obj.long("counter"),
                )
            } catch (e: Exception) {
                null
            }
            if (parsed != null) params.add(parsed) else skipped++
        }
        if (params.isEmpty() && skipped == 0) {
            throw IllegalArgumentException("No accounts found in that 2FAS export")
        }
        if (params.isEmpty()) {
            throw IllegalArgumentException("No readable accounts found in that 2FAS export ($skipped skipped)")
        }
        return ParsedOtpAccounts(params, skipped)
    }
}
