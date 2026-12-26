package dev.xeroneon.authx.core

import java.util.Locale

/**
 * Bundled issuer visual derived purely from the account's name — no network fetch:
 * a deterministic fallback monogram (1–2 characters) + palette index into the app's
 * palette (size [PALETTE_SIZE]), plus an optional bundled brand glyph slug (rendered by
 * the UI from the offline icon table). Known services get a curated color and glyph;
 * everything else hashes into the palette and shows its initials.
 */
data class IssuerBadge(
    val initials: String,
    val colorIndex: Int,
    /** Bundled brand glyph slug (e.g. "github"), or null to fall back to the monogram. */
    val brand: String? = null,
)

object IssuerBadges {

    const val PALETTE_SIZE = 20

    private data class Rule(val keywords: List<String>, val colorIndex: Int, val brand: String? = null)

    /** Lowercase keyword -> palette index (+ optional bundled brand glyph). 1–2 letter keywords must match a whole token. */
    private val rules = listOf(
        Rule(listOf("gmail"), 0, "gmail"),
        Rule(listOf("youtube"), 0, "youtube"),
        Rule(listOf("google"), 0, "google"),
        Rule(listOf("github"), 1, "github"),
        Rule(listOf("gitlab"), 13, "gitlab"),
        Rule(listOf("bitbucket"), 7, "bitbucket"),
        Rule(listOf("outlook"), 2, "microsoftoutlook"),
        Rule(listOf("microsoft", "hotmail", "azure", "office"), 2, "microsoft"),
        Rule(listOf("apple", "icloud"), 3, "apple"),
        Rule(listOf("amazon web services", "amazonwebservices", "aws"), 4, "amazonwebservices"),
        Rule(listOf("amazon"), 4, "amazon"),
        Rule(listOf("discord"), 5, "discord"),
        Rule(listOf("instagram"), 6, "instagram"),
        Rule(listOf("whatsapp"), 6, "whatsapp"),
        Rule(listOf("facebook", "meta"), 6, "facebook"),
        Rule(listOf("dropbox"), 7, "dropbox"),
        Rule(listOf("reddit"), 8, "reddit"),
        Rule(listOf("steam"), 9, "steam"),
        Rule(listOf("twitch"), 10, "twitch"),
        Rule(listOf("x", "twitter"), 11, "x"),
        Rule(listOf("protonmail", "proton"), 12, "proton"),
        Rule(listOf("cloudflare"), 13, "cloudflare"),
        Rule(listOf("paypal"), 14, "paypal"),
        Rule(listOf("binance"), 15, "binance"),
        Rule(listOf("coinbase"), 16, "coinbase"),
        Rule(listOf("slack"), 17, "slack"),
        Rule(listOf("openai"), 18, "openai"),
        Rule(listOf("netlify"), 18, "netlify"),
        Rule(listOf("spotify"), 18, "spotify"),
        Rule(listOf("netflix"), 19, "netflix"),
        Rule(listOf("pinterest"), 19, "pinterest"),
        Rule(listOf("npm"), 19, "npm"),
        Rule(listOf("snapchat"), 15, "snapchat"),
        Rule(listOf("bitwarden"), 14, "bitwarden"),
        Rule(listOf("1password"), 14, "1password"),
        Rule(listOf("digitalocean"), 16, "digitalocean"),
        Rule(listOf("heroku"), 12, "heroku"),
        Rule(listOf("vercel"), 11, "vercel"),
        Rule(listOf("notion"), 11, "notion"),
        Rule(listOf("docker"), 0, "docker"),
        Rule(listOf("zoom"), 0, "zoom"),
        Rule(listOf("jira"), 16, "jira"),
        Rule(listOf("atlassian"), 16, "atlassian"),
        Rule(listOf("okta"), 2, "okta"),
        Rule(listOf("auth0"), 13, "auth0"),
        Rule(listOf("linkedin"), 16, "linkedin"),
        Rule(listOf("telegram"), 5, "telegram"),
        Rule(listOf("signal"), 5, "signal"),
    )

    private val separators = Regex("[\\s\\-_.·/\\\\,;:|()\\[\\]]+")

    fun badgeFor(issuer: String, label: String = ""): IssuerBadge {
        val name = issuer.trim().ifEmpty { label.trim() }
        val rule = ruleFor(name)
        return IssuerBadge(
            initials = initialsFor(name),
            colorIndex = rule?.colorIndex ?: hashColorIndex(name),
            brand = rule?.brand,
        )
    }

    /** Bundled brand glyph slug for a known service, or null (falls back to initials). */
    fun brandFor(raw: String): String? = ruleFor(raw)?.brand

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
    fun colorIndexFor(raw: String): Int = ruleFor(raw)?.colorIndex ?: hashColorIndex(raw)

    private fun hashColorIndex(raw: String): Int {
        val lower = raw.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return PALETTE_SIZE - 1
        val hash = lower.hashCode()
        return (hash and 0x7fffffff) % PALETTE_SIZE
    }

    private fun ruleFor(raw: String): Rule? {
        val lower = raw.trim().lowercase(Locale.ROOT)
        if (lower.isEmpty()) return null
        val tokens = lower.split(separators).filter { it.isNotEmpty() }
        for (rule in rules) {
            for (keyword in rule.keywords) {
                if (keyword.length <= 2) {
                    if (tokens.any { it == keyword }) return rule
                } else if (lower.contains(keyword)) {
                    return rule
                }
            }
        }
        return null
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
