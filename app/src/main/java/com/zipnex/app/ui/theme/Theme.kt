package com.zipnex.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF4CC9F0),
    secondary = Color(0xFF80ED99),
    tertiary = Color(0xFFFFB703),
    background = Color(0xFF101418),
    surface = Color(0xFF171C21),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF087EA4),
    secondary = Color(0xFF16874A),
    tertiary = Color(0xFFB87900),
    background = Color(0xFFF5F7F9),
    surface = Color(0xFFFFFFFF),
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
