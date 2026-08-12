package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = CypherPrimary,
    onPrimary = CypherOnPrimary,
    secondary = CypherSecondary,
    tertiary = CypherTertiary,
    background = CypherBackground,
    surface = CypherSurface,
    surfaceVariant = CypherSurfaceVariant,
    error = CypherError,
    onBackground = CypherOnBackground,
    onSurface = CypherOnSurface,
    onSurfaceVariant = CypherOnSurfaceVariant
)

private val LightColorScheme = lightColorScheme(
    primary = CypherPrimary,
    onPrimary = CypherOnPrimary,
    secondary = CypherSecondary,
    tertiary = CypherTertiary,
    background = CypherBackground,
    surface = CypherSurface,
    surfaceVariant = CypherSurfaceVariant,
    error = CypherError,
    onBackground = CypherOnBackground,
    onSurface = CypherOnSurface,
    onSurfaceVariant = CypherOnSurfaceVariant
)

@Composable
fun CypherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else DarkColorScheme, // Enforce crisp dark security theme
        typography = Typography,
        content = content
    )
}

