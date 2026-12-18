package com.zipnex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFB45CFF),
    onPrimary = Color(0xFF21003A),
    secondary = Color(0xFFD5B4FF),
    tertiary = Color(0xFF7C4DFF),
    background = Color(0xFF0D0A14),
    surface = Color(0xFF17121F),
    surfaceVariant = Color(0xFF251C30),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF7028B8),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF6333A3),
    tertiary = Color(0xFF8D4DE0),
    background = Color(0xFFF8F5FC),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0E9F7),
)

@Composable
fun ZipnexTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = Typography(),
        content = content
    )
}
