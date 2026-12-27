package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RyonsColorScheme = darkColorScheme(
    primary = RyonsGold,
    onPrimary = RyonsObsidian,
    primaryContainer = RyonsGoldMuted,
    onPrimaryContainer = RyonsIvory,
    secondary = RyonsTeal,
    onSecondary = RyonsObsidian,
    secondaryContainer = RyonsSlateElevated,
    onSecondaryContainer = RyonsIvory,
    tertiary = RyonsEmerald,
    background = RyonsObsidian,
    onBackground = RyonsIvory,
    surface = RyonsSlate,
    onSurface = RyonsIvory,
    surfaceVariant = RyonsSlateElevated,
    onSurfaceVariant = RyonsMist,
    outline = RyonsSlateBorder,
    error = RyonsCoral,
    onError = RyonsIvory
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RyonsColorScheme,
        typography = Typography,
        content = content
    )
}
