package dev.xeroneon.authx.core

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Pure RFC 6238 TOTP / RFC 4226 HOTP engine.
 *
 * No Android dependencies so it runs identically in JVM unit tests and on device.
 * Keep this file free of I/O: it is the one part of AuthX that must be provably correct.
 */
object TotpEngine {

    const val DEFAULT_PERIOD = 30L
    const val DEFAULT_DIGITS = 6
    const val HMAC_SHA1 = "HmacSHA1"
    const val HMAC_SHA256 = "HmacSHA256"
    const val HMAC_SHA512 = "HmacSHA512"

    /**
     * RFC 4226 HOTP: dynamic truncation of HMAC over the 8-byte big-endian counter,
     * modulo 10^digits, zero-padded to `digits`.
     */
    fun hotp(
        secret: ByteArray,
        counter: Long,
        digits: Int = DEFAULT_DIGITS,
        algorithm: String = HMAC_SHA1,
    ): String {
        require(digits in 6..10) { "digits must be 6..10" }
        require(secret.isNotEmpty()) { "secret must not be empty" }

        val mac = Mac.getInstance(algorithm)
        mac.init(SecretKeySpec(secret, algorithm))

        val message = ByteArray(8)
        var value = counter
        for (i in 7 downTo 0) {
            message[i] = (value and 0xff).toByte()
            value = value ushr 8
        }

        val hash = mac.doFinal(message)
        val offset = hash[hash.size - 1].toInt() and 0x0f
        val binary = ((hash[offset].toInt() and 0x7f) shl 24) or
            ((hash[offset + 1].toInt() and 0xff) shl 16) or
            ((hash[offset + 2].toInt() and 0xff) shl 8) or
            (hash[offset + 3].toInt() and 0xff)

        var modulus = 1L
        repeat(digits) { modulus *= 10 }
        return (binary % modulus).toString().padStart(digits, '0')
    }

    /** RFC 6238 TOTP code for `epochSeconds` (counter = floor(epochSeconds / period)). */
    fun totp(
        secret: ByteArray,
        epochSeconds: Long,
        period: Long = DEFAULT_PERIOD,
        digits: Int = DEFAULT_DIGITS,
        algorithm: String = HMAC_SHA1,
    ): String {
        require(period > 0) { "period must be positive" }
        return hotp(secret, Math.floorDiv(epochSeconds, period), digits, algorithm)
    }

    /** Seconds until the current code rolls over (1..period). */
    fun secondsRemaining(epochSeconds: Long, period: Long = DEFAULT_PERIOD): Long {
        val elapsed = Math.floorMod(epochSeconds, period)
        return period - elapsed
    }
}

/** RFC 4648 Base32 decoder (uppercase, padding optional, spaces and dashes ignored). */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** RFC 4648 Base32 encoder without padding (canonical secret form). */
    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bits = 0
        for (byte in bytes) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                out.append(ALPHABET[(buffer ushr bits) and 31])
            }
        }
        if (bits > 0) {
            out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        }
        return out.toString()
    }

    fun decode(text: String): ByteArray {
        val cleaned = text.uppercase().filter { it != '=' && it != ' ' && it != '-' }
        require(cleaned.isNotEmpty()) { "empty base32 input" }

        var buffer = 0
        var bits = 0
        val out = ArrayList<Byte>(cleaned.length * 5 / 8)
        for (ch in cleaned) {
            val idx = ALPHABET.indexOf(ch)
            require(idx >= 0) { "invalid base32 character: $ch" }
            buffer = (buffer shl 5) or idx
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.add(((buffer ushr bits) and 0xff).toByte())
            }
        }
        return out.toByteArray()
    }
}
