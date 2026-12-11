package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WireScopeDarkScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBg,
    primaryContainer = DeepCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = WiredAmber,
    onSecondary = ObsidianBg,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = WiredAmber,
    tertiary = SignalEmerald,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = SignalEmerald,
    error = AlertCoral,
    onError = ObsidianBg,
    errorContainer = CoralContainer,
    onErrorContainer = AlertCoral,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline.copy(alpha = 0.55f)
)

private val WireScopeLightScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = BlueprintSurface,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = TealPrimaryLight,
    secondary = AmberSecondaryLight,
    onSecondary = BlueprintSurface,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = AmberSecondaryLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = BlueprintSurface,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = EmeraldTertiaryLight,
    error = CoralErrorLight,
    onError = BlueprintSurface,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralErrorLight,
    background = BlueprintBg,
    onBackground = TextPrimaryLight,
    surface = BlueprintSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = BlueprintSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLow = BlueprintSurface,
    surfaceContainer = BlueprintSurfaceHigh,
    surfaceContainerHigh = BlueprintSurfaceHigh,
    outline = BlueprintOutline,
    outlineVariant = BlueprintOutline.copy(alpha = 0.6f)
)

val WireScopeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WireScopeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) WireScopeDarkScheme else WireScopeLightScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = WireScopeTypography,
        shapes = WireScopeShapes,
        content = content
    )
}
