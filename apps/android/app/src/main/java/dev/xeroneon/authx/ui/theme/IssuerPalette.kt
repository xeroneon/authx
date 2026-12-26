package dev.xeroneon.authx.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Bundled issuer badge palette (no network, no brand assets). [IssuerBadges] in core picks an
 * index; the UI maps it to a color and a readable ink color (dark ink on light tiles, white
 * ink on dark tiles).
 */
object IssuerPalette {

    private val colors = listOf(
        Color(0xFF1A73E8), // 0  Google blue
        Color(0xFF4B5563), // 1  GitHub slate
        Color(0xFF0078D4), // 2  Microsoft blue
        Color(0xFF636366), // 3  Apple graphite
        Color(0xFFD97706), // 4  Amazon amber
        Color(0xFF5865F2), // 5  Discord blurple
        Color(0xFF1877F2), // 6  Facebook blue
        Color(0xFF0061FF), // 7  Dropbox blue
        Color(0xFFFF4500), // 8  Reddit orange-red
        Color(0xFF2E5C8A), // 9  Steam navy
        Color(0xFF9146FF), // 10 Twitch purple
        Color(0xFF3F3F46), // 11 X charcoal
        Color(0xFF6D4AFF), // 12 Proton violet
        Color(0xFFD9601A), // 13 Cloudflare orange
        Color(0xFF0B5FA5), // 14 PayPal blue
        Color(0xFFF0B90B), // 15 Binance yellow
        Color(0xFF1652F0), // 16 Coinbase blue
        Color(0xFF611F69), // 17 Slack aubergine
        Color(0xFF15803D), // 18 Spotify green
        Color(0xFFE50914), // 19 Netflix red
    )

    private val lightInk = Color(0xFFFFFFFF)
    private val darkInk = Color(0xFF0B1118)

    fun color(index: Int): Color {
        val i = ((index % colors.size) + colors.size) % colors.size
        return colors[i]
    }

    fun ink(index: Int): Color {
        val c = color(index)
        // Perceived luminance (Rec. 601); light tiles get dark ink.
        val luminance = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
        return if (luminance > 0.58f) darkInk else lightInk
    }
}
