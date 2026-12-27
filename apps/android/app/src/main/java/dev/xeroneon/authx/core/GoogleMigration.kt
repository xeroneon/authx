package dev.xeroneon.authx.core

import java.net.URLDecoder
import java.util.Base64

/** Result of parsing a bulk import source (Google/Aegis/2FAS): valid params + skipped entries. */
data class ParsedOtpAccounts(
    val params: List<OtpAuthParams>,
    val skipped: Int,
)

/**
 * Decoder for Google Authenticator's "Export accounts" QR codes
 * (`otpauth-migration://offline?data=<base64 protobuf>`).
 *
 * Pure Kotlin: a tiny wire-format protobuf reader for MigrationPayload / OtpParameters,
 * no protobuf runtime, no network. Unsupported entries (e.g. MD5 algorithms) are counted
 * as skipped so the rest of the batch still imports. Throws IllegalArgumentException with a
 * short user-facing message on malformed input.
 */
object GoogleMigration {

    private const val PREFIX = "otpauth-migration://"
    private const val MAX_DATA_CHARS = 200_000

    data class RawPayload(val params: List<OtpAuthParams>, val skipped: Int)

    fun isMigrationUri(raw: String): Boolean =
        raw.trimStart().startsWith(PREFIX, ignoreCase = true)

    fun parse(raw: String): ParsedOtpAccounts {
        val text = raw.trim()
        if (!isMigrationUri(text)) {
            throw IllegalArgumentException("That isn't a Google Authenticator migration link")
        }
        val queryStart = text.indexOf('?')
        if (queryStart < 0) throw IllegalArgumentException("Migration link is missing its data")
        val query = text.substring(queryStart + 1)
        var data: String? = null
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = pair.substring(0, eq).trim().lowercase()
            if (key != "data") continue
            val value = try {
                URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
            } catch (e: Exception) {
                throw IllegalArgumentException("Migration data isn't valid")
            }
            data = value
        }
        val encoded = data?.trim().orEmpty()
        if (encoded.isEmpty()) throw IllegalArgumentException("Migration link is missing its data")
        if (encoded.length > MAX_DATA_CHARS) throw IllegalArgumentException("Migration payload is too large")

        // Google exports URL-safe base64, usually without padding; accept standard base64 too.
        val normalized = encoded.replace(' ', '+').replace('-', '+').replace('_', '/')
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        val bytes = try {
            Base64.getDecoder().decode(padded)
        } catch (e: Exception) {
            throw IllegalArgumentException("Migration data isn't valid base64")
        }
        if (bytes.isEmpty()) throw IllegalArgumentException("Migration payload is empty")

        val params = ArrayList<OtpAuthParams>()
        var skipped = 0
        val reader = ProtoReader(bytes)
        while (reader.hasMore()) {
            val (field, wire) = reader.readTag()
            if (field == 1 && wire == 2) {
                val nested = reader.readBytes()
                val parsed = parseOtpParameters(nested)
                if (parsed != null) params.add(parsed) else skipped++
            } else {
                reader.skip(wire)
            }
        }
        if (params.isEmpty() && skipped == 0) {
            throw IllegalArgumentException("No accounts found in that Google Authenticator QR code")
        }
        if (params.isEmpty() && skipped > 0) {
            throw IllegalArgumentException(
                "No supported accounts found in that Google Authenticator QR code ($skipped skipped)",
            )
        }
        return ParsedOtpAccounts(params, skipped)
    }

    private fun parseOtpParameters(bytes: ByteArray): OtpAuthParams? {
        var secret: ByteArray? = null
        var name = ""
        var issuer = ""
        var algorithm = 0L
        var digits = 0L
        var type = 0L
        var counter = 0L
        val reader = ProtoReader(bytes)
        while (reader.hasMore()) {
            val (field, wire) = reader.readTag()
            when {
                field == 1 && wire == 2 -> secret = reader.readBytes()
                field == 2 && wire == 2 -> name = reader.readString()
                field == 3 && wire == 2 -> issuer = reader.readString()
                field == 4 && wire == 0 -> algorithm = reader.readVarint()
                field == 5 && wire == 0 -> digits = reader.readVarint()
                field == 6 && wire == 0 -> type = reader.readVarint()
                field == 7 && wire == 0 -> counter = reader.readVarint()
                else -> reader.skip(wire)
            }
        }
        val secretBytes = secret?.takeIf { it.isNotEmpty() } ?: return null
        val algorithmName = when (algorithm) {
            0L, 1L -> OtpAlgorithms.SHA1
            3L -> OtpAlgorithms.SHA256
            4L -> OtpAlgorithms.SHA512
            else -> return null // SHA224/MD5 or unknown
        }
        val digitCount = when (digits) {
            0L, 1L -> 6
            2L -> 8
            else -> return null
        }
        val otpType = when (type) {
            0L, 2L -> "totp"
            1L -> "hotp"
            else -> return null
        }
        val counterValue = if (otpType == "hotp") {
            if (counter < 0) return null
            counter
        } else {
            0L
        }
        val (cleanIssuer, cleanLabel) = normalizeIssuerAndLabel(issuer, name)
        return try {
            OtpAuthParams(
                type = otpType,
                issuer = cleanIssuer,
                label = cleanLabel,
                secret = CodeFormat.normalizeSecret(Base32.encode(secretBytes)),
                algorithm = algorithmName,
                digits = digitCount,
                period = TotpEngine.DEFAULT_PERIOD.toInt(),
                counter = counterValue,
            )
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** Minimal protobuf wire reader (varint / length-delimited / fixed32 / fixed64). */
    private class ProtoReader(private val data: ByteArray) {
        private var pos = 0

        fun hasMore(): Boolean = pos < data.size

        fun readTag(): Pair<Int, Int> {
            val tag = readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 7L).toInt()
            if (field <= 0) throw IllegalArgumentException("Malformed migration payload")
            return field to wire
        }

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (true) {
                if (pos >= data.size) throw IllegalArgumentException("Truncated migration payload")
                if (shift > 63) throw IllegalArgumentException("Malformed migration payload")
                val b = data[pos++].toInt() and 0xff
                result = result or ((b and 0x7f).toLong() shl shift)
                if ((b and 0x80) == 0) return result
                shift += 7
            }
        }

        fun readBytes(): ByteArray {
            val len = readVarint()
            if (len < 0 || len > data.size - pos) throw IllegalArgumentException("Truncated migration payload")
            val end = pos + len.toInt()
            val out = data.copyOfRange(pos, end)
            pos = end
            return out
        }

        fun readString(): String = String(readBytes(), Charsets.UTF_8)

        fun skip(wire: Int) {
            when (wire) {
                0 -> readVarint()
                1 -> advance(8)
                2 -> advance(readVarint())
                5 -> advance(4)
                else -> throw IllegalArgumentException("Malformed migration payload")
            }
        }

        private fun advance(n: Long) {
            if (n < 0 || n > data.size - pos) throw IllegalArgumentException("Truncated migration payload")
            pos += n.toInt()
        }
    }
}
