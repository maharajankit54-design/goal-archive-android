package com.goalarchive.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Royal Dark Palette (Deep Midnight Navy + Charcoal + Muted Champagne Gold)
val RoyalDarkBackground = Color(0xFF0B1120)
val RoyalDarkSurface = Color(0xFF141C2F)
val RoyalDarkSurfaceVariant = Color(0xFF1E293B)
val RoyalDarkGold = Color(0xFFD4AF37)
val RoyalDarkGoldHighlight = Color(0xFFE5C97B)
val RoyalDarkBorder = Color(0xFF28354D)
val RoyalDarkTextPrimary = Color(0xFFF8FAFC)
val RoyalDarkTextSecondary = Color(0xFF94A3B8)

// Royal Light Palette (Warm Ivory + Soft White + Muted Gold + Elegant Navy)
val RoyalLightBackground = Color(0xFFFAF7F0)
val RoyalLightSurface = Color(0xFFFFFFFF)
val RoyalLightSurfaceVariant = Color(0xFFF2ECE0)
val RoyalLightGold = Color(0xFF9A7228)
val RoyalLightNavy = Color(0xFF0F172A)
val RoyalLightBorder = Color(0xFFE4DCCB)
val RoyalLightTextSecondary = Color(0xFF475569)

// Semantic Status Colors
val StatusOkGreen = Color(0xFF16A34A)
val StatusMissedRed = Color(0xFFDC2626)
val StatusPendingAmber = Color(0xFFD97706)

data class GoalArchiveDesignTokens(
    val isRoyalDark: Boolean,
    val cardBorder: Color,
    val accentGold: Color,
    val cardRadiusDp: Int = 18,
    val sectionSpacingDp: Int = 14
)

val LocalGoalArchiveTokens = staticCompositionLocalOf {
    GoalArchiveDesignTokens(
        isRoyalDark = true,
        cardBorder = RoyalDarkBorder,
        accentGold = RoyalDarkGold
    )
}

private val RoyalDarkColorScheme = darkColorScheme(
    primary = RoyalDarkGold,
    onPrimary = Color(0xFF0B1120),
    secondary = RoyalDarkGoldHighlight,
    onSecondary = Color(0xFF0B1120),
    background = RoyalDarkBackground,
    onBackground = RoyalDarkTextPrimary,
    surface = RoyalDarkSurface,
    onSurface = RoyalDarkTextPrimary,
    surfaceVariant = RoyalDarkSurfaceVariant,
    onSurfaceVariant = RoyalDarkTextSecondary,
    outline = RoyalDarkBorder
)

private val RoyalLightColorScheme = lightColorScheme(
    primary = RoyalLightGold,
    onPrimary = Color.White,
    secondary = RoyalLightNavy,
    onSecondary = Color.White,
    background = RoyalLightBackground,
    onBackground = RoyalLightNavy,
    surface = RoyalLightSurface,
    onSurface = RoyalLightNavy,
    surfaceVariant = RoyalLightSurfaceVariant,
    onSurfaceVariant = RoyalLightTextSecondary,
    outline = RoyalLightBorder
)

// Devanagari-optimized typography with comfortable line height
val GoalArchiveTypography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
    headlineSmall = TextStyle(fontSize = 21.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun GoalArchiveTheme(
    themeMode: String = "ROYAL_DARK",
    fontScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val useRoyalDark = when (themeMode) {
        "ROYAL_DARK" -> true
        "ROYAL_LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val tokens = GoalArchiveDesignTokens(
        isRoyalDark = useRoyalDark,
        cardBorder = if (useRoyalDark) RoyalDarkBorder else RoyalLightBorder,
        accentGold = if (useRoyalDark) RoyalDarkGold else RoyalLightGold
    )
    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * fontScaleMultiplier).coerceIn(0.85f, 1.45f)
    )
    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalGoalArchiveTokens provides tokens
    ) {
        MaterialTheme(
            colorScheme = if (useRoyalDark) RoyalDarkColorScheme else RoyalLightColorScheme,
            typography = GoalArchiveTypography,
            content = content
        )
    }
}
