package dev.xeroneon.authx.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun AuthXTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = AuthXColors.accentBright,
            onPrimary = AuthXColors.bgDark,
            primaryContainer = AuthXColors.surfaceVariantDark,
            onPrimaryContainer = AuthXColors.textDark,
            background = AuthXColors.bgDark,
            onBackground = AuthXColors.textDark,
            surface = AuthXColors.surfaceDark,
            onSurface = AuthXColors.textDark,
            surfaceVariant = AuthXColors.surfaceVariantDark,
            onSurfaceVariant = AuthXColors.textMutedDark,
            outline = AuthXColors.outlineDark,
            error = AuthXColors.dangerDark,
            onError = Color(0xFF2A0A0A),
        )
    } else {
        lightColorScheme(
            primary = AuthXColors.accent,
            onPrimary = AuthXColors.surfaceLight,
            primaryContainer = AuthXColors.surfaceVariantLight,
            onPrimaryContainer = AuthXColors.textLight,
            background = AuthXColors.bgLight,
            onBackground = AuthXColors.textLight,
            surface = AuthXColors.surfaceLight,
            onSurface = AuthXColors.textLight,
            surfaceVariant = AuthXColors.surfaceVariantLight,
            onSurfaceVariant = AuthXColors.textMutedLight,
            outline = AuthXColors.outlineLight,
            error = AuthXColors.dangerLight,
            onError = Color.White,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
