package dev.xeroneon.authx.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AuthTypography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AuthShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun AuthXTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme = if (useDynamic) {
        // Material You: wallpaper-derived tonal palette and contrast pairs from the system.
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) {
        darkColorScheme(
            primary = AuthXColors.accentBright,
            onPrimary = Color(0xFF05201D),
            primaryContainer = Color(0xFF123C3A),
            onPrimaryContainer = Color(0xFFC9F7F0),
            secondaryContainer = AuthXColors.surfaceVariantDark,
            onSecondaryContainer = AuthXColors.textDark,
            tertiary = Color(0xFF38BDF8),
            onTertiary = Color(0xFF04222F),
            background = AuthXColors.bgDark,
            onBackground = AuthXColors.textDark,
            surface = AuthXColors.surfaceDark,
            onSurface = AuthXColors.textDark,
            surfaceVariant = AuthXColors.surfaceVariantDark,
            onSurfaceVariant = AuthXColors.textMutedDark,
            surfaceContainer = AuthXColors.surfaceContainerDark,
            surfaceContainerHigh = AuthXColors.surfaceVariantDark,
            outline = AuthXColors.outlineDark,
            outlineVariant = AuthXColors.outlineSoftDark,
            error = AuthXColors.dangerDark,
            onError = Color(0xFF2A0A0A),
        )
    } else {
        lightColorScheme(
            primary = AuthXColors.accent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD2F3EE),
            onPrimaryContainer = Color(0xFF063B35),
            secondaryContainer = AuthXColors.surfaceVariantLight,
            onSecondaryContainer = AuthXColors.textLight,
            tertiary = Color(0xFF0E7490),
            onTertiary = Color.White,
            background = AuthXColors.bgLight,
            onBackground = AuthXColors.textLight,
            surface = AuthXColors.surfaceLight,
            onSurface = AuthXColors.textLight,
            surfaceVariant = AuthXColors.surfaceVariantLight,
            onSurfaceVariant = AuthXColors.textMutedLight,
            surfaceContainer = AuthXColors.surfaceContainerLight,
            surfaceContainerHigh = AuthXColors.surfaceVariantLight,
            outline = AuthXColors.outlineLight,
            outlineVariant = AuthXColors.outlineSoftLight,
            error = AuthXColors.dangerLight,
            onError = Color.White,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = AuthTypography, shapes = AuthShapes, content = content)
}

/**
 * Screen backdrop: a deep vertical wash with a soft primary glow bleeding in from the top-right
 * (plus a faint tertiary glint bottom-left in dark mode). Derived from the active color scheme
 * so it follows Material You too. Cheap to draw, no bitmaps, no network.
 */
@Composable
fun Modifier.vaultBackground(): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val dark = bg.luminance() < 0.5f
    val bottom = if (dark) lerp(bg, Color.Black, 0.38f) else lerp(bg, primary, 0.08f)
    return drawBehind {
        drawRect(brush = Brush.verticalGradient(listOf(bg, bottom)))
        val cx = size.width * 0.88f
        val cy = size.height * -0.03f
        val radius = size.width * 0.95f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = if (dark) 0.17f else 0.09f), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius,
            ),
            radius = radius,
            center = Offset(cx, cy),
        )
        if (dark) {
            val cx2 = size.width * 0.04f
            val cy2 = size.height * 0.86f
            val r2 = size.width * 0.8f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiary.copy(alpha = 0.055f), Color.Transparent),
                    center = Offset(cx2, cy2),
                    radius = r2,
                ),
                radius = r2,
                center = Offset(cx2, cy2),
            )
        }
    }
}
