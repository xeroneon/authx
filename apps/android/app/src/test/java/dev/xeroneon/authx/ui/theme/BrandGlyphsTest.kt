package dev.xeroneon.authx.ui.theme

import dev.xeroneon.authx.core.IssuerBadges
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandGlyphsTest {

    @Test
    fun brandTableCoversEveryCuratedService() {
        val names = listOf(
            "GitHub", "Google", "Gmail", "YouTube", "Microsoft", "Microsoft Outlook", "Apple",
            "Amazon", "Amazon Web Services", "Discord", "Instagram", "WhatsApp", "Facebook",
            "Dropbox", "Reddit", "Steam", "Twitch", "X", "Proton", "Cloudflare", "PayPal",
            "Binance", "Coinbase", "Slack", "Spotify", "Netflix", "GitLab", "Bitbucket",
            "LinkedIn", "Telegram", "Signal", "OpenAI", "Bitwarden", "1Password",
            "DigitalOcean", "Heroku", "Vercel", "Netlify", "npm", "Docker", "Jira",
            "Atlassian", "Okta", "Auth0", "Zoom", "Pinterest", "Snapchat", "Notion",
        )
        for (name in names) {
            val badge = IssuerBadges.badgeFor(name)
            assertNotNull("no brand slug for $name", badge.brand)
            assertNotNull("no bundled glyph for ${badge.brand} ($name)", BrandGlyphs.get(badge.brand))
        }
    }

    @Test
    fun glyphPathsAreUsableSvgPaths() {
        assertTrue(BrandGlyphs.all.size >= 40)
        for ((slug, glyph) in BrandGlyphs.all) {
            assertTrue("$slug path too short", glyph.pathData.length > 10)
            assertTrue("$slug path does not start with a move", glyph.pathData.first() in "Mm")
        }
    }
}
