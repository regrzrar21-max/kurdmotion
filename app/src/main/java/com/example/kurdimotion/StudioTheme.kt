package com.example.kurdimotion

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Core Dark Cel-Studio Palette
val CelBackground = Color(0xFF0C0F1A)
val CelSurface = Color(0xFF141929)
val CelSurfaceElevated = Color(0xFF1B2236)
val CelSurfaceHighest = Color(0xFF232C45)
val CelSurfaceLowest = Color(0xFF080A12)

val CelAmberGold = Color(0xFFF7B733)
val CelAmberGoldDim = Color(0xFF3A2D12)
val CelOnAmberGold = Color(0xFF1F1600)

val CelCoral = Color(0xFFFF6B5B)
val CelCoralDim = Color(0xFF3D1917)
val CelOnCoral = Color(0xFF2A0503)

val CelTeal = Color(0xFF36D6C3)
val CelTealDim = Color(0xFF113532)
val CelOnTeal = Color(0xFF00211D)

val CelOnDark = Color(0xFFF3F5FC)
val CelOnDarkMuted = Color(0xFFB4BED8)
val CelOutline = Color(0xFF3A4566)
val CelOutlineSubtle = Color(0xFF262F4A)

private val KurdiMotionColorScheme = darkColorScheme(
    primary = CelAmberGold,
    onPrimary = CelOnAmberGold,
    primaryContainer = CelAmberGoldDim,
    onPrimaryContainer = Color(0xFFFFE29E),

    secondary = CelCoral,
    onSecondary = CelOnCoral,
    secondaryContainer = CelCoralDim,
    onSecondaryContainer = Color(0xFFFFCBC4),

    tertiary = CelTeal,
    onTertiary = CelOnTeal,
    tertiaryContainer = CelTealDim,
    onTertiaryContainer = Color(0xFFB3FFF4),

    background = CelBackground,
    onBackground = CelOnDark,

    surface = CelSurface,
    onSurface = CelOnDark,
    surfaceVariant = CelSurfaceElevated,
    onSurfaceVariant = CelOnDarkMuted,

    surfaceContainerLowest = CelSurfaceLowest,
    surfaceContainerLow = Color(0xFF101422),
    surfaceContainer = CelSurface,
    surfaceContainerHigh = CelSurfaceElevated,
    surfaceContainerHighest = CelSurfaceHighest,

    outline = CelOutline,
    outlineVariant = CelOutlineSubtle,

    error = CelCoral,
    onError = CelOnCoral,
    errorContainer = CelCoralDim,
    onErrorContainer = Color(0xFFFFD1CB),

    inverseSurface = Color(0xFFE7ECF8),
    inverseOnSurface = Color(0xFF141929),
    inversePrimary = Color(0xFF8C6200),
    scrim = Color(0xCC05070D)
)

// Standard Material 3 typography (no R.font.* references) tuned for clear Kurdish Sorani legibility.
val KurdiMotionTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 29.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 23.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    )
)

val KurdiMotionShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KurdiMotionTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = KurdiMotionColorScheme,
            typography = KurdiMotionTypography,
            shapes = KurdiMotionShapes,
            content = content
        )
    }
}

/**
 * Safely parses a #RRGGBB hex string returned by Gemini into a Compose Color.
 */
fun parseHexColorOrFallback(hex: String, fallback: Color): Color {
    val cleaned = hex.trim().removePrefix("#")
    val parsed = cleaned.toLongOrNull(16) ?: return fallback
    return when (cleaned.length) {
        6 -> Color(0xFF000000L or parsed)
        8 -> Color(parsed)
        else -> fallback
    }
}
