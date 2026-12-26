package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IssuerBadgesTest {

    @Test
    fun singleWordUsesFirstTwoCharacters() {
        assertEquals("GI", IssuerBadges.initialsFor("GitHub"))
        assertEquals("ST", IssuerBadges.initialsFor("Steam"))
    }

    @Test
    fun twoWordsUseInitials() {
        assertEquals("AC", IssuerBadges.initialsFor("ACME Co"))
        assertEquals("GW", IssuerBadges.initialsFor("Google Workspace"))
        assertEquals("AW", IssuerBadges.initialsFor("Amazon-Web"))
    }

    @Test
    fun emailLabelSplitsOnPunctuation() {
        assertEquals("JC", IssuerBadges.initialsFor("john@example.com"))
    }

    @Test
    fun blankAndSingleCharInputsAreSafe() {
        assertEquals("?", IssuerBadges.initialsFor("   "))
        assertEquals("X", IssuerBadges.initialsFor("x"))
        assertEquals("X", IssuerBadges.initialsFor(" - x - "))
    }

    @Test
    fun unicodeInitialsSurvive() {
        assertEquals("ÉB", IssuerBadges.initialsFor("Éclair Bakery"))
    }

    @Test
    fun knownServicesGetCuratedColors() {
        assertEquals(0, IssuerBadges.colorIndexFor("Google"))
        assertEquals(0, IssuerBadges.colorIndexFor("My Google Account"))
        assertEquals(1, IssuerBadges.colorIndexFor("GitHub"))
        assertEquals(2, IssuerBadges.colorIndexFor("Microsoft"))
        assertEquals(4, IssuerBadges.colorIndexFor("Amazon Web Services"))
        assertEquals(11, IssuerBadges.colorIndexFor("X"))
        assertEquals(11, IssuerBadges.colorIndexFor("X (Twitter)"))
        assertEquals(14, IssuerBadges.colorIndexFor("PayPal"))
        assertEquals(17, IssuerBadges.colorIndexFor("Slack"))
    }

    @Test
    fun singleLetterKeywordNeedsWholeToken() {
        // "xero" is not the X rule: falls through to the hash palette, deterministically.
        val a = IssuerBadges.colorIndexFor("Xero")
        val b = IssuerBadges.colorIndexFor("xero")
        assertEquals(a, b)
        assertTrue(a in 0 until IssuerBadges.PALETTE_SIZE)
        // "X" as a token matches the X rule.
        assertEquals(11, IssuerBadges.colorIndexFor("Accounts - X"))
    }

    @Test
    fun unknownIssuerHashIsDeterministicAndInRange() {
        val first = IssuerBadges.colorIndexFor("Some Random Bank")
        assertEquals(first, IssuerBadges.colorIndexFor("some random bank"))
        assertTrue(first in 0 until IssuerBadges.PALETTE_SIZE)
        assertTrue(IssuerBadges.colorIndexFor("") in 0 until IssuerBadges.PALETTE_SIZE)
    }

    @Test
    fun badgeForFallsBackToLabelWhenIssuerBlank() {
        val badge = IssuerBadges.badgeFor("", "github:octocat")
        assertEquals("GO", badge.initials)
        assertEquals(1, badge.colorIndex)
        val blank = IssuerBadges.badgeFor("", "")
        assertEquals("?", blank.initials)
        assertTrue(blank.colorIndex in 0 until IssuerBadges.PALETTE_SIZE)
    }

    @Test
    fun paletteHasCuratedEntriesForEveryRule() {
        val rules = listOf(
            "Google", "GitHub", "Microsoft", "Apple", "Amazon", "Discord", "Facebook",
            "Dropbox", "Reddit", "Steam", "Twitch", "Twitter", "Proton", "Cloudflare",
            "PayPal", "Binance", "Coinbase", "Slack", "Spotify", "Netflix",
        )
        for (name in rules) {
            assertTrue(name, IssuerBadges.colorIndexFor(name) in 0 until IssuerBadges.PALETTE_SIZE)
        }
        // 20 curated colors and 20 rules — every curated index is reachable.
        assertEquals(20, IssuerBadges.PALETTE_SIZE)
    }

    @Test
    fun knownServicesGetBundledBrandGlyphs() {
        assertEquals("github", IssuerBadges.badgeFor("GitHub").brand)
        assertEquals("google", IssuerBadges.badgeFor("My Google Account").brand)
        assertEquals("gmail", IssuerBadges.badgeFor("Gmail").brand)
        assertEquals("microsoftoutlook", IssuerBadges.badgeFor("Microsoft Outlook").brand)
        assertEquals("microsoft", IssuerBadges.badgeFor("Microsoft").brand)
        assertEquals("amazonwebservices", IssuerBadges.badgeFor("Amazon Web Services").brand)
        assertEquals("amazon", IssuerBadges.badgeFor("Amazon").brand)
        assertEquals("x", IssuerBadges.badgeFor("Accounts - X").brand)
        assertEquals("discord", IssuerBadges.badgeFor("Discord").brand)
        assertEquals("openai", IssuerBadges.badgeFor("OpenAI").brand)
        assertEquals("github", IssuerBadges.badgeFor("", "github:octocat").brand)
        // Unknown issuers and near-misses (Xero is not X) keep the monogram fallback.
        assertNull(IssuerBadges.badgeFor("Some Random Bank").brand)
        assertNull(IssuerBadges.badgeFor("Xero").brand)
        assertNull(IssuerBadges.brandFor(""))
        assertEquals("pinterest", IssuerBadges.badgeFor("Pinterest").brand)
        assertEquals("zoom", IssuerBadges.badgeFor("Zoom").brand)
        assertEquals("notion", IssuerBadges.badgeFor("Notion").brand)
        // Brand rules keep the curated palette indices.
        assertEquals(1, IssuerBadges.colorIndexFor("GitHub"))
        assertEquals(4, IssuerBadges.colorIndexFor("AWS"))
        assertEquals(2, IssuerBadges.colorIndexFor("Microsoft 365"))
        assertEquals(0, IssuerBadges.colorIndexFor("YouTube"))
    }
}
