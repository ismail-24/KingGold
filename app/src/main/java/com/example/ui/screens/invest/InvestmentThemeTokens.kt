package com.example.ui.screens.invest

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AppColors
import java.util.Locale
import kotlin.math.abs

@Immutable
data class InvestmentPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val heroContainer: Color,
    val heroContent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val border: Color,
    val accentBrass: Color,
    val accentBrassSoft: Color,
    val gainText: Color,
    val gainBackground: Color,
    val lossText: Color,
    val lossBackground: Color,
    val warningText: Color,
    val warningBackground: Color,
)

val LightInvestmentPalette = InvestmentPalette(
    isDark = false,
    background = AppColors.Parchment,
    surface = Color.White,
    surfaceElevated = AppColors.ParchmentDeep,
    heroContainer = AppColors.Ink,
    heroContent = Color.White,
    primaryText = AppColors.Ink,
    secondaryText = AppColors.Muted,
    border = AppColors.Line,
    accentBrass = AppColors.Brass,
    accentBrassSoft = AppColors.Brass.copy(alpha = 0.13f),
    gainText = AppColors.Trust,
    gainBackground = AppColors.TrustSoft,
    lossText = AppColors.Alert,
    lossBackground = AppColors.AlertSoft,
    warningText = AppColors.Seal,
    warningBackground = AppColors.BrassLight.copy(alpha = 0.20f),
)

val DarkInvestmentPalette = InvestmentPalette(
    isDark = true,
    background = Color(0xFF12100C),
    surface = Color(0xFF1C1812),
    surfaceElevated = Color(0xFF28221A),
    heroContainer = Color(0xFF241D13),
    heroContent = Color(0xFFF6EFE2),
    primaryText = Color(0xFFF4EDE0),
    secondaryText = Color(0xFFB5A78C),
    border = Color(0xFF3E3426),
    accentBrass = AppColors.BrassLight,
    accentBrassSoft = AppColors.BrassLight.copy(alpha = 0.18f),
    gainText = AppColors.LiveGainDark,
    gainBackground = Color(0xFF1B3327),
    lossText = Color(0xFFF08A75),
    lossBackground = Color(0xFF3B1E18),
    warningText = Color(0xFFE7BC6E),
    warningBackground = Color(0xFF382A14),
)

val LocalInvestPalette = compositionLocalOf { LightInvestmentPalette }
val LocalInvestArabic = compositionLocalOf { true }

@Composable
fun ProvideInvestmentLocals(
    darkMode: Boolean,
    isArabic: Boolean,
    content: @Composable () -> Unit,
) {
    val palette = if (darkMode) DarkInvestmentPalette else LightInvestmentPalette
    CompositionLocalProvider(
        LocalInvestPalette provides palette,
        LocalInvestArabic provides isArabic,
        content = content,
    )
}

@Composable
fun tr(ar: String, en: String): String =
    if (LocalInvestArabic.current) ar else en

fun formatEgp(amount: Double, isArabic: Boolean, decimals: Int = 2): String {
    val pattern = "%,.${decimals}f"
    val formatted = String.format(Locale.US, pattern, amount)
    return if (isArabic) "$formatted ج.م" else "$formatted EGP"
}

fun formatSignedEgp(amount: Double, isArabic: Boolean, decimals: Int = 2): String {
    val sign = if (amount >= 0.0) "+" else "-"
    val formatted = String.format(Locale.US, "%,.${decimals}f", abs(amount))
    return if (isArabic) "$sign$formatted ج.م" else "$sign$formatted EGP"
}

fun formatSignedPct(pct: Double): String {
    val sign = if (pct >= 0.0) "+" else ""
    return String.format(Locale.US, "$sign%.2f%%", pct)
}
