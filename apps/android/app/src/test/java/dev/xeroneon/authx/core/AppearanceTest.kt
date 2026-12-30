package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {

    @Test
    fun dynamicAccentSupportStartsAtAndroid12() {
        assertFalse(Appearance.dynamicAccentSupported(26))
        assertFalse(Appearance.dynamicAccentSupported(30))
        assertTrue(Appearance.dynamicAccentSupported(31))
        assertTrue(Appearance.dynamicAccentSupported(34))
        assertTrue(Appearance.dynamicAccentSupported(36))
        assertEquals(31, Appearance.DYNAMIC_ACCENT_MIN_SDK)
    }

    @Test
    fun themeModeParsesAndDefaultsToSystem() {
        assertEquals(Appearance.ThemeMode.SYSTEM, Appearance.ThemeMode.fromPref(null))
        assertEquals(Appearance.ThemeMode.SYSTEM, Appearance.ThemeMode.fromPref("nope"))
        assertEquals(Appearance.ThemeMode.SYSTEM, Appearance.ThemeMode.fromPref("system"))
        assertEquals(Appearance.ThemeMode.LIGHT, Appearance.ThemeMode.fromPref("light"))
        assertEquals(Appearance.ThemeMode.DARK, Appearance.ThemeMode.fromPref("dark"))
        assertEquals(listOf("System", "Paper", "Carbon"), Appearance.ThemeMode.entries.map { it.label })
    }

    @Test
    fun subtitlesCoverUnsupportedOffAndOn() {
        val unsupported = Appearance.dynamicAccentSubtitle(supported = false, enabled = true)
        assertTrue(unsupported.contains("Android 12"))
        assertTrue(unsupported.contains("Not available"))

        val off = Appearance.dynamicAccentSubtitle(supported = true, enabled = false)
        assertTrue(off.startsWith("Off"))
        assertTrue(off.contains("Signal lime"))

        val on = Appearance.dynamicAccentSubtitle(supported = true, enabled = true)
        assertTrue(on.startsWith("On"))
        assertTrue(on.contains("wallpaper"))
        assertTrue(on.contains("Paper Signal"))
        assertFalse(on == off)

        assertTrue(Appearance.THEME_SUBTITLE.contains("System"))
        assertTrue(Appearance.THEME_SUBTITLE.contains("Paper"))
        assertTrue(Appearance.THEME_SUBTITLE.contains("Carbon"))
    }

    @Test
    fun preferenceKeysAreStable() {
        assertEquals("theme", Appearance.KEY_THEME)
        assertEquals("dynamic_accent", Appearance.KEY_DYNAMIC_ACCENT)
        assertEquals("dynamic_color", Appearance.LEGACY_KEY_DYNAMIC_COLOR)
    }
}
