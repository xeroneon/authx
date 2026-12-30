package dev.xeroneon.authx.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import dev.xeroneon.authx.AppScreen
import dev.xeroneon.authx.AuthXController
import dev.xeroneon.authx.ui.components.ImportPreviewDialog
import dev.xeroneon.authx.ui.screens.AboutScreen
import dev.xeroneon.authx.ui.screens.AccountFormScreen
import dev.xeroneon.authx.ui.screens.QrScannerScreen
import dev.xeroneon.authx.ui.screens.SettingsScreen
import dev.xeroneon.authx.ui.screens.SetupScreen
import dev.xeroneon.authx.ui.screens.UnlockScreen
import dev.xeroneon.authx.ui.screens.VaultScreen
import dev.xeroneon.authx.ui.theme.ApplySystemBars
import dev.xeroneon.authx.ui.theme.LocalAx

/** Top-level navigation: setup -> unlock -> account list -> add/edit forms. */
@Composable
fun AuthXApp(controller: AuthXController) {
    val colors = LocalAx.current
    // The camera screen sits on an ink field in both themes, so it always keeps light icons.
    ApplySystemBars(dark = colors.dark || controller.screen == AppScreen.ScanQr)
    when (val screen = controller.screen) {
        AppScreen.Setup -> SetupScreen(controller)
        AppScreen.Unlock -> UnlockScreen(controller)
        AppScreen.VaultList -> VaultScreen(controller)
        AppScreen.AddAccount -> AccountFormScreen(controller, account = null)
        is AppScreen.EditAccount -> {
            val account = controller.accounts.firstOrNull { it.id == screen.id }
            if (account == null) {
                LaunchedEffect(screen.id) { controller.closeForm() }
            } else {
                AccountFormScreen(controller, account = account)
            }
        }
        AppScreen.Settings -> SettingsScreen(controller)
        AppScreen.About -> AboutScreen(controller)
        AppScreen.ScanQr -> QrScannerScreen(controller)
    }
    ImportPreviewDialog(controller)
}
