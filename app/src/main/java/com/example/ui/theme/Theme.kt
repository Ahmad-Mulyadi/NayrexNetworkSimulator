package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NayrexGameColorScheme = darkColorScheme(
    primary = NayrexCyanBright,
    onPrimary = NayrexOnAccent,
    primaryContainer = NayrexSlateChrome,
    onPrimaryContainer = NayrexTextPrimary,
    secondary = NayrexEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = NayrexBlue,
    onTertiary = Color.White,
    background = NayrexObsidian,
    onBackground = NayrexTextPrimary,
    surface = NayrexSlateChrome,
    onSurface = NayrexTextPrimary,
    surfaceVariant = NayrexNavyElevated,
    onSurfaceVariant = NayrexTextSecondary,
    outline = NayrexPanelBorder,
    error = NayrexCrimson,
    onError = Color.White
)

@Composable
fun NayrexNetworkTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NayrexGameColorScheme,
        typography = Typography,
        content = content
    )
}
