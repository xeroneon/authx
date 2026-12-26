package dev.xeroneon.authx.core

/** Formatting / normalisation helpers shared by the UI and import paths. */
object CodeFormat {

    /** "123456" -> "123 456"; 8-digit codes split as "1234 5678". */
    fun format(code: String): String {
        if (code.length < 6) return code
        val half = code.length / 2
        return code.substring(0, half) + " " + code.substring(half)
    }

    /**
     * Canonical Base32 secret: uppercase, no spaces/dashes/padding. Validates the alphabet
     * and that at least one byte decodes. Throws IllegalArgumentException with a user-facing message.
     */
    fun normalizeSecret(raw: String): String {
        val cleaned = raw.trim().uppercase().filterNot { it == ' ' || it == '-' || it == '=' || it.isWhitespace() }
        if (cleaned.isEmpty()) throw IllegalArgumentException("Secret key is required")
        val decoded = try {
            Base32.decode(cleaned)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Secret key isn't valid Base32")
        }
        if (decoded.isEmpty()) throw IllegalArgumentException("Secret key isn't valid Base32")
        return cleaned
    }

    fun isValidSecret(raw: String): Boolean = runCatching { normalizeSecret(raw) }.isSuccess
}
