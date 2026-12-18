package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class PyCashExtendedColors(
    val income: Color,
    val expense: Color,
    val loan: Color,
    val info: Color,
    val aiAccent: Color,
    val cardElevated: Color,
    val isDark: Boolean
)

val LocalPyCashColors = staticCompositionLocalOf {
    PyCashExtendedColors(
        income = EmeraldPrimary,
        expense = CoralRed,
        loan = AmberGold,
        info = ElectricBlue,
        aiAccent = VioletAi,
        cardElevated = DarkSurfaceElevated,
        isDark = true
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF042F1E),
    primaryContainer = Color(0xFF0A3A2B),
    onPrimaryContainer = EmeraldSoft,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF172554),
    onSecondaryContainer = Color(0xFF93C5FD),
    tertiary = VioletAi,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2E1065),
    onTertiaryContainer = Color(0xFFC4B5FD),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E293B),
    error = CoralRed,
    onError = Color.White,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFCA5A5)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = ElectricBlueDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = VioletAiDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = CoralRedDark,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

val PyCashShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PyCashTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) {
        PyCashExtendedColors(
            income = EmeraldPrimary,
            expense = CoralRed,
            loan = AmberGold,
            info = ElectricBlue,
            aiAccent = VioletAi,
            cardElevated = DarkSurfaceElevated,
            isDark = true
        )
    } else {
        PyCashExtendedColors(
            income = EmeraldDark,
            expense = CoralRedDark,
            loan = AmberGoldDark,
            info = ElectricBlueDark,
            aiAccent = VioletAiDark,
            cardElevated = LightSurfaceElevated,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalPyCashColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PyCashTypography,
            shapes = PyCashShapes,
            content = content
        )
    }
}
