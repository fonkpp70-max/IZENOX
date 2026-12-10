package com.example.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ChronicleColorScheme = darkColorScheme(
    primary = ChronicleColors.MutedViolet,
    onPrimary = ChronicleColors.SoftWhite,
    primaryContainer = ChronicleColors.DarkPlum,
    onPrimaryContainer = ChronicleColors.SoftWhite,
    secondary = ChronicleColors.DustyRose,
    onSecondary = ChronicleColors.Midnight,
    secondaryContainer = ChronicleColors.DarkPlum,
    onSecondaryContainer = ChronicleColors.DustyRose,
    tertiary = ChronicleColors.DustyRose,
    onTertiary = ChronicleColors.Midnight,
    background = ChronicleColors.Midnight,
    onBackground = ChronicleColors.SoftWhite,
    surface = ChronicleColors.Obsidian,
    onSurface = ChronicleColors.SoftWhite,
    surfaceVariant = ChronicleColors.DarkPlum,
    onSurfaceVariant = ChronicleColors.TextSecondary,
    surfaceContainerLowest = ChronicleColors.Midnight,
    surfaceContainerLow = ChronicleColors.Obsidian,
    surfaceContainer = ChronicleColors.ObsidianElevated,
    surfaceContainerHigh = ChronicleColors.DarkPlum,
    surfaceContainerHighest = ChronicleColors.MutedViolet,
    outline = ChronicleColors.HairlineBorder,
    outlineVariant = ChronicleColors.SubtleDivider,
    error = ChronicleColors.DangerRose,
    onError = ChronicleColors.Midnight
)

private val ChronicleMaterialShapes = Shapes(
    small = ChronicleShapes.CardSmall,
    medium = ChronicleShapes.CardMedium,
    large = ChronicleShapes.CardLarge
)

@Composable
fun ChronicleTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ChronicleColorScheme,
        typography = ChronicleTypography,
        shapes = ChronicleMaterialShapes,
        content = content
    )
}
