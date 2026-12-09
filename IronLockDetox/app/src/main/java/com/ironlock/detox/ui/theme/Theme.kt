package com.ironlock.detox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val IronDarkScheme = darkColorScheme(
    primary = Color(0xFFFF5A5F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF4A181B),
    onPrimaryContainer = Color(0xFFFFDAD9),
    secondary = Color(0xFF4CD964),
    onSecondary = Color(0xFF002109),
    background = Color(0xFF0D0F14),
    onBackground = Color(0xFFF0F2F7),
    surface = Color(0xFF161A22),
    onSurface = Color(0xFFF0F2F7),
    surfaceVariant = Color(0xFF1F2530),
    onSurfaceVariant = Color(0xFFA7B0C0),
    outline = Color(0xFF2E3646),
    error = Color(0xFFFF6B6B)
)

@Composable
fun IronLockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = IronDarkScheme,
        content = content
    )
}
