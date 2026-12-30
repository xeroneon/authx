package dev.xeroneon.authx

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.xeroneon.authx.ui.AuthXApp
import dev.xeroneon.authx.ui.theme.AuthXTheme

/** Hosts the Compose UI. FragmentActivity is required by androidx BiometricPrompt. */
class MainActivity : FragmentActivity() {

    private lateinit var controller: AuthXController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Block screenshots / screen recording of codes and the unlocked vault.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        controller = AuthXController(this, lifecycleScope)
        setContent {
            AuthXTheme(
                mode = controller.themeMode,
                dynamicAccent = controller.dynamicAccent,
            ) {
                AuthXApp(controller)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        controller.onAppResumed()
    }

    override fun onStop() {
        super.onStop()
        // Auto-lock: leaving the app (home, recents, screen off) wipes the data key from memory,
        // immediately or after the configured grace period, except while our own SAF file
        // picker is in front of us.
        if (!isChangingConfigurations) controller.onAppStopped()
    }
}
