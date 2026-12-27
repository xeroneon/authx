package dev.xeroneon.authx.platform

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle

/**
 * Clipboard helpers shared by the vault screen, Quick Settings tile and About screen.
 * Code copies are flagged sensitive on Android 13+ (so clipboard previews don't show the
 * code) and cleared again after 30 seconds if the clipboard still holds that exact code.
 */
object ClipboardSupport {

    const val CLEAR_AFTER_MS = 30_000L

    private val handler = Handler(Looper.getMainLooper())

    fun copyCode(context: Context, code: String) {
        val appContext = context.applicationContext
        val clipboard = appContext.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText("AuthX code", code)
        markSensitive(clip)
        clipboard.setPrimaryClip(clip)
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

    /** Copy non-secret text (e.g. a source-code URL) without the 30 s auto-clear. */
    fun copyText(context: Context, label: String, text: String) {
        val clipboard = context.applicationContext.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun markSensitive(clip: ClipData) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        try {
            val extras = PersistableBundle()
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            clip.description.extras = extras
        } catch (_: Exception) {
        }
    }
}
