package com.example.phoneautomations.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColors = darkColorScheme(
    primary = Color(0xFFEB0028),
    onPrimary = Color.White,
    background = Color(0xFF0B0B0D),
    onBackground = Color(0xFFF2F2F4),
    surface = Color(0xFF141418),
    onSurface = Color(0xFFF2F2F4),
    surfaceVariant = Color(0xFF23232A),
    onSurfaceVariant = Color(0xFF8A8A93),
    outline = Color(0x14FFFFFF),
)

@Composable
fun PhoneAutomationsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColors,
        content = content,
    )
}
