package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

val LocalKingGoldDarkTheme = compositionLocalOf { false }

private val KingGoldLightColorScheme = lightColorScheme(
    primary = AppColors.Brass,
    onPrimary = Color.White,
    primaryContainer = AppColors.BrassLight,
    onPrimaryContainer = AppColors.Ink,
    secondary = AppColors.Trust,
    onSecondary = Color.White,
    secondaryContainer = AppColors.TrustSoft,
    onSecondaryContainer = AppColors.Trust,
    tertiary = AppColors.Seal,
    onTertiary = AppColors.Parchment,
    background = AppColors.Parchment,
    onBackground = AppColors.Ink,
    surface = AppColors.Parchment,
    onSurface = AppColors.Ink,
    surfaceVariant = AppColors.ParchmentDeep,
    onSurfaceVariant = AppColors.Muted,
    outline = AppColors.Line,
    outlineVariant = AppColors.Line,
    error = AppColors.Alert,
    onError = Color.White,
    errorContainer = AppColors.AlertSoft,
    onErrorContainer = AppColors.Alert,
)

private val KingGoldDarkColorScheme = darkColorScheme(
    primary = AppColors.BrassLight,
    onPrimary = AppColors.Ink,
    primaryContainer = Color(0xFF3E2D16),
    onPrimaryContainer = AppColors.Parchment,
    secondary = AppColors.LiveGainDark,
    onSecondary = Color(0xFF0E2218),
    secondaryContainer = Color(0xFF1D3329),
    onSecondaryContainer = AppColors.LiveGainDark,
    tertiary = AppColors.Brass,
    onTertiary = AppColors.Ink,
    background = Color(0xFF12100C),
    onBackground = Color(0xFFF3ECE0),
    surface = Color(0xFF1B1711),
    onSurface = Color(0xFFF3ECE0),
    surfaceVariant = Color(0xFF28221A),
    onSurfaceVariant = Color(0xFFB5A78C),
    outline = Color(0xFF3E3426),
    outlineVariant = Color(0xFF2D261C),
    error = Color(0xFFE57B64),
    onError = Color(0xFF2B100A),
    errorContainer = Color(0xFF421F18),
    onErrorContainer = Color(0xFFFFD8CF),
)

private val KingGoldShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun KingGoldTheme(
    darkTheme: Boolean = false,
    isRtl: Boolean = true,
    content: @Composable () -> Unit,
) {
    val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val scheme = if (darkTheme) KingGoldDarkColorScheme else KingGoldLightColorScheme
    CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalKingGoldDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KingGoldTypography,
            shapes = KingGoldShapes,
            content = content,
        )
    }
}
