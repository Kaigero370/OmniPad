package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = CobaltInk,
    onPrimary = PaperCard,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = CoralVermilion,
    onSecondary = PaperCard,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = OnCoralContainer,
    tertiary = EmeraldInk,
    onTertiary = PaperCard,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    background = PaperCream,
    onBackground = InkNavy,
    surface = PaperCard,
    onSurface = InkNavy,
    surfaceVariant = PaperSand,
    onSurfaceVariant = InkSlate,
    outline = PaperOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyInk,
    onPrimary = DarkCanvas,
    primaryContainer = SkyContainer,
    onPrimaryContainer = ChalkText,
    secondary = WarmCoralDark,
    onSecondary = DarkCanvas,
    secondaryContainer = WarmCoralContainerDark,
    onSecondaryContainer = ChalkText,
    tertiary = MintInkDark,
    onTertiary = DarkCanvas,
    tertiaryContainer = MintContainerDark,
    onTertiaryContainer = ChalkText,
    background = DarkCanvas,
    onBackground = ChalkText,
    surface = DarkCard,
    onSurface = ChalkText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = ChalkMuted,
    outline = DarkOutline
)

@Composable
fun InkfolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
