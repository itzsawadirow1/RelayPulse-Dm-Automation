package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeMode

private val RelayDarkColorScheme = darkColorScheme(
    primary = ElectricMint,
    onPrimary = OnElectricMint,
    primaryContainer = MintContainer,
    onPrimaryContainer = ElectricMint,
    secondary = SkyCyan,
    onSecondary = Color(0xFF002B40),
    secondaryContainer = Color(0xFF0E344D),
    onSecondaryContainer = SkyCyan,
    tertiary = VioletGroup,
    onTertiary = Color(0xFF230F4C),
    tertiaryContainer = Color(0xFF2B1D52),
    onTertiaryContainer = VioletGroup,
    background = MidnightBg,
    onBackground = Color(0xFFF1F5F9),
    surface = MidnightSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = MidnightSurfaceHigh,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = MidnightOutline,
    error = CoralError,
    onError = Color(0xFF450A0A),
)

private val RelayLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    background = LightBg,
    onBackground = Color(0xFF0F172A),
    surface = LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = LightSurfaceHigh,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val RelayCyberNeonColorScheme = darkColorScheme(
    primary = CyberMagenta,
    onPrimary = CyberOnMagenta,
    primaryContainer = CyberMagentaContainer,
    onPrimaryContainer = Color(0xFFFFB8DA),
    secondary = CyberCyan,
    onSecondary = Color(0xFF002924),
    secondaryContainer = Color(0xFF063833),
    onSecondaryContainer = CyberCyan,
    tertiary = CyberViolet,
    onTertiary = Color(0xFF1F0D4A),
    tertiaryContainer = Color(0xFF291659),
    onTertiaryContainer = Color(0xFFE0CEFF),
    background = CyberBg,
    onBackground = Color(0xFFF8F7FF),
    surface = CyberSurface,
    onSurface = Color(0xFFF8F7FF),
    surfaceVariant = CyberSurfaceHigh,
    onSurfaceVariant = Color(0xFFB3B4D6),
    outline = CyberOutline,
    error = Color(0xFFFF4D6D),
    onError = Color(0xFF420010),
)

private val RelayShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.DARK }

@Composable
private fun animColor(target: Color, label: String): Color {
    val color by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = label,
    )
    return color
}

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme = target.copy(
    primary = animColor(target.primary, "primary"),
    onPrimary = animColor(target.onPrimary, "onPrimary"),
    primaryContainer = animColor(target.primaryContainer, "primaryContainer"),
    onPrimaryContainer = animColor(target.onPrimaryContainer, "onPrimaryContainer"),
    secondary = animColor(target.secondary, "secondary"),
    onSecondary = animColor(target.onSecondary, "onSecondary"),
    secondaryContainer = animColor(target.secondaryContainer, "secondaryContainer"),
    onSecondaryContainer = animColor(target.onSecondaryContainer, "onSecondaryContainer"),
    tertiary = animColor(target.tertiary, "tertiary"),
    onTertiary = animColor(target.onTertiary, "onTertiary"),
    tertiaryContainer = animColor(target.tertiaryContainer, "tertiaryContainer"),
    onTertiaryContainer = animColor(target.onTertiaryContainer, "onTertiaryContainer"),
    background = animColor(target.background, "background"),
    onBackground = animColor(target.onBackground, "onBackground"),
    surface = animColor(target.surface, "surface"),
    onSurface = animColor(target.onSurface, "onSurface"),
    surfaceVariant = animColor(target.surfaceVariant, "surfaceVariant"),
    onSurfaceVariant = animColor(target.onSurfaceVariant, "onSurfaceVariant"),
    outline = animColor(target.outline, "outline"),
    error = animColor(target.error, "error"),
    onError = animColor(target.onError, "onError"),
)

@Composable
fun RelayPulseTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val targetScheme = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) RelayDarkColorScheme else RelayLightColorScheme
        AppThemeMode.LIGHT -> RelayLightColorScheme
        AppThemeMode.DARK -> RelayDarkColorScheme
        AppThemeMode.CYBER_NEON -> RelayCyberNeonColorScheme
    }
    val smoothScheme = animatedColorScheme(targetScheme)

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalAppThemeMode provides themeMode,
    ) {
        MaterialTheme(
            colorScheme = smoothScheme,
            typography = RelayTypography,
            shapes = RelayShapes,
            content = content,
        )
    }
}
