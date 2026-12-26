package dev.xeroneon.authx

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.xeroneon.authx.ui.AuthXApp
import dev.xeroneon.authx.ui.theme.AuthXTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AuthXTheme {
                AuthXApp()
            }
        }
    }
}
