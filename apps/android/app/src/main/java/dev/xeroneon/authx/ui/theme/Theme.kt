package dev.xeroneon.authx.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.xeroneon.authx.core.Appearance
import kotlin.random.Random

private val AxShapes = Shapes(
    extraSmall = AxCutTiny,
    small = AxCutSmall,
    medium = AxCut,
    large = AxCut,
    extraLarge = AxCut,
)

@Composable
fun AuthXTheme(
    mode: Appearance.ThemeMode = Appearance.ThemeMode.SYSTEM,
    dynamicAccent: Boolean = true,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        Appearance.ThemeMode.LIGHT -> false
        Appearance.ThemeMode.DARK -> true
        Appearance.ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val accent = remember(dynamicAccent) {
        if (dynamicAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            materialYouAccent(context)
        } else {
            AxLimeDefault
        }
    }
    SideEffect { setAxAccent(accent) }
    val colors = if (dark) {
        AxCarbonSignal.copy(
            accent = accent,
            onAccent = AxInk,
            accentSoft = accent.copy(alpha = 0.16f),
            signal = accent,
            onSignal = AxInk,
        )
    } else {
        AxPaperSignal.copy(
            accent = AxInk,
            onAccent = accent,
            accentSoft = accent,
            signal = accent,
            onSignal = AxInk,
        )
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.text,
            secondary = colors.textMuted,
            onSecondary = colors.bg,
            secondaryContainer = colors.surfaceRaised,
            onSecondaryContainer = colors.text,
            tertiary = colors.signal,
            onTertiary = colors.onSignal,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.surfaceRaised,
            onSurfaceVariant = colors.textMuted,
            outline = colors.borderStrong,
            outlineVariant = colors.border,
            error = colors.danger,
            onError = AxInk,
            surfaceContainer = colors.surface,
            surfaceContainerLow = colors.surface,
            surfaceContainerLowest = colors.bg,
            surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerHighest = colors.surfaceHover,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.onSignal,
            secondary = colors.textMuted,
            onSecondary = colors.surface,
            secondaryContainer = colors.surfaceRaised,
            onSecondaryContainer = colors.text,
            tertiary = colors.signal,
            onTertiary = colors.onSignal,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.surfaceRaised,
            onSurfaceVariant = colors.textMuted,
            outline = colors.borderStrong,
            outlineVariant = colors.border,
            error = colors.danger,
            onError = AxPaperHi,
            surfaceContainer = colors.surface,
            surfaceContainerLow = colors.surface,
            surfaceContainerLowest = colors.bg,
            surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerHighest = colors.surfaceHover,
        )
    }
    CompositionLocalProvider(LocalAx provides colors) {
        MaterialTheme(colorScheme = scheme, typography = AxTypography, shapes = AxShapes) {
            CompositionLocalProvider(
                LocalTextStyle provides TextStyle(fontFamily = AxSans, fontSize = 14.sp, color = colors.text),
                content = content,
            )
        }
    }
}

/**
 * Paper Signal field: warm paper (or carbon) with the acid-lime ink wedge bleeding off the
 * top-right corner, plus a faint deterministic paper grain. In Carbon the wedge starts below
 * the top chrome (150dp) so paper controls are never placed directly on bright lime.
 */
fun Modifier.axField(colors: AxColors, wedge: Boolean = true): Modifier = drawBehind {
    drawRect(colors.bg)
    val w = size.width
    val h = size.height
    if (wedge) {
        val ww = 0.48f * w
        val left = w * 1.14f - ww
        val top = -30.dp.toPx()
        val hh = 245.dp.toPx()
        fun px(u: Float) = left + u * ww
        fun py(v: Float) = top + v * hh
        val wedgePath = Path().apply {
            moveTo(px(0.52f), py(0f))
            lineTo(px(1f), py(0f))
            lineTo(px(1f), py(1f))
            lineTo(px(0.18f), py(1f))
            lineTo(px(0.30f), py(0.74f))
            lineTo(px(0.08f), py(0.52f))
            lineTo(px(0.42f), py(0.34f))
            close()
        }
        if (colors.dark) {
            clipRect(top = 120.dp.toPx()) {
                drawPath(wedgePath, colors.signal)
            }
        } else {
            drawPath(wedgePath, colors.signal)
        }
    }
    // Faint print grain; fixed seed so it never flickers between frames.
    val rnd = Random(0x41584C)
    val count = ((w * h) / 5200f).toInt().coerceIn(120, 420)
    val grain = (if (colors.dark) colors.text else colors.text).copy(alpha = if (colors.dark) 0.035f else 0.04f)
    repeat(count) {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val r = 0.8f + rnd.nextFloat() * 1.3f
        drawCircle(color = grain, radius = r, center = Offset(x, y))
    }
}

/** Offset hard shadow for die-cut cards. Call before clip/background on the same modifier chain. */
fun Modifier.axOffsetShadow(
    colors: AxColors,
    cut: Dp = 14.dp,
    x: Dp = 3.dp,
    y: Dp = 3.dp,
): Modifier = drawBehind {
    val c = cut.toPx()
    val ox = x.toPx()
    val oy = y.toPx()
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(ox, oy)
        lineTo(ox + w - c, oy)
        lineTo(ox + w, oy + c)
        lineTo(ox + w, oy + h)
        lineTo(ox + c, oy + h)
        lineTo(ox, oy + h - c)
        close()
    }
    drawPath(path, colors.shadow.copy(alpha = if (colors.dark) 0.42f else 0.20f))
}

/** Offset shadow for a slab cut only at the top-right (Vault receipt slab). */
fun Modifier.axTopCutShadow(
    colors: AxColors,
    cut: Dp = 18.dp,
    x: Dp = 4.dp,
    y: Dp = 4.dp,
): Modifier = drawBehind {
    val c = cut.toPx()
    val ox = x.toPx()
    val oy = y.toPx()
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(ox, oy)
        lineTo(ox + w - c, oy)
        lineTo(ox + w, oy + c)
        lineTo(ox + w, oy + h)
        lineTo(ox, oy + h)
        close()
    }
    drawPath(path, colors.shadow.copy(alpha = if (colors.dark) 0.45f else 0.22f))
}

/** Keeps status/navigation icon contrast aligned with the active Paper or Carbon field. */
@Composable
fun ApplySystemBars(dark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
}
