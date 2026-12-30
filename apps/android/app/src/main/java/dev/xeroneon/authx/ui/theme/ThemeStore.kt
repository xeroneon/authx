package dev.xeroneon.authx.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import dev.xeroneon.authx.core.Appearance

/** Persists appearance preferences in the same SharedPreferences file the controller uses. */
object ThemeStore {
    private const val PREFS = "authx_prefs"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun themeMode(context: Context): Appearance.ThemeMode =
        Appearance.ThemeMode.fromPref(prefs(context).getString(Appearance.KEY_THEME, null))

    fun setThemeMode(context: Context, mode: Appearance.ThemeMode) {
        prefs(context).edit().putString(Appearance.KEY_THEME, mode.pref).apply()
    }

    /**
     * Default is on for Android 12+, matching MailX/DriveX. Existing `dynamic_color` values
     * from the old Material You switch migrate transparently until the new key is written.
     */
    fun dynamicAccentEnabled(context: Context): Boolean {
        if (!Appearance.dynamicAccentSupported(Build.VERSION.SDK_INT)) return false
        val p = prefs(context)
        if (p.contains(Appearance.KEY_DYNAMIC_ACCENT)) {
            return p.getBoolean(Appearance.KEY_DYNAMIC_ACCENT, true)
        }
        if (p.contains(Appearance.LEGACY_KEY_DYNAMIC_COLOR)) {
            return p.getBoolean(Appearance.LEGACY_KEY_DYNAMIC_COLOR, false)
        }
        return true
    }

    fun setDynamicAccentEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(Appearance.KEY_DYNAMIC_ACCENT, enabled).apply()
    }
}
