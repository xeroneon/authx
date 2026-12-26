package dev.xeroneon.authx.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {

    @Test
    fun dynamicColorSupportStartsAtAndroid12() {
        assertFalse(Appearance.dynamicColorSupported(26))
        assertFalse(Appearance.dynamicColorSupported(30))
        assertTrue(Appearance.dynamicColorSupported(31))
        assertTrue(Appearance.dynamicColorSupported(34))
        assertTrue(Appearance.dynamicColorSupported(36))
        assertEquals(31, Appearance.DYNAMIC_COLOR_MIN_SDK)
    }

    @Test
    fun subtitleCoversUnsupportedOffAndOn() {
        val unsupported = Appearance.dynamicColorSubtitle(supported = false, enabled = true)
        assertTrue(unsupported.contains("Android 12"))
        assertTrue(unsupported.contains("Not available"))

        val off = Appearance.dynamicColorSubtitle(supported = true, enabled = false)
        assertTrue(off.startsWith("Off"))
        assertTrue(off.contains("AuthX teal"))

        val on = Appearance.dynamicColorSubtitle(supported = true, enabled = true)
        assertTrue(on.startsWith("On"))
        assertTrue(on.contains("wallpaper"))
        assertFalse(on == off)
    }

    @Test
    fun preferenceKeyIsStable() {
        assertEquals("dynamic_color", Appearance.KEY_DYNAMIC_COLOR)
    }
}
