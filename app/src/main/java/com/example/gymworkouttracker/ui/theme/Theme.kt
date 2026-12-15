package com.example.gymworkouttracker.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF75B4FF),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF002F60),
    primaryContainer = androidx.compose.ui.graphics.Color(0xFF153453),
    background = androidx.compose.ui.graphics.Color(0xFF101214),
    surface = androidx.compose.ui.graphics.Color(0xFF191C20),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF242930),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFF153453),
    outlineVariant = androidx.compose.ui.graphics.Color(0xFF343A43)
)

private val LightColorScheme = lightColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFF1876D2),
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = androidx.compose.ui.graphics.Color(0xFFE7F1FF),
    background = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
    surface = androidx.compose.ui.graphics.Color.White,
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFFEDF1F6),
    secondaryContainer = androidx.compose.ui.graphics.Color(0xFFE7F1FF),
    onSurface = androidx.compose.ui.graphics.Color(0xFF172331),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF657184),
    outlineVariant = androidx.compose.ui.graphics.Color(0xFFE0E5EC)
)

@Composable
fun GymWorkoutTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}