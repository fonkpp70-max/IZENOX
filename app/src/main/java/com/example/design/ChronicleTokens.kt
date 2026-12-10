package com.example.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object ChronicleColors {
    val Midnight = Color(0xFF00030E)
    val Obsidian = Color(0xFF0B0E1A)
    val ObsidianElevated = Color(0xFF111526)
    val DarkPlum = Color(0xFF2C1B2F)
    val MutedViolet = Color(0xFF5E3A5C)
    val DustyRose = Color(0xFFB47A9A)
    val SoftWhite = Color(0xFFF3E9EC)

    // Semantic extensions derived strictly from the core palette
    val TextSecondary = Color(0xFFC8B8C1)
    val TextMuted = Color(0xFF8C7A85)
    val HairlineBorder = Color(0x38B47A9A)
    val SubtleDivider = Color(0x24F3E9EC)
    val DangerRose = Color(0xFFE07A8F)
    val ConfirmedAccent = Color(0xFFB47A9A)
    val BackgroundEventAccent = Color(0xFF8E6E9E)
    val RumorEventAccent = Color(0xFFD0A38B)
    val SuccessTint = Color(0xFF8BB8A8)

    // Liquid Glass Gradient Tokens
    val GlassRimBrush: Brush = Brush.linearGradient(
        colors = listOf(
            SoftWhite.copy(alpha = 0.30f),
            DustyRose.copy(alpha = 0.36f),
            MutedViolet.copy(alpha = 0.16f),
            SoftWhite.copy(alpha = 0.08f)
        )
    )

    val GlassActiveRimBrush: Brush = Brush.linearGradient(
        colors = listOf(
            SoftWhite.copy(alpha = 0.48f),
            DustyRose.copy(alpha = 0.65f),
            MutedViolet.copy(alpha = 0.38f),
            DustyRose.copy(alpha = 0.25f)
        )
    )

    val GlassCardBrush: Brush = Brush.linearGradient(
        colors = listOf(
            ObsidianElevated.copy(alpha = 0.78f),
            DarkPlum.copy(alpha = 0.38f),
            Obsidian.copy(alpha = 0.86f)
        )
    )

    val GlassGlowCardBrush: Brush = Brush.linearGradient(
        colors = listOf(
            MutedViolet.copy(alpha = 0.42f),
            DarkPlum.copy(alpha = 0.56f),
            Obsidian.copy(alpha = 0.84f)
        )
    )

    val GlassButtonBrush: Brush = Brush.linearGradient(
        colors = listOf(
            DustyRose.copy(alpha = 0.52f),
            MutedViolet.copy(alpha = 0.92f),
            DarkPlum.copy(alpha = 0.96f)
        )
    )
}

object ChronicleSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object ChronicleShapes {
    val CardSmall = RoundedCornerShape(16.dp)
    val CardMedium = RoundedCornerShape(22.dp)
    val CardLarge = RoundedCornerShape(26.dp)
    val Pill = RoundedCornerShape(999.dp)
    val Input = RoundedCornerShape(18.dp)
}
