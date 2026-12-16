package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NeonObsidianColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ObsidianSurfaceHigh,
    onPrimaryContainer = TextPrimary,
    secondary = NeonGold,
    onSecondary = ObsidianBg,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = NeonGold,
    tertiary = NeonMagenta,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianBorder,
    error = NeonCoral,
    onError = ObsidianBg
)

@Composable
fun BloquesSeisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NeonObsidianColorScheme,
        typography = AppTypography,
        content = content
    )
}
