package dev.xeroneon.authx.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Copies a code to the clipboard and clears it again after 30 seconds if it is still the
 * primary clip. Shared by the vault screen and the Quick Settings tile.
 */
object ClipboardSupport {

    const val CLEAR_AFTER_MS = 30_000L

    private val handler = Handler(Looper.getMainLooper())

    fun copyCode(context: Context, code: String) {
        val appContext = context.applicationContext
        val clipboard = appContext.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("AuthX code", code))
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            val current = try {
                clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(appContext)?.toString()
            } catch (_: Exception) {
                null
            }
            if (current == code) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        clipboard.clearPrimaryClip()
                    } else {
                        clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                    }
                } catch (_: Exception) {
                }
            }
        }, CLEAR_AFTER_MS)
    }
}
