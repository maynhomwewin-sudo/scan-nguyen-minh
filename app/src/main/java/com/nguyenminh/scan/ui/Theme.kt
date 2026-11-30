package com.nguyenminh.scan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F4C81),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FA),
    onPrimaryContainer = Color(0xFF072642),
    secondary = Color(0xFF2B6CB0),
    background = Color(0xFFF6F8FB),
    surface = Color.White,
    onSurface = Color(0xFF1A202C),
    surfaceVariant = Color(0xFFEAF0F6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CB3F0),
    onPrimary = Color(0xFF072642),
    primaryContainer = Color(0xFF1A3A5C),
    onPrimaryContainer = Color(0xFFD6E6FA),
    secondary = Color(0xFF63B3ED),
    background = Color(0xFF101418),
    surface = Color(0xFF181E24),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF242D36)
)

@Composable
fun NguyenMinhScanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
