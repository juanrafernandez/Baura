package com.jrlabs.baura.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Light color scheme for Material3
 * Maps our AppColors to Material3 color scheme
 */
private val LightColorScheme = lightColorScheme(
    primary = AppColors.brandPrimary,
    onPrimary = AppColors.textInverse,
    primaryContainer = AppColors.brandAccent,
    onPrimaryContainer = AppColors.textOnAccent,

    secondary = AppColors.brandAccent,
    onSecondary = AppColors.textOnAccent,
    secondaryContainer = AppColors.brandAccentLight,
    onSecondaryContainer = AppColors.textPrimary,

    tertiary = AppColors.interactiveSecondary,
    onTertiary = AppColors.textInverse,

    background = AppColors.backgroundPrimary,
    onBackground = AppColors.textPrimary,

    surface = AppColors.surfaceCard,
    onSurface = AppColors.textPrimary,
    surfaceVariant = AppColors.backgroundSecondary,
    onSurfaceVariant = AppColors.textSecondary,

    outline = AppColors.borderPrimary,
    outlineVariant = AppColors.borderSecondary,

    error = AppColors.feedbackError,
    onError = AppColors.textInverse,
    errorContainer = AppColors.feedbackErrorBackground,
    onErrorContainer = AppColors.feedbackError,

    inverseSurface = AppColors.brandPrimary,
    inverseOnSurface = AppColors.textInverse,
    inversePrimary = AppColors.brandAccent,

    scrim = AppColors.surfaceOverlay
)

/**
 * Dark color scheme for Material3
 * For future dark mode implementation
 */
private val DarkColorScheme = darkColorScheme(
    primary = AppColorsDark.brandAccent,
    onPrimary = Color.Black,
    primaryContainer = AppColors.brandPrimary,
    onPrimaryContainer = AppColorsDark.brandAccent,

    secondary = AppColorsDark.brandAccent,
    onSecondary = Color.Black,

    background = AppColorsDark.backgroundPrimary,
    onBackground = AppColorsDark.textPrimary,

    surface = AppColorsDark.surfaceCard,
    onSurface = AppColorsDark.textPrimary,
    surfaceVariant = AppColorsDark.backgroundSecondary,
    onSurfaceVariant = AppColorsDark.textSecondary,

    outline = AppColorsDark.borderPrimary,
    outlineVariant = AppColorsDark.borderSecondary,

    error = AppColors.feedbackError,
    onError = AppColors.textInverse
)

/**
 * Baura Theme Composable
 * Equivalent to SwiftUI's app-level theme configuration
 *
 * @param darkTheme Whether to use dark theme (currently defaults to false like iOS)
 * @param content The content to be themed
 */
@Composable
fun BauraTheme(
    darkTheme: Boolean = false, // Force light theme to match iOS behavior
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BauraTypography,
        content = content
    )
}
