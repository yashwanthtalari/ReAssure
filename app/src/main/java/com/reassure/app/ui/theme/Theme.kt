package com.reassure.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E3A5F),
    secondary = Color(0xFF4A90D9),
    tertiary = Color(0xFF03DAC5)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF4A90D9),
    secondary = Color(0xFF1E3A5F),
    tertiary = Color(0xFF03DAC5)
)

@Composable
fun ReassureTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}