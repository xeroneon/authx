package dev.xeroneon.authx.core

/**
 * Appearance settings metadata (pure Kotlin so the rules are JVM-testable).
 *
 * Material You dynamic color comes from the Android 12+ system wallpaper palette; on older
 * releases AuthX keeps its own teal palette and the Settings row explains why it is disabled.
 */
object Appearance {
    const val KEY_DYNAMIC_COLOR = "dynamic_color"
    const val DYNAMIC_COLOR_MIN_SDK = 31

    fun dynamicColorSupported(sdkInt: Int): Boolean = sdkInt >= DYNAMIC_COLOR_MIN_SDK

    fun dynamicColorSubtitle(supported: Boolean, enabled: Boolean): String = when {
        !supported -> "Not available on this Android version — needs Android 12 or newer"
        enabled -> "On — following your wallpaper and system colors"
        else -> "Off — using AuthX teal; turn on to follow your wallpaper and system colors"
    }
}
