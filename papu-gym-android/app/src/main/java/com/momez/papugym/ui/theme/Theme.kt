package com.momez.papugym.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PapuDarkColorScheme = darkColorScheme(
    primary = PapuGreen,
    onPrimary = Color.Black,
    primaryContainer = PapuGreenDark,
    onPrimaryContainer = PapuGreen,
    secondary = PapuBlue,
    onSecondary = Color.White,
    tertiary = PapuAmber,
    onTertiary = Color.Black,
    background = PapuBg,
    onBackground = PapuTextPrimary,
    surface = PapuSurface,
    onSurface = PapuTextPrimary,
    surfaceVariant = PapuCard,
    onSurfaceVariant = PapuTextSecondary,
    outline = PapuOutline,
    error = PapuRed,
    onError = Color.White
)

@Composable
fun PapuGymTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PapuDarkColorScheme,
        typography = Typography,
        content = content
    )
}
