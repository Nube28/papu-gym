package com.momez.papugym.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PapuDarkColorScheme = darkColorScheme(
    primary = PapuSage,
    onPrimary = Color(0xFFF4F7F5),
    primaryContainer = PapuSageMuted,
    onPrimaryContainer = PapuSageLight,
    secondary = PapuSlateBlue,
    onSecondary = Color.White,
    tertiary = PapuOchre,
    onTertiary = Color(0xFF14110B),
    background = PapuBg,
    onBackground = PapuTextPrimary,
    surface = PapuSurface,
    onSurface = PapuTextPrimary,
    surfaceVariant = PapuCard,
    onSurfaceVariant = PapuTextSecondary,
    outline = PapuDivider,
    error = PapuCoral,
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
