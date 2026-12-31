package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.model.AccentTheme

@Composable
fun Sonic31ProTheme(
    accentTheme: AccentTheme = AccentTheme.NEON_CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentTheme.primaryColor,
        onPrimary = Color(0xFF06080D),
        primaryContainer = accentTheme.primaryColor.copy(alpha = 0.18f),
        onPrimaryContainer = accentTheme.primaryColor,
        secondary = accentTheme.secondaryColor,
        onSecondary = Color(0xFF06080D),
        secondaryContainer = accentTheme.secondaryColor.copy(alpha = 0.16f),
        onSecondaryContainer = accentTheme.secondaryColor,
        tertiary = Color(0xFFA855F7),
        background = ObsidianBg,
        onBackground = StudioTextPrimary,
        surface = ObsidianSurface,
        onSurface = StudioTextPrimary,
        surfaceVariant = ObsidianCard,
        onSurfaceVariant = StudioTextSecondary,
        surfaceContainer = ObsidianCard,
        surfaceContainerHigh = ObsidianCardElevated,
        outline = StudioBorderSubtle,
        error = StudioDanger,
        onError = Color.White
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonicTypography,
        content = content
    )
}
