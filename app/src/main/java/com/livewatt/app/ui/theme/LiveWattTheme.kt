package com.livewatt.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.livewatt.app.domain.model.AccentPalette

object OledColors {
    val PureBlack = Color(0xFF000000)
    val SurfaceCard = Color(0xFF0D0D0D)
    val SurfaceElevated = Color(0xFF141414)
    val BorderHairline = Color(0xFF1F1F1F)
    val TextPrimary = Color(0xFFF5F5F5)
    val TextSecondary = Color(0xFF9A9A9A)
    val TextMuted = Color(0xFF5E5E5E)
    val DangerRed = Color(0xFFFF453A)
    val WarningAmber = Color(0xFFFFB020)
    val OkGreen = Color(0xFF34C759)
}

private val LiveWattTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 84.sp,
        letterSpacing = (-2.5).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 56.sp,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 1.2.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        letterSpacing = 0.8.sp,
        fontFeatureSettings = "tnum"
    )
)

@Composable
fun LiveWattTheme(
    accentPalette: AccentPalette = AccentPalette.PURE_WHITE,
    content: @Composable () -> Unit
) {
    val accent = Color(accentPalette.hexColor)
    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.Black,
        secondary = accent.copy(alpha = 0.85f),
        onSecondary = Color.Black,
        background = OledColors.PureBlack,
        onBackground = OledColors.TextPrimary,
        surface = OledColors.SurfaceCard,
        onSurface = OledColors.TextPrimary,
        surfaceVariant = OledColors.SurfaceElevated,
        onSurfaceVariant = OledColors.TextSecondary,
        outline = OledColors.BorderHairline,
        error = OledColors.DangerRed,
        onError = Color.White
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LiveWattTypography,
        content = content
    )
}
