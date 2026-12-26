package dev.xeroneon.authx.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.util.UUID

// ---------------------------------------------------------------------------------------------
// Import file detection, text (otpauth) import/export, and merge semantics.
// Pure Kotlin, unit-tested on the JVM.
// ---------------------------------------------------------------------------------------------

enum class ImportKind { AuthxBackup, EnteEncrypted, OtpAuthText, Unknown }

object ImportDetector {
    private val json = Json { ignoreUnknownKeys = true }

    fun detect(text: String): ImportKind {
        val trimmed = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        if (trimmed.startsWith("{")) {
            val obj = try {
                json.parseToJsonElement(trimmed).jsonObject
            } catch (e: Exception) {
                return ImportKind.Unknown
            }
            val format = runCatching { obj["format"]?.jsonPrimitive?.contentOrNull }.getOrNull()
            if (format == VaultBackup.FORMAT) return ImportKind.AuthxBackup
            if (obj.containsKey("kdfParams") && obj.containsKey("encryptedData") && obj.containsKey("encryptionNonce")) {
                return ImportKind.EnteEncrypted
            }
            return ImportKind.Unknown
        }
        return if (text.contains("otpauth://", ignoreCase = true)) ImportKind.OtpAuthText else ImportKind.Unknown
    }
}

data class OtpTextImport(
    val params: List<OtpAuthParams>,
    val skipped: Int,
)

/**
 * Reads plain-text exports: Ente Auth plain text (`otpauth://` lines, newline or comma
 * separated), Ente's HTML export (links with `&amp;`) or any text blob containing
 * `otpauth://` URIs. Unparseable URIs are counted as skipped rather than failing the import.
 */
object OtpAuthTextParser {

    fun parseMany(text: String): OtpTextImport {
        val parsed = ArrayList<OtpAuthParams>()
        var skipped = 0
        for (raw in extractUris(text)) {
            val uri = raw.replace("&amp;", "&")
            try {
                parsed.add(OtpAuthParser.parse(uri))
            } catch (e: IllegalArgumentException) {
                skipped++
            }
        }
        return OtpTextImport(parsed, skipped)
    }

    fun extractUris(text: String): List<String> {
        val lower = text.lowercase()
        val out = ArrayList<String>()
        var index = 0
        while (index < lower.length) {
            val start = lower.indexOf("otpauth://", index)
            if (start < 0) break
            var end = start
            while (end < text.length) {
                val c = text[end]
                if (c.isWhitespace() || c == ',' || c == '"' || c == '\'' || c == '<' || c == '>' || c == '(' || c == ')' || c == ';' || c == '`' || c == '[' || c == ']') break
                end++
            }
            val uri = text.substring(start, end).trimEnd('.', ':')
            if (uri.length > "otpauth://".length) out.add(uri)
            index = maxOf(end, start + 1)
        }
        return out
    }
}

/**
 * Serialises accounts back to `otpauth://totp/...` (or `otpauth://hotp/...&counter=N`)
 * URIs — plain-text export, Ente-compatible.
 */
object OtpAuthExporter {

    fun exportLine(account: VaultAccount): String {
        val issuer = account.issuer.trim()
        val label = account.label.trim()
        val name = when {
            issuer.isNotEmpty() && label.isNotEmpty() && label != issuer -> encode(issuer) + ":" + encode(label)
            issuer.isNotEmpty() -> encode(issuer)
            label.isNotEmpty() -> encode(label)
            else -> "Account"
        }
        val type = if (account.isHotp) "hotp" else "totp"
        val query = StringBuilder()
        query.append("secret=").append(account.secret)
        if (issuer.isNotEmpty()) query.append("&issuer=").append(encode(issuer))
        query.append("&algorithm=").append(account.normalizedAlgorithm())
        query.append("&digits=").append(account.digits)
        if (account.isHotp) {
            query.append("&counter=").append(account.counter.coerceAtLeast(0L))
        } else {
            query.append("&period=").append(account.period)
        }
        return "otpauth://$type/$name?$query"
    }

    /** One URI per line, trailing newline. */
    fun export(accounts: List<VaultAccount>): String {
        if (accounts.isEmpty()) return ""
        return accounts.joinToString("\n") { exportLine(it) } + "\n"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}

data class MergeResult(
    val accounts: List<VaultAccount>,
    val imported: Int,
    val skippedDuplicates: Int,
)

private data class MergeKey(
    val type: OtpType,
    val secret: String,
    val issuer: String,
    val label: String,
)

/**
 * Merge incoming accounts into the existing vault list. Duplicates are detected on
 * (type, secret, issuer, label), case-insensitively; incoming ids are kept unless blank/conflicting.
 * Existing accounts are never overwritten, so a re-imported HOTP account keeps its live counter.
 */
fun mergeAccounts(
    existing: List<VaultAccount>,
    incoming: List<VaultAccount>,
    nowMillis: Long,
    newId: () -> String = { UUID.randomUUID().toString() },
): MergeResult {
    fun key(a: VaultAccount) = MergeKey(a.type, a.secret.uppercase(), a.issuer.trim().lowercase(), a.label.trim().lowercase())

    val keys = HashSet<MergeKey>()
    val ids = HashSet<String>()
    val out = ArrayList<VaultAccount>(existing.size)
    for (account in existing) {
        out.add(account)
        keys.add(key(account))
        ids.add(account.id)
    }
    var imported = 0
    var skipped = 0
    for (candidate in incoming) {
        val k = key(candidate)
        if (!keys.add(k)) {
            skipped++
            continue
        }
        var id = candidate.id
        if (id.isBlank() || !ids.add(id)) {
            // Keep the candidate id when possible; otherwise generate a fresh unique one.
            id = newId()
            while (!ids.add(id)) {
                id = newId()
            }
        }
        out.add(candidate.copy(id = id, createdAt = if (candidate.createdAt > 0) candidate.createdAt else nowMillis))
        imported++
    }
    return MergeResult(out, imported, skipped)
}

/** Build a VaultAccount from parsed otpauth params (fresh id). */
fun accountFromParams(
    params: OtpAuthParams,
    nowMillis: Long = System.currentTimeMillis(),
    id: String = UUID.randomUUID().toString(),
): VaultAccount = VaultAccount(
    id = id,
    issuer = params.issuer,
    label = params.label,
    secret = params.secret,
    algorithm = params.algorithm,
    digits = params.digits,
    period = params.period,
    createdAt = nowMillis,
    type = if (params.type == "hotp") OtpType.HOTP else OtpType.TOTP,
    counter = if (params.type == "hotp") params.counter.coerceAtLeast(0L) else 0L,
)
