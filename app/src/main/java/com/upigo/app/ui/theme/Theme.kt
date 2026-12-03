package com.upigo.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.upigo.app.domain.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = GuindaPrimary,
    onPrimary = OnGuindaPrimary,
    primaryContainer = GuindaPrimaryContainer,
    onPrimaryContainer = OnGuindaPrimaryContainer,
    secondary = GuindaSecondary,
    onSecondary = OnGuindaSecondary,
    secondaryContainer = GuindaSecondaryContainer,
    onSecondaryContainer = OnGuindaSecondaryContainer,
    tertiary = AcademicTertiary,
    onTertiary = OnAcademicTertiary,
    tertiaryContainer = AcademicTertiaryContainer,
    onTertiaryContainer = OnAcademicTertiaryContainer,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnBackgroundLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = GuindaPrimaryDark,
    onPrimary = OnGuindaPrimaryDark,
    primaryContainer = GuindaPrimaryContainerDark,
    onPrimaryContainer = OnGuindaPrimaryContainerDark,
    secondary = GuindaSecondaryDark,
    onSecondary = OnGuindaSecondaryDark,
    secondaryContainer = GuindaSecondaryContainerDark,
    onSecondaryContainer = OnGuindaSecondaryContainerDark,
    tertiary = AcademicTertiaryDark,
    onTertiary = OnAcademicTertiaryDark,
    tertiaryContainer = AcademicTertiaryContainerDark,
    onTertiaryContainer = OnAcademicTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnBackgroundDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val LocalUpigoSemanticColors = staticCompositionLocalOf { LightUpigoSemanticColors }

val MaterialTheme.semanticColors: UpigoSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalUpigoSemanticColors.current

@Composable
fun UpigoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkUpigoSemanticColors else LightUpigoSemanticColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalUpigoSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UpigoTypography,
            shapes = UpigoShapes,
            content = content
        )
    }
}
