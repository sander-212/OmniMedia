package dev.sander212.omnimedia.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = Color(0xFF23252C),
    onPrimary = TextWhite,
    onBackground = TextWhite,
    onSurface = TextWhite,
    onSurfaceVariant = SecondaryGrayDark,
    secondary = SecondaryGrayDark,
    outline = Color(0xFF3A3D47),
    outlineVariant = Color(0xFF2B2D35)
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryAccent,
    background = BackgroundLight,
    surface = SurfaceLight,
    surfaceVariant = Color(0xFFF1F3F6),
    onPrimary = Color.White,
    onBackground = TextBlack,
    onSurface = TextBlack,
    onSurfaceVariant = SecondaryGrayLight,
    secondary = SecondaryGrayLight,
    outline = Color(0xFFD5DAE2),
    outlineVariant = Color(0xFFE6E9EF)
)

@Composable
fun OmniMediaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    val currentDensity = LocalDensity.current
    val clampedFontScale = currentDensity.fontScale.coerceIn(0.85f, 1.3f)
    val boundedDensity = remember(currentDensity.density, clampedFontScale) {
        Density(density = currentDensity.density, fontScale = clampedFontScale)
    }

    CompositionLocalProvider(LocalDensity provides boundedDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}