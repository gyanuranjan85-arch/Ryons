package com.example.game.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared crystal-specular Liquid Glass surface modifiers for RYONS UI.
 * Combines frosted translucent slate depth, diagonal glossy reflection sheen,
 * and a crisp refractive rim highlight for zero-clutter tactile elegance.
 */
object LiquidGlass {
    val SpecularRim = Brush.linearGradient(
        listOf(
            Color(0x78FFFFFF),
            Color(0x1EFFFFFF),
            Color(0x10A6E3FF),
            Color(0x45FFE2A3)
        )
    )

    val PanelFill = Brush.linearGradient(
        listOf(
            Color(0xB80E1726),
            Color(0x96142236),
            Color(0xB00A111D)
        )
    )

    val SubtleFill = Brush.linearGradient(
        listOf(
            Color(0x8E101A2B),
            Color(0x6E182840)
        )
    )

    val GoldGlassFill = Brush.linearGradient(
        listOf(
            Color(0xF0F2CE7E),
            Color(0xE0D4A24E)
        )
    )

    val CyanGlassRim = Brush.linearGradient(
        listOf(
            Color(0xCC6CE8FF),
            Color(0x38FFFFFF),
            Color(0x8838B6FF)
        )
    )

    fun Modifier.glassPanel(shape: Shape, borderWidth: Dp = 1.dp): Modifier = this
        .clip(shape)
        .background(PanelFill)
        .border(borderWidth, SpecularRim, shape)

    fun Modifier.glassPill(shape: Shape, rimBrush: Brush = SpecularRim): Modifier = this
        .clip(shape)
        .background(SubtleFill)
        .border(1.dp, rimBrush, shape)

    fun Modifier.glassAccentButton(shape: Shape): Modifier = this
        .clip(shape)
        .background(GoldGlassFill)
        .border(1.dp, Color(0x99FFFFFF), shape)
}
