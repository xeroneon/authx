package dev.xeroneon.authx.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import dev.xeroneon.authx.MainActivity
import dev.xeroneon.authx.R
import dev.xeroneon.authx.core.CodeFormat
import dev.xeroneon.authx.core.PrivacyMode
import dev.xeroneon.authx.core.sortAccounts
import dev.xeroneon.authx.platform.ClipboardSupport
import dev.xeroneon.authx.platform.VaultSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Quick Settings tile: while the vault is unlocked in the running app it shows the first
 * account's live code (and tapping copies it); when locked it says so and tapping opens the
 * app to unlock. With the privacy screen enabled it never shows a code on the tile and
 * tapping opens the app instead of copying.
 */
class AuthxTileService : TileService() {

    private var scope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        val newScope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
        scope = newScope
        newScope.launch {
            while (isActive) {
                renderTile()
                delay(1000L)
            }
        }
    }

    override fun onStopListening() {
        scope?.cancel()
        scope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        if (privacyEnabled()) {
            openApp()
            return
        }
        val accounts = VaultSession.accountsSnapshot()
        val first = accounts?.let { sortAccounts(it).firstOrNull() }
        if (first != null) {
            val epoch = System.currentTimeMillis() / 1000L
            val code = runCatching { first.codeAt(epoch) }.getOrNull()
            if (code != null) {
                ClipboardSupport.copyCode(this, code)
                Toast.makeText(applicationContext, "AuthX code copied", Toast.LENGTH_SHORT).show()
                renderTile()
                return
            }
        }
        openApp()
    }

    private fun privacyEnabled(): Boolean =
        getSharedPreferences("authx_prefs", Context.MODE_PRIVATE)
            .getBoolean(PrivacyMode.KEY_PRIVACY_SCREEN, false)

    private fun renderTile() {
        val tile = qsTile ?: return
        try {
            tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_authx)
            tile.label = getString(R.string.app_name)
            val accounts = VaultSession.accountsSnapshot()
            if (accounts == null) {
                tile.state = Tile.STATE_INACTIVE
                tile.subtitle = "Locked — tap to open"
            } else if (privacyEnabled()) {
                tile.state = Tile.STATE_ACTIVE
                tile.subtitle = PrivacyMode.TILE_HIDDEN_SUBTITLE
            } else {
                val first = sortAccounts(accounts).firstOrNull()
                if (first == null) {
                    tile.state = Tile.STATE_ACTIVE
                    tile.subtitle = "No accounts yet"
                } else {
                    val epoch = System.currentTimeMillis() / 1000L
                    val code = runCatching { first.codeAt(epoch) }.getOrNull()
                    tile.state = Tile.STATE_ACTIVE
                    tile.subtitle = if (code != null) {
                        val hotpTag = if (first.isHotp) " #${first.counter}" else ""
                        "${CodeFormat.format(code)} · ${first.title()}$hotpTag"
                    } else {
                        first.title()
                    }
                }
            }
            tile.updateTile()
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
