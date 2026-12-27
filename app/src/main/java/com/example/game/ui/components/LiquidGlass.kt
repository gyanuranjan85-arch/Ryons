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
 * Shared surfaces for the in-game HUD and menus: flat, nearly solid panels with a thin edge,
 * so they read as game interface rather than glass web cards.
 */
object LiquidGlass {
    val SpecularRim = Brush.linearGradient(listOf(Color(0x30FFFFFF), Color(0x30FFFFFF)))
    val PanelFill = Brush.linearGradient(listOf(Color(0xF0111418), Color(0xF0111418)))
    val SubtleFill = Brush.linearGradient(listOf(Color(0xCC171B21), Color(0xCC171B21)))
    val GoldGlassFill = Brush.linearGradient(listOf(Color(0xFFE2B04A), Color(0xFFE2B04A)))
    val CyanGlassRim = Brush.linearGradient(listOf(Color(0xFF4FB0C6), Color(0xFF4FB0C6)))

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
        .border(1.dp, Color(0x55000000), shape)
}
