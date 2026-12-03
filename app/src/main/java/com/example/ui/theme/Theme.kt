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

private val CVRadarLightColorScheme = lightColorScheme(
    primary = SageOlivePrimary,
    onPrimary = Color.White,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = OnSageContainerLight,
    secondary = MetallicGold,
    onSecondary = Color.White,
    secondaryContainer = GoldContainerLight,
    onSecondaryContainer = OnGoldContainerLight,
    tertiary = SoftSageGreen,
    onTertiary = Color.White,
    tertiaryContainer = SubtleSurfaceVariant,
    onTertiaryContainer = AnthraciteText,
    background = IvoryBackground,
    onBackground = AnthraciteText,
    surface = PureCardSurface,
    onSurface = AnthraciteText,
    surfaceVariant = SoftCardSurface,
    onSurfaceVariant = SecondarySlateText,
    surfaceContainerLowest = PureCardSurface,
    surfaceContainerLow = SoftCardSurface,
    surfaceContainer = IvoryBackground,
    surfaceContainerHigh = SubtleSurfaceVariant,
    outline = SoftBorderOutline,
    outlineVariant = StrongBorderOutline,
    error = ErrorTerracotta,
    onError = Color.White,
    errorContainer = ErrorTerracottaBg,
    onErrorContainer = ErrorTerracotta
)

private val CVRadarDarkColorScheme = darkColorScheme(
    primary = SagePrimaryDark,
    onPrimary = ObsidianBackground,
    primaryContainer = SageContainerDark,
    onPrimaryContainer = IvoryTextDark,
    secondary = GoldSecondaryDark,
    onSecondary = ObsidianBackground,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = SoftWarmGold,
    tertiary = SoftSageGreen,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = IvoryTextDark,
    surface = AnthraciteCardSurface,
    onSurface = IvoryTextDark,
    surfaceVariant = AnthraciteElevatedSurface,
    onSurfaceVariant = MutedSageTextDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = AnthraciteCardSurface,
    surfaceContainer = AnthraciteCardSurface,
    surfaceContainerHigh = AnthraciteElevatedSurface,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = Color(0xFFE88D8D),
    onError = ObsidianBackground,
    errorContainer = Color(0xFF471C1C),
    onErrorContainer = Color(0xFFFFDAD6)
)

val CVRadarShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CVRadarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CVRadarDarkColorScheme else CVRadarLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CVRadarTypography,
        shapes = CVRadarShapes,
        content = content
    )
}
