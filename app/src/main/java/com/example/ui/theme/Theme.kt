package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HighContrastColorScheme = lightColorScheme(
    primary = Color(0xFF1F2937),       // Sleek slate charcoal primary
    onPrimary = Color.White,
    secondary = Color(0xFF4B5563),     // Mid-gray secondary
    onSecondary = Color.White,
    tertiary = Color(0xFF9CA3AF),      // Soft gray components
    onTertiary = Color.Black,
    background = Color(0xFF0C0E14),    // Crisp space dark background
    onBackground = Color.White,        // High-contrast clean white text
    surface = Color(0xFF11131C),       // Clear deep dark surface fields
    onSurface = Color.White,
    surfaceVariant = Color(0xFF191C29),
    onSurfaceVariant = Color.White
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = HighContrastColorScheme,
        typography = Typography,
        content = content
    )
}
