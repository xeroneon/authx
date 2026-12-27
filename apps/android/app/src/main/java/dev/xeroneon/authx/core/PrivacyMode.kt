package dev.xeroneon.authx.core

/**
 * Privacy-screen preference (hide codes until each account is tapped). Pure helpers so the
 * pref key/masking/strings are unit-tested; the controller/UI persist it in `authx_prefs`
 * under [KEY_PRIVACY_SCREEN] (default off).
 */
object PrivacyMode {

    const val KEY_PRIVACY_SCREEN = "privacy_screen"

    fun settingsSubtitle(enabled: Boolean): String = if (enabled) {
        "On — codes stay hidden in the account list and Quick Settings tile until you tap to reveal"
    } else {
        "Off — codes are visible as soon as the vault unlocks"
    }

    /** Masked placeholder shown instead of a live code (6 digits -> two groups of 3 bullets). */
    fun maskCode(digits: Int): String {
        val count = digits.coerceIn(6, 10)
        return if (count <= 6) "••• •••" else if (count <= 8) "•••• ••••" else "••••• •••••"
    }

    const val TILE_HIDDEN_SUBTITLE = "Hidden — tap to open"
}
