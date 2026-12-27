package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyModeTest {

    @Test
    fun subtitlesStateStateInWords() {
        val on = PrivacyMode.settingsSubtitle(true)
        val off = PrivacyMode.settingsSubtitle(false)
        assertTrue(on.startsWith("On —"))
        assertTrue(on.contains("hidden"))
        assertTrue(off.startsWith("Off —"))
        assertNotEquals(on, off)
    }

    @Test
    fun maskingMatchesDigitCountWithoutLeakingDigits() {
        assertEquals("••• •••", PrivacyMode.maskCode(6))
        assertEquals("•••• ••••", PrivacyMode.maskCode(8))
        assertEquals("••••• •••••", PrivacyMode.maskCode(10))
        assertEquals("••• •••", PrivacyMode.maskCode(3))
        assertEquals("••••• •••••", PrivacyMode.maskCode(20))
        for (digits in 6..10) {
            assertTrue(PrivacyMode.maskCode(digits).none { it.isDigit() })
        }
    }

    @Test
    fun prefKeyAndTileTextAreStable() {
        assertEquals("privacy_screen", PrivacyMode.KEY_PRIVACY_SCREEN)
        assertEquals("Hidden — tap to open", PrivacyMode.TILE_HIDDEN_SUBTITLE)
    }

    @Test
    fun aboutInfoCarriesLicenseAndSourceUrls() {
        assertTrue(AboutInfo.LICENSE_NAME.contains("AGPL-3.0"))
        assertTrue(AboutInfo.LICENSE_URL.startsWith("https://"))
        assertTrue(AboutInfo.SOURCE_URL_GITHUB.startsWith("https://github.com/"))
        assertTrue(AboutInfo.SOURCE_URL_FORGEJO.startsWith("https://git.xeroneon.dev/"))
        assertTrue(AboutInfo.SIMPLE_ICONS_CREDIT.contains("CC0-1.0"))
        assertTrue(AboutInfo.PRIVACY_LINE.contains("No INTERNET permission"))
    }
}
