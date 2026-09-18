package com.mkonieczki.valerionremote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val CinemaColorScheme = darkColorScheme(
    primary = LampOrange,
    onPrimary = OnLampOrange,
    primaryContainer = EmberContainer,
    onPrimaryContainer = OnEmberContainer,
    secondary = Apricot,
    onSecondary = OnApricot,
    secondaryContainer = ApricotContainer,
    onSecondaryContainer = OnApricotContainer,
    tertiary = Apricot,
    onTertiary = OnApricot,
    tertiaryContainer = ApricotContainer,
    onTertiaryContainer = OnApricotContainer,
    background = Ink,
    onBackground = OnInk,
    surface = Ink,
    onSurface = OnInk,
    surfaceVariant = InkVariant,
    onSurfaceVariant = OnInkVariant,
    surfaceTint = LampOrange,
    surfaceBright = InkContainerHighest,
    surfaceDim = Ink,
    surfaceContainerLowest = InkContainerLowest,
    surfaceContainerLow = InkContainerLow,
    surfaceContainer = InkContainer,
    surfaceContainerHigh = InkContainerHigh,
    surfaceContainerHighest = InkContainerHighest,
    outline = InkOutline,
    outlineVariant = InkOutlineVariant,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
)

// Always dark with a fixed palette: the wallpaper-derived dynamic colors this replaced made
// the app look generic, and a remote used in a darkened room shouldn't flash a light theme.
@Composable
fun ValerionRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CinemaColorScheme,
        typography = Typography,
        content = content
    )
}
