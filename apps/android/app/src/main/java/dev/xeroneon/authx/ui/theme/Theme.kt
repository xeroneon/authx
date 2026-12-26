package dev.xeroneon.authx.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

@Composable
fun AuthXTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = AuthXColors.accentBright,
            onPrimary = AuthXColors.bgDark,
            background = AuthXColors.bgDark,
            onBackground = AuthXColors.textDark,
            surface = AuthXColors.surfaceDark,
            onSurface = AuthXColors.textDark,
            onSurfaceVariant = AuthXColors.textMutedDark,
        )
    } else {
        lightColorScheme(
            primary = AuthXColors.accent,
            onPrimary = AuthXColors.surfaceLight,
            background = AuthXColors.bgLight,
            onBackground = AuthXColors.textLight,
            surface = AuthXColors.surfaceLight,
            onSurface = AuthXColors.textLight,
            onSurfaceVariant = AuthXColors.textMutedLight,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
