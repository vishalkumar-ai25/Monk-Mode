package com.stayfocused.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// --- Legacy Static Light Tokens (kept for non-composable callers / tests) ------
val MonkCanvas = Color(0xFFF6F4EF)
val MonkCard = Color(0xFFFFFFFF)
val MonkCardAlt = Color(0xFFEFECE6)
val MonkLine = Color(0xFFE4DFD6)
val MonkText = Color(0xFF171512)
val MonkMuted = Color(0xFF6E6960)
val MonkEmber = Color(0xFFC26418)
val MonkEmberDim = Color(0xFFFDF1E4)
val MonkDanger = Color(0xFFC43E32)
val MonkSage = Color(0xFF2F7347)
val MonkPanel = Color(0xFFFFFFFF)
val MonkInk = Color(0xFFFFFFFF)

/**
 * Semantic color palette that adapts seamlessly between Monk Light (Editorial Paper)
 * and Monk Dark (Obsidian Calm).
 */
@Immutable
data class MonkExtendedColors(
    val canvas: Color,
    val card: Color,
    val cardAlt: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val ember: Color,
    val emberDim: Color,
    val sage: Color,
    val sageDim: Color,
    val danger: Color,
    val dangerDim: Color,
    val panel: Color,
    val onAccent: Color,
    val isDark: Boolean
)

val LightMonkColors = MonkExtendedColors(
    canvas = Color(0xFFF6F4EF),
    card = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFEFECE6),
    line = Color(0xFFE4DFD6),
    text = Color(0xFF171512),
    muted = Color(0xFF6E6960),
    ember = Color(0xFFC26418),
    emberDim = Color(0xFFFDF1E4),
    sage = Color(0xFF2F7347),
    sageDim = Color(0xFFE8F4EC),
    danger = Color(0xFFC43E32),
    dangerDim = Color(0xFFFCEAE8),
    panel = Color(0xFFFFFFFF),
    onAccent = Color(0xFFFFFFFF),
    isDark = false
)

val DarkMonkColors = MonkExtendedColors(
    canvas = Color(0xFF0F0E0D),
    card = Color(0xFF181715),
    cardAlt = Color(0xFF22201D),
    line = Color(0xFF2D2A26),
    text = Color(0xFFF4F1EC),
    muted = Color(0xFF9B958C),
    ember = Color(0xFFE58B3A),
    emberDim = Color(0xFF2C1F14),
    sage = Color(0xFF57B878),
    sageDim = Color(0xFF15281C),
    danger = Color(0xFFE86357),
    dangerDim = Color(0xFF2E1816),
    panel = Color(0xFF141311),
    onAccent = Color(0xFF14110E),
    isDark = true
)

val LocalMonkColors = staticCompositionLocalOf { LightMonkColors }

val MonkModeLightColorScheme = lightColorScheme(
    primary = LightMonkColors.ember,
    onPrimary = LightMonkColors.onAccent,
    primaryContainer = LightMonkColors.emberDim,
    onPrimaryContainer = LightMonkColors.text,
    secondary = LightMonkColors.sage,
    onSecondary = Color.White,
    secondaryContainer = LightMonkColors.sageDim,
    onSecondaryContainer = LightMonkColors.text,
    error = LightMonkColors.danger,
    onError = Color.White,
    errorContainer = LightMonkColors.dangerDim,
    onErrorContainer = LightMonkColors.danger,
    background = LightMonkColors.canvas,
    onBackground = LightMonkColors.text,
    surface = LightMonkColors.card,
    onSurface = LightMonkColors.text,
    surfaceVariant = LightMonkColors.cardAlt,
    onSurfaceVariant = LightMonkColors.muted,
    outline = LightMonkColors.line,
    outlineVariant = LightMonkColors.line,
    inverseSurface = LightMonkColors.text,
    inverseOnSurface = LightMonkColors.card,
    inversePrimary = LightMonkColors.emberDim,
    scrim = Color(0x66000000)
)

val MonkModeDarkColorScheme = darkColorScheme(
    primary = DarkMonkColors.ember,
    onPrimary = DarkMonkColors.onAccent,
    primaryContainer = DarkMonkColors.emberDim,
    onPrimaryContainer = DarkMonkColors.text,
    secondary = DarkMonkColors.sage,
    onSecondary = DarkMonkColors.onAccent,
    secondaryContainer = DarkMonkColors.sageDim,
    onSecondaryContainer = DarkMonkColors.text,
    error = DarkMonkColors.danger,
    onError = DarkMonkColors.onAccent,
    errorContainer = DarkMonkColors.dangerDim,
    onErrorContainer = DarkMonkColors.danger,
    background = DarkMonkColors.canvas,
    onBackground = DarkMonkColors.text,
    surface = DarkMonkColors.card,
    onSurface = DarkMonkColors.text,
    surfaceVariant = DarkMonkColors.cardAlt,
    onSurfaceVariant = DarkMonkColors.muted,
    outline = DarkMonkColors.line,
    outlineVariant = DarkMonkColors.line,
    inverseSurface = DarkMonkColors.text,
    inverseOnSurface = DarkMonkColors.card,
    inversePrimary = DarkMonkColors.emberDim,
    scrim = Color(0x99000000)
)

/** Backwards-compatible alias for the light Material3 color scheme. */
val MonkModeColorScheme = MonkModeLightColorScheme

val MonkTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

val MonkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object MonkTheme {
    val colors: MonkExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMonkColors.current
}

@Composable
fun MonkModeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val extendedColors = if (darkTheme) DarkMonkColors else LightMonkColors
    val colorScheme = if (darkTheme) MonkModeDarkColorScheme else MonkModeLightColorScheme

    CompositionLocalProvider(LocalMonkColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MonkTypography,
            shapes = MonkShapes,
            content = content
        )
    }
}
