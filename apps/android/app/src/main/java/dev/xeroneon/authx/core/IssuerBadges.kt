package dev.xeroneon.authx.core

import java.util.Locale

/**
 * Bundled issuer visual derived purely from the account's name — no network fetch, no
 * bundled brand assets: a deterministic monogram (1–2 characters) plus an index into the
 * app's [IssuerPalette] (size [PALETTE_SIZE]). Known services get a curated color so the
 * same issuer always looks the same; everything else hashes into the palette.
 */
data class IssuerBadge(
    val initials: String,
    val colorIndex: Int,
)

object IssuerBadges {

    const val PALETTE_SIZE = 20

    private data class Rule(val keywords: List<String>, val colorIndex: Int)

    /** Lowercase keyword -> palette index. 1–2 letter keywords must match a whole token. */
    private val rules = listOf(
        Rule(listOf("google", "gmail", "youtube"), 0),
        Rule(listOf("github"), 1),
        Rule(listOf("microsoft", "outlook", "hotmail", "azure", "office"), 2),
        Rule(listOf("apple", "icloud"), 3),
        Rule(listOf("amazon", "aws"), 4),
        Rule(listOf("discord"), 5),
        Rule(listOf("facebook", "instagram", "whatsapp", "meta"), 6),
        Rule(listOf("dropbox"), 7),
        Rule(listOf("reddit"), 8),
        Rule(listOf("steam"), 9),
        Rule(listOf("twitch"), 10),
        Rule(listOf("x", "twitter"), 11),
        Rule(listOf("proton", "protonmail"), 12),
        Rule(listOf("cloudflare"), 13),
        Rule(listOf("paypal"), 14),
        Rule(listOf("binance"), 15),
        Rule(listOf("coinbase"), 16),
        Rule(listOf("slack"), 17),
        Rule(listOf("spotify"), 18),
        Rule(listOf("netflix"), 19),
    )

    private val separators = Regex("[\\s\\-_.·/\\\\,;:|()\\[\\]]+")

    fun badgeFor(issuer: String, label: String = ""): IssuerBadge {
        val name = issuer.trim().ifEmpty { label.trim() }
        return IssuerBadge(initialsFor(name), colorIndexFor(name))
    }

    /** Up to two characters: first letters of the first two word tokens, or the first two chars of a single word. */
    fun initialsFor(raw: String): String {
        val tokens = raw.trim()
            .split(separators)
            .map { token -> token.trim { !it.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return "?"
        val firstParts = tokens.take(2).map { firstCodePointUpper(it) }
        val joined = firstParts.joinToString("")
        if (tokens.size >= 2) return joined
        // Single token: use its first two code points when available.
        return firstTwoCodePointsUpper(tokens[0])
    }

    /** Curated color for known services, otherwise a stable hash into the palette. */
    fun colorIndexFor(raw: String): Int {
        val lower = raw.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return PALETTE_SIZE - 1
        val tokens = lower.split(separators).filter { it.isNotEmpty() }
        for (rule in rules) {
            for (keyword in rule.keywords) {
                if (keyword.length <= 2) {
                    if (tokens.any { it == keyword }) return rule.colorIndex
                } else if (lower.contains(keyword)) {
                    return rule.colorIndex
                }
            }
        }
        val hash = lower.hashCode()
        return (hash and 0x7fffffff) % PALETTE_SIZE
    }

    private fun firstCodePointUpper(token: String): String {
        val cp = token.codePointAt(0)
        return String(Character.toChars(cp)).uppercase(Locale.ROOT)
    }

    private fun firstTwoCodePointsUpper(token: String): String {
        val first = token.codePointAt(0)
        val firstLen = Character.charCount(first)
        val sb = StringBuilder().appendCodePoint(first)
        if (firstLen < token.length) {
            val second = token.codePointAt(firstLen)
            // Don't add a second character when it's a combining mark.
            if (Character.getType(second) != Character.NON_SPACING_MARK.toInt()) {
                sb.appendCodePoint(second)
            }
        }
        return sb.toString().uppercase(Locale.ROOT)
    }
}
