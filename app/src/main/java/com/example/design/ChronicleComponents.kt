package com.example.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Ambient deep Midnight backdrop with restrained Dark Plum, Muted Violet, and Dusty Rose
 * radial light fields so Liquid Glass surfaces visibly refract depth.
 */
@Composable
fun ChronicleLiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChronicleColors.Midnight)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        ChronicleColors.Midnight,
                        ChronicleColors.Obsidian.copy(alpha = 0.65f),
                        ChronicleColors.Midnight
                    )
                )
            )
            // Upper-right Muted Violet / Dark Plum nebula
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ChronicleColors.MutedViolet.copy(alpha = 0.26f),
                        ChronicleColors.DarkPlum.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.12f),
                    radius = size.maxDimension * 0.55f
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.88f, size.height * 0.12f)
            )
            // Mid-left Dusty Rose ambient refraction
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ChronicleColors.DustyRose.copy(alpha = 0.14f),
                        ChronicleColors.DarkPlum.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.52f),
                    radius = size.maxDimension * 0.48f
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.10f, size.height * 0.52f)
            )
            // Lower-right Dark Plum depth glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ChronicleColors.DarkPlum.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.72f, size.height * 0.88f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.72f, size.height * 0.88f)
            )
        }
        content()
    }
}

@Composable
fun ChronicleSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = ChronicleShapes.CardMedium,
    containerColor: Color = ChronicleColors.Obsidian,
    borderColor: Color? = null,
    withAmbientGlow: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val fillBrush = when {
        withAmbientGlow -> ChronicleColors.GlassGlowCardBrush
        containerColor != ChronicleColors.Obsidian -> Brush.linearGradient(
            colors = listOf(
                containerColor.copy(alpha = 0.82f),
                ChronicleColors.DarkPlum.copy(alpha = 0.40f),
                containerColor.copy(alpha = 0.90f)
            )
        )
        else -> ChronicleColors.GlassCardBrush
    }

    val borderBrush = if (borderColor != null) {
        Brush.linearGradient(
            colors = listOf(
                borderColor.copy(alpha = 0.75f),
                borderColor.copy(alpha = 0.35f)
            )
        )
    } else if (withAmbientGlow) {
        ChronicleColors.GlassActiveRimBrush
    } else {
        ChronicleColors.GlassRimBrush
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else Modifier
            )
    ) {
        // Specular liquid glass top-edge reflection sheen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            ChronicleColors.SoftWhite.copy(alpha = 0.28f),
                            ChronicleColors.DustyRose.copy(alpha = 0.24f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun ChronicleDivider(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.8.dp)
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ChronicleColors.DustyRose.copy(alpha = 0.36f),
                        ChronicleColors.SoftWhite.copy(alpha = 0.18f),
                        ChronicleColors.DustyRose.copy(alpha = 0.36f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
fun ChronicleBadge(
    text: String,
    accentColor: Color = ChronicleColors.DustyRose,
    backgroundColor: Color = ChronicleColors.DarkPlum.copy(alpha = 0.68f),
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(ChronicleShapes.Pill)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        backgroundColor,
                        ChronicleColors.ObsidianElevated.copy(alpha = 0.78f)
                    )
                )
            )
            .border(0.8.dp, accentColor.copy(alpha = 0.42f), ChronicleShapes.Pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ChroniclePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val bgBrush = if (enabled) {
        ChronicleColors.GlassButtonBrush
    } else {
        Brush.linearGradient(
            listOf(
                ChronicleColors.DarkPlum.copy(alpha = 0.45f),
                ChronicleColors.Obsidian.copy(alpha = 0.6f)
            )
        )
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(ChronicleShapes.Pill)
            .background(bgBrush)
            .border(
                width = 1.dp,
                brush = if (enabled) ChronicleColors.GlassActiveRimBrush else Brush.linearGradient(
                    listOf(ChronicleColors.HairlineBorder, Color.Transparent)
                ),
                shape = ChronicleShapes.Pill
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) ChronicleColors.SoftWhite else ChronicleColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) ChronicleColors.SoftWhite else ChronicleColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ChronicleSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(ChronicleShapes.Pill)
            .background(ChronicleColors.GlassCardBrush)
            .border(1.dp, ChronicleColors.GlassRimBrush, ChronicleShapes.Pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (enabled) ChronicleColors.DustyRose else ChronicleColors.TextMuted
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) ChronicleColors.SoftWhite else ChronicleColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ChronicleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ChronicleColors.TextSecondary,
                modifier = Modifier.padding(bottom = 6.dp, start = 4.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                if (placeholder.isNotBlank()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChronicleColors.TextMuted
                    )
                }
            },
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            trailingIcon = trailingIcon,
            shape = ChronicleShapes.Input,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ChronicleColors.SoftWhite),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ChronicleColors.DarkPlum.copy(alpha = 0.42f),
                unfocusedContainerColor = ChronicleColors.ObsidianElevated.copy(alpha = 0.72f),
                focusedBorderColor = ChronicleColors.DustyRose.copy(alpha = 0.75f),
                unfocusedBorderColor = ChronicleColors.HairlineBorder,
                cursorColor = ChronicleColors.DustyRose,
                focusedTextColor = ChronicleColors.SoftWhite,
                unfocusedTextColor = ChronicleColors.SoftWhite
            )
        )
    }
}

@Composable
fun ChronicleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgTop by animateColorAsState(
        targetValue = if (selected) ChronicleColors.MutedViolet.copy(alpha = 0.85f) else ChronicleColors.ObsidianElevated.copy(alpha = 0.72f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_bg_top"
    )
    val bgBottom by animateColorAsState(
        targetValue = if (selected) ChronicleColors.DarkPlum.copy(alpha = 0.90f) else ChronicleColors.Obsidian.copy(alpha = 0.78f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_bg_bottom"
    )
    val border by animateColorAsState(
        targetValue = if (selected) ChronicleColors.DustyRose.copy(alpha = 0.78f) else ChronicleColors.HairlineBorder,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chip_border"
    )
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(ChronicleShapes.Pill)
            .background(Brush.linearGradient(listOf(bgTop, bgBottom)))
            .border(1.dp, border, ChronicleShapes.Pill)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ChronicleColors.SoftWhite else ChronicleColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CharacterAvatar(
    avatarUri: String?,
    characterName: String,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initial = characterName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "I"

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        ChronicleColors.MutedViolet.copy(alpha = 0.65f),
                        ChronicleColors.DarkPlum,
                        ChronicleColors.ObsidianElevated
                    )
                )
            )
            .border(1.2.dp, ChronicleColors.GlassActiveRimBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(avatarUri)
                    .crossfade(true)
                    .build(),
                contentDescription = characterName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (size >= 48.dp) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplaySerifFont),
                        color = ChronicleColors.DustyRose
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = characterName,
                        tint = ChronicleColors.DustyRose,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
