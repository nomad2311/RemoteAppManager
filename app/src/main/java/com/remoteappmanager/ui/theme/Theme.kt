package com.remoteappmanager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBCECE0),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF4B635D),
    onSecondary = Color.White,
    error = Color(0xFFB3261E),
    background = Color(0xFFF6F8F7),
    surface = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6CD6BE),
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF005144),
    onPrimaryContainer = Color(0xFFBCECE0),
    secondary = Color(0xFFB2CCC4),
    background = Color(0xFF101514),
    surface = Color(0xFF171E1C)
)

@Composable
fun RemoteAppManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
