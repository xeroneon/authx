package dev.xeroneon.authx.core

/**
 * Appearance settings metadata (pure Kotlin so the rules are JVM-testable).
 *
 * Theme preference follows MailX/DriveX: System / Paper (light) / Carbon (dark), with an
 * optional Material You accent (Android 12+) that recolors the signal accent while paper
 * and ink stay Paper Signal.
 */
object Appearance {
    const val KEY_THEME = "theme"
    const val KEY_DYNAMIC_ACCENT = "dynamic_accent"
    const val LEGACY_KEY_DYNAMIC_COLOR = "dynamic_color"
    const val DYNAMIC_ACCENT_MIN_SDK = 31

    enum class ThemeMode(val pref: String, val label: String) {
        SYSTEM("system", "System"),
        LIGHT("light", "Paper"),
        DARK("dark", "Carbon");

        companion object {
            fun fromPref(value: String?): ThemeMode = entries.firstOrNull { it.pref == value } ?: SYSTEM
        }
    }

    const val THEME_SUBTITLE =
        "System follows your device. Paper is the warm light theme; Carbon is the dark carbon-paper theme with the same acid-lime signal."

    fun dynamicAccentSupported(sdkInt: Int): Boolean = sdkInt >= DYNAMIC_ACCENT_MIN_SDK

    fun dynamicAccentSubtitle(supported: Boolean, enabled: Boolean): String = when {
        !supported -> "Not available on this Android version — needs Android 12 or newer"
        enabled -> "On — using your wallpaper color for the signal accent; paper and ink stay Paper Signal"
        else -> "Off — using the Signal lime accent on paper and ink"
    }
}
