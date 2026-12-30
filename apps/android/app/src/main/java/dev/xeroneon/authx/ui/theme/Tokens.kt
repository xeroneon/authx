package dev.xeroneon.authx.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xeroneon.authx.R
import kotlin.math.pow

/** Paper Signal — Graphic Realism (shared family with MailX / DriveX). */
val AxInk = Color(0xFF0A0B09)
val AxPaper = Color(0xFFF0EFE8)
val AxPaperHi = Color(0xFFFBFAF4)
val AxPaperDim = Color(0xFFE6E3D7)
val AxLimeDefault = Color(0xFFC8FF14)
val AxLimeDeep = Color(0xFF9AC400)
val AxAlert = Color(0xFFFF5A1F)

private val AxLimeState = mutableStateOf(AxLimeDefault)

/** Signal lime, or the Material You wallpaper accent when that switch is on. */
val AxLime: Color get() = AxLimeState.value

internal fun setAxAccent(color: Color) {
    if (AxLimeState.value != color) AxLimeState.value = color
}

/** Die-cut chamfers used on slabs, tickets and cards. */
val AxCut = CutCornerShape(topStart = 0.dp, topEnd = 14.dp, bottomEnd = 0.dp, bottomStart = 14.dp)
val AxCutSmall = CutCornerShape(topStart = 0.dp, topEnd = 9.dp, bottomEnd = 0.dp, bottomStart = 9.dp)
val AxCutTiny = CutCornerShape(topStart = 0.dp, topEnd = 6.dp, bottomEnd = 0.dp, bottomStart = 6.dp)

val AxSans = FontFamily(
    Font(R.font.archivo, FontWeight.Normal),
    Font(R.font.archivo, FontWeight.Medium),
    Font(R.font.archivo, FontWeight.SemiBold),
    Font(R.font.archivo, FontWeight.Bold),
    Font(R.font.archivo, FontWeight.Black),
)

val AxMono = FontFamily(
    Font(R.font.plex_mono_regular, FontWeight.Normal),
    Font(R.font.plex_mono_medium, FontWeight.Medium),
    Font(R.font.plex_mono_semibold, FontWeight.SemiBold),
    Font(R.font.plex_mono_semibold, FontWeight.Bold),
)

val AxDisplay = FontFamily(Font(R.font.anton))

@Immutable
data class AxColors(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHover: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val signal: Color,
    val onSignal: Color,
    val slab: Color,
    val onSlab: Color,
    val onSlabMuted: Color,
    val slabLine: Color,
    val danger: Color,
    val dangerSoft: Color,
    val success: Color,
    val warning: Color,
    val inputBg: Color,
    val overlay: Color,
    val shadow: Color,
)

/** Paper Signal — Paper (light): warm paper stock, carbon ink, acid-lime signal. */
val AxPaperSignal = AxColors(
    dark = false,
    bg = AxPaper,
    surface = AxPaperHi,
    surfaceRaised = AxPaperDim,
    surfaceHover = Color(0xFFDDD9CB),
    border = Color(0x2E0A0B09),
    borderStrong = Color(0x660A0B09),
    text = AxInk,
    textMuted = Color(0xFF43463E),
    textSubtle = Color(0xFF6E7168),
    accent = AxInk,
    onAccent = AxLimeDefault,
    accentSoft = AxLimeDefault,
    signal = AxLimeDefault,
    onSignal = AxInk,
    slab = AxInk,
    onSlab = AxPaper,
    onSlabMuted = Color(0xB8F0EFE8),
    slabLine = Color(0x24F0EFE8),
    danger = Color(0xFFC92F1C),
    dangerSoft = Color(0xFFF6DCD4),
    success = Color(0xFF3D6B2E),
    warning = Color(0xFFB45309),
    inputBg = AxPaperHi,
    overlay = Color(0x700A0B09),
    shadow = AxInk,
)

/** Paper Signal — Carbon (dark): warm carbon field/sheets, paper ink, full-strength signal. */
val AxCarbonSignal = AxColors(
    dark = true,
    bg = Color(0xFF11120E),
    surface = Color(0xFF1A1C16),
    surfaceRaised = Color(0xFF20231B),
    surfaceHover = Color(0xFF22251C),
    border = Color(0x29F2F0E7),
    borderStrong = Color(0x57F2F0E7),
    text = Color(0xFFF2F0E7),
    textMuted = Color(0xC7F2F0E7),
    textSubtle = Color(0xA3F2F0E7),
    accent = AxLimeDefault,
    onAccent = AxInk,
    accentSoft = Color(0x29C8FF14),
    signal = AxLimeDefault,
    onSignal = AxInk,
    slab = AxInk,
    onSlab = AxPaper,
    onSlabMuted = Color(0xB8F0EFE8),
    slabLine = Color(0x24F0EFE8),
    danger = Color(0xFFFF8A7D),
    dangerSoft = Color(0x29FF6A3D),
    success = Color(0xFFB9F06A),
    warning = Color(0xFFFFC857),
    inputBg = Color(0xFF191B15),
    overlay = Color(0xA6000000),
    shadow = Color.Black,
)

val LocalAx = staticCompositionLocalOf { AxPaperSignal }

val AxTypography = Typography(
    displayLarge = TextStyle(fontFamily = AxDisplay, fontSize = 54.sp, lineHeight = 56.sp, letterSpacing = 0.5.sp),
    displayMedium = TextStyle(fontFamily = AxDisplay, fontSize = 44.sp, lineHeight = 46.sp, letterSpacing = 0.4.sp),
    displaySmall = TextStyle(fontFamily = AxDisplay, fontSize = 36.sp, lineHeight = 38.sp, letterSpacing = 0.3.sp),
    headlineLarge = TextStyle(fontFamily = AxDisplay, fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = 0.3.sp),
    headlineMedium = TextStyle(fontFamily = AxDisplay, fontSize = 27.sp, lineHeight = 29.sp, letterSpacing = 0.2.sp),
    headlineSmall = TextStyle(fontFamily = AxDisplay, fontSize = 23.sp, lineHeight = 25.sp, letterSpacing = 0.2.sp),
    titleLarge = TextStyle(fontFamily = AxSans, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = AxSans, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontFamily = AxSans, fontSize = 13.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontFamily = AxSans, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = AxSans, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = AxSans, fontSize = 11.5.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = AxMono, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.9.sp),
    labelMedium = TextStyle(fontFamily = AxMono, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp),
    labelSmall = TextStyle(fontFamily = AxMono, fontSize = 8.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.7.sp),
)

internal fun materialYouAccent(context: Context): Color {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return AxLimeDefault
    val seed = dynamicLightColorScheme(context).primary
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
            (seed.red * 255f).toInt().coerceIn(0, 255),
            (seed.green * 255f).toInt().coerceIn(0, 255),
            (seed.blue * 255f).toInt().coerceIn(0, 255),
        ),
        hsv,
    )
    val hue = hsv[0]
    val sat = hsv[1].coerceIn(0.55f, 0.90f)
    val base = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat * 100f, 96f)))
    fun lum(c: Color): Float {
        fun ch(v: Float): Float = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        return 0.2126f * ch(c.red) + 0.7152f * ch(c.green) + 0.0722f * ch(c.blue)
    }
    var accent = base
    var mix = 0f
    while (lum(accent) < 0.30f && mix < 1f) {
        mix = (mix + 0.04f).coerceAtMost(1f)
        accent = Color(
            base.red + (AxPaperHi.red - base.red) * mix,
            base.green + (AxPaperHi.green - base.green) * mix,
            base.blue + (AxPaperHi.blue - base.blue) * mix,
            1f,
        )
    }
    return accent
}
