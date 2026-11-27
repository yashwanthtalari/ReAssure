package com.reassure.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val White = Color(0xFFFFFFFF)
private val NearBlack = Color(0xFF0A0A0A)
private val Green = Color(0xFF2E7D32)
private val GreenBright = Color(0xFF4ADE80)
private val GreenSoft = Color(0xFF86EFAC)
private val GreenDeep = Color(0xFF1B5E20)

/**
 * Reassure's single, fixed theme: near-black backgrounds, green controls and
 * white text everywhere. There is no light variant by design.
 */
private val ReassureColors = darkColorScheme(
    primary = Green,
    onPrimary = White,
    primaryContainer = GreenDeep,
    onPrimaryContainer = White,
    secondary = GreenBright,
    onSecondary = NearBlack,
    secondaryContainer = Green,
    onSecondaryContainer = White,
    tertiary = GreenSoft,
    onTertiary = NearBlack,
    tertiaryContainer = GreenDeep,
    onTertiaryContainer = White,
    background = NearBlack,
    onBackground = White,
    surface = Color(0xFF101010),
    onSurface = White,
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = White,
    surfaceTint = Green,
    outline = Color(0xFF3A3A3A),
    outlineVariant = Color(0xFF2A2A2A),
    error = Color(0xFFB3261E),
    onError = White,
    errorContainer = Color(0xFF8B0000),
    onErrorContainer = White,
    inverseSurface = White,
    inverseOnSurface = NearBlack,
    inversePrimary = Color(0xFF81C784),
    scrim = Color(0xFF000000)
)

@Composable
fun ReassureTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ReassureColors, content = content)
}