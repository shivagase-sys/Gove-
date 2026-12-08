package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MilapDarkColorScheme = darkColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralPrimaryDark,
    onPrimaryContainer = Color.White,
    secondary = AmberGold,
    onSecondary = Color(0xFF1E1200),
    secondaryContainer = Color(0xFF423008),
    onSecondaryContainer = AmberGoldSoft,
    tertiary = EmeraldSafe,
    onTertiary = Color(0xFF00211E),
    tertiaryContainer = Color(0xFF113936),
    onTertiaryContainer = Color(0xFFA2F2E9),
    background = DeepPlumBackground,
    onBackground = TextOnDark,
    surface = LoungeSurface,
    onSurface = TextOnDark,
    surfaceVariant = LoungeSurfaceElevated,
    onSurfaceVariant = TextMutedOnDark,
    surfaceContainerHigh = LoungeSurfaceElevated,
    surfaceContainerHighest = LoungeSurfaceBright,
    outline = OutlineSubtle,
    error = DangerCrimson,
    onError = Color.White
)

private val MilapLightColorScheme = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCE2),
    onPrimaryContainer = Color(0xFF490012),
    secondary = Color(0xFFD98A00),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEBC2),
    onSecondaryContainer = Color(0xFF332000),
    tertiary = Color(0xFF159B8E),
    onTertiary = Color.White,
    background = WarmCreamBackground,
    onBackground = TextOnLight,
    surface = WarmSurface,
    onSurface = TextOnLight,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = TextMutedOnLight,
    error = DangerCrimson,
    onError = Color.White
)

private val MilapShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MilapLiveTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MilapDarkColorScheme else MilapLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MilapTypography,
        shapes = MilapShapes,
        content = content
    )
}
