package com.mkonieczki.valerionremote.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

// The active theme's palette. Static: the theme changes rarely (a tap in Settings), and when it
// does everything has to redraw anyway.
val LocalPalette = staticCompositionLocalOf { AppTheme.Default.palette }

// The theme itself, for things that depend on which one it is rather than on its colors (the projector artwork).
val LocalAppTheme = staticCompositionLocalOf { AppTheme.Default }

/** The active theme's colors: `VMote.colors.accent`, `VMote.colors.keyTop`, … */
object VMote {
    val colors: VMotePalette
        @Composable @ReadOnlyComposable get() = LocalPalette.current
}

fun colorSchemeFor(p: VMotePalette): ColorScheme = darkColorScheme(
    primary = p.accent,
    onPrimary = p.onAccent,
    primaryContainer = p.accentContainer,
    onPrimaryContainer = p.onAccentContainer,
    secondary = p.secondary,
    onSecondary = p.onSecondary,
    secondaryContainer = p.secondaryContainer,
    onSecondaryContainer = p.onSecondaryContainer,
    tertiary = p.secondary,
    onTertiary = p.onSecondary,
    tertiaryContainer = p.secondaryContainer,
    onTertiaryContainer = p.onSecondaryContainer,
    background = p.background,
    onBackground = p.onBackground,
    surface = p.background,
    onSurface = p.onBackground,
    surfaceVariant = p.surfaceVariant,
    onSurfaceVariant = p.onSurfaceVariant,
    surfaceTint = p.accent,
    surfaceBright = p.containerHighest,
    surfaceDim = p.background,
    surfaceContainerLowest = p.containerLowest,
    surfaceContainerLow = p.containerLow,
    surfaceContainer = p.container,
    surfaceContainerHigh = p.containerHigh,
    surfaceContainerHighest = p.containerHighest,
    outline = p.outline,
    outlineVariant = p.outlineVariant,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
    // M3's default Snackbar reads these three (inverseSurface/inverseOnSurface for its container/
    // text, inversePrimary for its action label). darkColorScheme()'s own derived defaults are a
    // light, purple-tinted "inverse" of a dark theme — that's the Material default snackbar's
    // white bar with a purple action the reviewer flagged. Overriding them here, once, themes
    // every SnackbarHost in the app (there are two call sites) without touching either of them.
    inverseSurface = p.containerHighest,
    inverseOnSurface = p.onBackground,
    inversePrimary = p.accent,
)

// Always dark with a fixed palette per theme: the wallpaper-derived dynamic colors this replaced
// made the app look generic, and a remote used in a darkened room shouldn't flash a light theme.
@Composable
fun ValerionRemoteTheme(theme: AppTheme = AppTheme.Default, content: @Composable () -> Unit) {
    val colorScheme = remember(theme) { colorSchemeFor(theme.palette) }
    CompositionLocalProvider(LocalPalette provides theme.palette, LocalAppTheme provides theme) {
        MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
    }
}
