package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val HtzkDarkColorScheme = darkColorScheme(
    primary = HtzkCyan,
    onPrimary = HtzkOnCyan,
    primaryContainer = HtzkCyanContainer,
    onPrimaryContainer = HtzkCyan,
    secondary = HtzkCoral,
    onSecondary = HtzkOnCoral,
    secondaryContainer = HtzkCoralContainer,
    onSecondaryContainer = HtzkCoral,
    tertiary = HtzkMint,
    onTertiary = HtzkOnCyan,
    background = HtzkObsidian,
    onBackground = HtzkInk,
    surface = HtzkSurface,
    onSurface = HtzkInk,
    surfaceVariant = HtzkSurfaceHigh,
    onSurfaceVariant = HtzkInkMuted,
    surfaceContainerLowest = HtzkObsidian,
    surfaceContainerLow = HtzkSurface,
    surfaceContainer = HtzkSurfaceHigh,
    surfaceContainerHigh = HtzkSurfaceHighest,
    surfaceContainerHighest = HtzkOutline,
    outline = HtzkOutline,
    outlineVariant = HtzkOutlineVariant,
    error = HtzkError,
    onError = HtzkObsidian,
    errorContainer = HtzkErrorContainer,
    onErrorContainer = HtzkError
)

private val HtzkLightColorScheme = lightColorScheme(
    primary = HtzkLightCyan,
    onPrimary = Color.White,
    primaryContainer = HtzkLightCyanContainer,
    onPrimaryContainer = HtzkLightCyan,
    secondary = HtzkCoral,
    onSecondary = Color.White,
    secondaryContainer = HtzkLightCoralContainer,
    onSecondaryContainer = HtzkCoral,
    tertiary = HtzkLightMint,
    onTertiary = Color.White,
    background = HtzkLightBg,
    onBackground = HtzkLightInk,
    surface = HtzkLightSurface,
    onSurface = HtzkLightInk,
    surfaceVariant = HtzkLightSurfaceHigh,
    onSurfaceVariant = HtzkLightInkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = HtzkLightSurfaceLow,
    surfaceContainer = HtzkLightSurfaceHigh,
    surfaceContainerHigh = HtzkLightSurfaceHighest,
    surfaceContainerHighest = HtzkLightOutline,
    outline = HtzkLightOutline,
    outlineVariant = HtzkLightOutlineVariant,
    error = HtzkLightError,
    onError = Color.White,
    errorContainer = HtzkLightErrorContainer,
    onErrorContainer = HtzkLightError
)

val HtzkShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HtzkTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) HtzkDarkColorScheme else HtzkLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = HtzkShapes,
        content = content
    )
}
