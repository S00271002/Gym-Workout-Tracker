package com.example.gymworkouttracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF75B4FF),
    onPrimary = Color(0xFF002F60),
    primaryContainer = Color(0xFF153453),
    background = Color(0xFF101214),
    surface = Color(0xFF191C20),
    surfaceVariant = Color(0xFF242930),
    secondaryContainer = Color(0xFF153453),
    outlineVariant = Color(0xFF343A43)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1876D2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7F1FF),
    background = Color(0xFFF5F7FA),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF1F6),
    secondaryContainer = Color(0xFFE7F1FF),
    onSurface = Color(0xFF172331),
    onSurfaceVariant = Color(0xFF657184),
    outlineVariant = Color(0xFFE0E5EC)
)

@Composable
fun GymWorkoutTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
