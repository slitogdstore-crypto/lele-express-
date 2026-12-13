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
import com.example.core.ThemeMode

private val LeleKuDarkColorScheme = darkColorScheme(
    primary = OceanPrimaryDark,
    onPrimary = Color(0xFF00344A),
    primaryContainer = OceanPrimaryContainerDark,
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = AquaSecondaryDark,
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = SunTertiaryDark,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = DeepOceanBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = DeepOceanSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = DeepOceanSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = DeepOceanOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

private val LeleKuLightColorScheme = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = Color.White,
    primaryContainer = OceanPrimaryContainer,
    onPrimaryContainer = OceanOnPrimaryContainer,
    secondary = AquaSecondary,
    onSecondary = Color.White,
    secondaryContainer = AquaSecondaryContainer,
    onSecondaryContainer = AquaOnSecondaryContainer,
    tertiary = SunTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SunTertiaryContainer,
    onTertiaryContainer = SunOnTertiaryContainer,
    background = IceBackground,
    onBackground = SlateText,
    surface = IceSurface,
    onSurface = SlateText,
    surfaceVariant = IceSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = IceOutline,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

val LeleKuShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun LeleKuExpressTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) LeleKuDarkColorScheme else LeleKuLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = LeleKuShapes,
        content = content
    )
}
