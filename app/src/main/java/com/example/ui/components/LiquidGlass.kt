package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tactile spring bounce feedback applied to buttons, pills, icon buttons, and glass cards.
 * Keeps motion snappy, silky-smooth (60fps), and non-intrusive.
 */
fun Modifier.pressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pressBounceScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Lightweight, zero-lag ambient radial backdrop that gives translucent Liquid Glass
 * surfaces authentic depth and light refraction across Dark and Light themes.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = colorScheme.background.luminance() < 0.5f
    val baseBg = colorScheme.background
    val orbPrimary = if (isDark) colorScheme.primary.copy(alpha = 0.14f) else colorScheme.primary.copy(alpha = 0.08f)
    val orbSecondary = if (isDark) Color(0xFF9FB8FF).copy(alpha = 0.09f) else Color(0xFF90B4FF).copy(alpha = 0.14f)
    val orbPearl = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .background(baseBg)
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (isDark) Color(0xFF0E1015) else Color(0xFFF6F7FB),
                            baseBg,
                            if (isDark) Color(0xFF090A0D) else Color(0xFFEDEFF5)
                        )
                    )
                )
                // Top-start cool optical orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbPrimary, Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.10f),
                        radius = w * 0.78f
                    ),
                    radius = w * 0.78f,
                    center = Offset(w * 0.15f, h * 0.10f)
                )
                // Mid-end subtle pearl glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbSecondary, Color.Transparent),
                        center = Offset(w * 0.90f, h * 0.36f),
                        radius = w * 0.70f
                    ),
                    radius = w * 0.70f,
                    center = Offset(w * 0.90f, h * 0.36f)
                )
                // Bottom-center soft glass reflection
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(orbPearl, Color.Transparent),
                        center = Offset(w * 0.45f, h * 0.90f),
                        radius = w * 0.85f
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.45f, h * 0.90f)
                )
            },
    ) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            content()
        }
    }
}

/**
 * Applies a layered Liquid Glass look (translucent sheen gradient + specular diagonal rim border)
 * while maintaining high text legibility in both Dark and Light modes.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    tintOverride: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f

    val topColor: Color
    val bottomColor: Color
    if (tintOverride != null) {
        topColor = tintOverride.copy(alpha = if (isDark) 0.96f else 0.98f)
        bottomColor = tintOverride.copy(alpha = if (isDark) 0.88f else 0.92f)
    } else if (isDark) {
        topColor = if (elevated) Color(0xFF282B36).copy(alpha = 0.74f) else Color(0xFF1D1F27).copy(alpha = 0.66f)
        bottomColor = if (elevated) Color(0xFF161820).copy(alpha = 0.72f) else Color(0xFF121318).copy(alpha = 0.62f)
    } else {
        topColor = if (elevated) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.76f)
        bottomColor = if (elevated) Color(0xFFF0F2F8).copy(alpha = 0.82f) else Color(0xFFF3F4F9).copy(alpha = 0.68f)
    }

    val rimBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (elevated) 0.30f else 0.22f),
                Color.White.copy(alpha = 0.07f),
                Color.White.copy(alpha = 0.14f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                Color.Black.copy(alpha = 0.07f),
                Color.White.copy(alpha = 0.78f)
            )
        )
    }

    return this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(colors = listOf(topColor, bottomColor)),
            shape = shape
        )
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Reusable rounded Liquid Glass card with optional tactile spring press animation.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val interactiveMod = if (onClick != null) {
        modifier
            .pressBounce(interactionSource, pressedScale = 0.97f)
            .liquidGlass(shape = shape, elevated = elevated)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
    } else {
        modifier.liquidGlass(shape = shape, elevated = elevated)
    }

    Column(modifier = interactiveMod) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

/**
 * Circular Liquid Glass icon button with guaranteed 48.dp minimum touch target
 * and spring press animation.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    elevated: Boolean = false,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedContentColor = if (tintOverride != null) {
        if (tintOverride.luminance() > 0.5f) Color(0xFF0A0A0C) else Color(0xFFFFFFFF)
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .size(48.dp)
            .pressBounce(interactionSource, pressedScale = 0.90f)
            .liquidGlass(shape = CircleShape, elevated = elevated, tintOverride = tintOverride)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides resolvedContentColor) {
            content()
        }
    }
}
