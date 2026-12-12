package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaCrimsonBright,
    onPrimary = Color.White,
    primaryContainer = NovaCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = NovaCyan,
    onSecondary = Color(0xFF002533),
    secondaryContainer = NovaCyanContainer,
    onSecondaryContainer = Color(0xFFBFEFFF),
    tertiary = NovaAmber,
    onTertiary = Color(0xFF281800),
    background = NovaDeepSpace,
    onBackground = NovaTextPrimary,
    surface = NovaSpaceSurface,
    onSurface = NovaTextPrimary,
    surfaceVariant = NovaSpaceElevated,
    onSurfaceVariant = NovaTextSecondary,
    outline = NovaSpaceBorder,
    outlineVariant = Color(0xFF1D2A47),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF370006)
)

private val NovaLightColorScheme = lightColorScheme(
    primary = NovaCrimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4E6),
    onPrimaryContainer = Color(0xFF5C0A13),
    secondary = NovaCyanDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = NovaAmber,
    onTertiary = Color.White,
    background = NovaLightBackground,
    onBackground = NovaInkDark,
    surface = NovaLightSurface,
    onSurface = NovaInkDark,
    surfaceVariant = NovaLightSurfaceVariant,
    onSurfaceVariant = NovaInkMuted,
    outline = NovaLightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val NovaIncognitoColorScheme = darkColorScheme(
    primary = IncognitoAccent,
    onPrimary = Color(0xFF1D1042),
    primaryContainer = Color(0xFF372963),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = NovaCyan,
    onSecondary = Color(0xFF002533),
    secondaryContainer = Color(0xFF262044),
    onSecondaryContainer = Color(0xFFE0D7FF),
    tertiary = NovaAmber,
    onTertiary = Color(0xFF281800),
    background = IncognitoBackground,
    onBackground = Color(0xFFF3F0FF),
    surface = IncognitoSurface,
    onSurface = Color(0xFFF3F0FF),
    surfaceVariant = IncognitoElevated,
    onSurfaceVariant = Color(0xFFB8B0D4),
    outline = Color(0xFF42376B),
    outlineVariant = Color(0xFF2E264D)
)

val NovaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemePreference {
    SYSTEM, DARK, LIGHT
}

@Composable
fun NovaBrowserTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    isIncognito: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }

    val colorScheme = when {
        isIncognito -> NovaIncognitoColorScheme
        useDark -> NovaDarkColorScheme
        else -> NovaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NovaTypography,
        shapes = NovaShapes,
        content = content
    )
}
