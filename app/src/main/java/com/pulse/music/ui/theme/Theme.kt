package com.pulse.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PulseDarkColorScheme = darkColorScheme(
    primary = PulseAccent,
    onPrimary = PulseAccentInk,
    primaryContainer = Color(0xFF144B27),
    onPrimaryContainer = PulseTextPrimary,
    secondary = PulseAccentSoft,
    onSecondary = PulseAccentInk,
    background = PulseBackground,
    onBackground = PulseTextPrimary,
    surface = PulseSurface,
    onSurface = PulseTextPrimary,
    surfaceVariant = PulseSurfaceElevated,
    onSurfaceVariant = PulseTextSecondary,
    surfaceContainer = PulseSurface,
    surfaceContainerHigh = PulseSurfaceElevated,
    surfaceContainerHighest = PulseSurfaceHigh,
    outline = PulseOutline,
    error = PulseError,
    onError = Color.White,
)

@Composable
fun PulseTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PulseDarkColorScheme,
        typography = PulseTypography,
        content = content,
    )
}
