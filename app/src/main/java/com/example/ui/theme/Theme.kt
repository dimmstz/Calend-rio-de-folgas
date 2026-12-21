package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class FolgaSemanticColors(
    val isDark: Boolean,
    val cardBorder: Color,
    val cardBorderStrong: Color,
    val elevatedSurface: Color,
    val weekendTint: Color,
    val dayOffBar: Color,
    val dayOffBg: Color,
    val dayOffBorder: Color,
    val dayOffText: Color,
    val holidayBar: Color,
    val holidayBg: Color,
    val holidayBorder: Color,
    val holidayText: Color,
    val forecastAccent: Color,
    val forecastBg: Color,
    val forecastBorder: Color,
    val forecastText: Color,
    val statusOk: Color,
    val statusOkBg: Color,
    val statusWarn: Color,
    val statusWarnBg: Color,
    val statusOver: Color,
    val statusOverBg: Color,
    val accentGradient: Brush,
    val subtleGradient: Brush,
)

private val LightFolgaSemanticColors = FolgaSemanticColors(
    isDark = false,
    cardBorder = LightOutline,
    cardBorderStrong = LightOutlineStrong,
    elevatedSurface = LightSurfaceElevated,
    weekendTint = WeekendLightTint,
    dayOffBar = DayOffAccent,
    dayOffBg = DayOffLightBg,
    dayOffBorder = DayOffLightBorder,
    dayOffText = DayOffAccentDeep,
    holidayBar = HolidayAccent,
    holidayBg = HolidayLightBg,
    holidayBorder = HolidayLightBorder,
    holidayText = HolidayAccentDeep,
    forecastAccent = ForecastAccent,
    forecastBg = ForecastLightBg,
    forecastBorder = ForecastLightBorder,
    forecastText = BrandIndigo,
    statusOk = StatusOkLight,
    statusOkBg = StatusOkBgLight,
    statusWarn = StatusWarnLight,
    statusWarnBg = StatusWarnBgLight,
    statusOver = StatusOverLight,
    statusOverBg = StatusOverBgLight,
    accentGradient = Brush.linearGradient(listOf(BrandBlue, BrandCyan, BrandViolet)),
    subtleGradient = Brush.linearGradient(
        listOf(
            BrandBlue.copy(alpha = 0.10f),
            BrandCyan.copy(alpha = 0.08f),
            BrandViolet.copy(alpha = 0.10f),
        )
    ),
)

private val DarkFolgaSemanticColors = FolgaSemanticColors(
    isDark = true,
    cardBorder = DarkOutline,
    cardBorderStrong = DarkOutlineStrong,
    elevatedSurface = DarkSurfaceElevated,
    weekendTint = WeekendDarkTint,
    dayOffBar = DayOffAccent,
    dayOffBg = DayOffDarkBg,
    dayOffBorder = DayOffDarkBorder,
    dayOffText = DayOffDarkText,
    holidayBar = HolidayAccent,
    holidayBg = HolidayDarkBg,
    holidayBorder = HolidayDarkBorder,
    holidayText = HolidayDarkText,
    forecastAccent = ForecastAccentDark,
    forecastBg = ForecastDarkBg,
    forecastBorder = ForecastDarkBorder,
    forecastText = ForecastDarkText,
    statusOk = StatusOkDark,
    statusOkBg = StatusOkBgDark,
    statusWarn = StatusWarnDark,
    statusWarnBg = StatusWarnBgDark,
    statusOver = StatusOverDark,
    statusOverBg = StatusOverBgDark,
    accentGradient = Brush.linearGradient(listOf(BrandBlue, BrandCyan, BrandViolet)),
    subtleGradient = Brush.linearGradient(
        listOf(
            BrandBlue.copy(alpha = 0.20f),
            BrandCyan.copy(alpha = 0.14f),
            BrandViolet.copy(alpha = 0.22f),
        )
    ),
)

val LocalFolgaColors = staticCompositionLocalOf { LightFolgaSemanticColors }

object FolgaTheme {
    val colors: FolgaSemanticColors
        @Composable get() = LocalFolgaColors.current
}

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = BrandViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = BrandCyan,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF164E63),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineStrong,
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandBlueLight,
    onPrimary = Color(0xFF0A1D4D),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = BrandVioletSoft,
    onSecondary = Color(0xFF28145C),
    secondaryContainer = Color(0xFF3B2475),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = BrandCyan,
    onTertiary = Color(0xFF062C33),
    tertiaryContainer = Color(0xFF154E5C),
    onTertiaryContainer = Color(0xFFCFFAFE),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineStrong,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun Folga5x2Theme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkFolgaSemanticColors else LightFolgaSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalFolgaColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
