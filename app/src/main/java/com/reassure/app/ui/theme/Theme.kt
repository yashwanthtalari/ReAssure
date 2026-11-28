package com.reassure.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Product colours. Violet drives actions; green is reserved for success states. */
object AppColors {
    val Background = Color(0xFF0B0B0F)
    val Surface = Color(0xFF111117)
    val SurfaceVariant = Color(0xFF191921)
    val Primary = Color(0xFF8B5CF6)
    val PrimaryBright = Color(0xFFA78BFA)
    val PrimaryContainer = Color(0xFF2E1F5A)
    val OnPrimaryContainer = Color(0xFFEDE9FE)
    val Success = Color(0xFF34D399)
    val SuccessContainer = Color(0xFF0F3B2C)
    val OnSuccessContainer = Color(0xFFB7F7DB)
    val TextPrimary = Color(0xFFF7F7FA)
    val TextSecondary = Color(0xFFB4B4C0)
    val Outline = Color(0xFF3A3A46)
    val OutlineVariant = Color(0xFF262630)
    val Error = Color(0xFFFF6B6B)
    val OnError = Color(0xFF2A0707)
}

private val AssuredColors = darkColorScheme(
    primary = AppColors.Primary,
    onPrimary = Color.White,
    primaryContainer = AppColors.PrimaryContainer,
    onPrimaryContainer = AppColors.OnPrimaryContainer,
    secondary = AppColors.PrimaryBright,
    onSecondary = AppColors.Background,
    secondaryContainer = AppColors.PrimaryContainer,
    onSecondaryContainer = AppColors.OnPrimaryContainer,
    tertiary = AppColors.Success,
    onTertiary = AppColors.Background,
    tertiaryContainer = AppColors.SuccessContainer,
    onTertiaryContainer = AppColors.OnSuccessContainer,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceVariant,
    onSurfaceVariant = AppColors.TextSecondary,
    surfaceTint = AppColors.Primary,
    outline = AppColors.Outline,
    outlineVariant = AppColors.OutlineVariant,
    error = AppColors.Error,
    onError = AppColors.OnError,
    errorContainer = Color(0xFF4A1414),
    onErrorContainer = Color(0xFFFFD5D5),
    inverseSurface = Color(0xFFEDE9FE),
    inverseOnSurface = Color(0xFF15131A),
    inversePrimary = AppColors.PrimaryBright,
    scrim = Color(0xFF050509)
)

private val AssuredTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.SemiBold, letterSpacing = (-2).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(lineHeight = 24.sp),
    bodyMedium = TextStyle(lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold)
)

/** Assured Focus's single fixed theme: deep charcoal, violet actions and readable white text. */
@Composable
fun AssuredFocusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AssuredColors, typography = AssuredTypography, content = content)
}
