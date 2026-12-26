package dev.xeroneon.authx.ui.theme

import android.content.Context
import android.os.Build
import dev.xeroneon.authx.core.Appearance

/** Persists the appearance preference in the same SharedPreferences file the controller uses. */
object ThemeStore {
    private const val PREFS = "authx_prefs"

    fun dynamicColorEnabled(context: Context): Boolean {
        if (!Appearance.dynamicColorSupported(Build.VERSION.SDK_INT)) return false
        return context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(Appearance.KEY_DYNAMIC_COLOR, false)
    }

    fun setDynamicColorEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(Appearance.KEY_DYNAMIC_COLOR, enabled)
            .apply()
    }
}
