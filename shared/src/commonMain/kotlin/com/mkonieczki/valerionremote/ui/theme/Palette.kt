package com.mkonieczki.valerionremote.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Every color a theme changes (docs/superpowers/specs/2026-10-06-themes-design.md). The error
// colors and the banner's warning variant are not here: they stay the same in every theme
// (Color.kt), so a problem always looks like a problem.
@Immutable
data class VMotePalette(
    // The projector-lamp accent (was LampOrange) and what's drawn on it.
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    // The softer secondary tone (was Apricot): readout values, notes.
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    // Tonal surface containers, lowest to highest, tinted toward the accent.
    val containerLowest: Color,
    val containerLow: Color,
    val container: Color,
    val containerHigh: Color,
    val containerHighest: Color,
    // The radial glow behind the hero projector on the Find screen.
    val glowCenter: Color,
    // Soft-touch rubber keys.
    val keyTop: Color,
    val keyBottom: Color,
    val keyOkTop: Color,
    val keyOkBottom: Color,
    val powerKeyTop: Color,
    val powerKeyBottom: Color,
    val dPadEdge: Color,
    // The near-black inset well that groups keys (RecessedPanel).
    val recessWell: Color,
    // The projector-off banner's normal (not warning) background.
    val bannerAmberTop: Color,
    val bannerAmberBottom: Color,
)

// Today's look, value for value (the old Color.kt constants).
val CinemaPalette = VMotePalette(
    accent = Color(0xFFF08A3E), onAccent = Color(0xFF1C0F05),
    accentContainer = Color(0xFF4A2A12), onAccentContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFF3B88A), onSecondary = Color(0xFF3A1E08),
    secondaryContainer = Color(0xFF3A2A1D), onSecondaryContainer = Color(0xFFFBE0CC),
    background = Color(0xFF0D0D10), onBackground = Color(0xFFF3EFE9),
    surfaceVariant = Color(0xFF2A221C), onSurfaceVariant = Color(0xFFB9B2A8),
    outline = Color(0xFF6B5D52), outlineVariant = Color(0xFF3A2A1D),
    containerLowest = Color(0xFF09090B), containerLow = Color(0xFF16120F), container = Color(0xFF1C1612),
    containerHigh = Color(0xFF241C16), containerHighest = Color(0xFF2E241C),
    glowCenter = Color(0xFF2C1D12),
    keyTop = Color(0xFF2A221C), keyBottom = Color(0xFF1A1510),
    keyOkTop = Color(0xFF2E251E), keyOkBottom = Color(0xFF1B1611),
    powerKeyTop = Color(0xFFF59A55), powerKeyBottom = Color(0xFFD9702A),
    dPadEdge = Color(0xFF15110D), recessWell = Color(0xFF0A0A0C),
    bannerAmberTop = Color(0xFF2A1C12), bannerAmberBottom = Color(0xFF1F150E),
)

val MidnightPalette = VMotePalette(
    accent = Color(0xFF4FA3F7), onAccent = Color(0xFF05101C),
    accentContainer = Color(0xFF122E4A), onAccentContainer = Color(0xFFC4E1FF),
    secondary = Color(0xFF8ABEF3), onSecondary = Color(0xFF08213A),
    secondaryContainer = Color(0xFF1D2B3A), onSecondaryContainer = Color(0xFFCCE3FB),
    background = Color(0xFF0A0D12), onBackground = Color(0xFFE9EEF3),
    surfaceVariant = Color(0xFF1C232A), onSurfaceVariant = Color(0xFFA8B0B9),
    outline = Color(0xFF525E6B), outlineVariant = Color(0xFF1D2B3A),
    containerLowest = Color(0xFF090A0B), containerLow = Color(0xFF0F1216), container = Color(0xFF121821),
    containerHigh = Color(0xFF161D24), containerHighest = Color(0xFF1C252E),
    glowCenter = Color(0xFF121F2C),
    keyTop = Color(0xFF1C2533), keyBottom = Color(0xFF121821),
    keyOkTop = Color(0xFF1E262E), keyOkBottom = Color(0xFF11161B),
    powerKeyTop = Color(0xFF6CB5FA), powerKeyBottom = Color(0xFF2F7FD6),
    dPadEdge = Color(0xFF0D1115), recessWell = Color(0xFF0A0B0C),
    bannerAmberTop = Color(0xFF121E2A), bannerAmberBottom = Color(0xFF0E161F),
)

val ForestPalette = VMotePalette(
    accent = Color(0xFF5CC98A), onAccent = Color(0xFF051C0F),
    accentContainer = Color(0xFF124A2A), onAccentContainer = Color(0xFFC4FFDD),
    secondary = Color(0xFF8AF3B6), onSecondary = Color(0xFF083A1D),
    secondaryContainer = Color(0xFF1D3A29), onSecondaryContainer = Color(0xFFCCFBE0),
    background = Color(0xFF0A0F0C), onBackground = Color(0xFFE9F3ED),
    surfaceVariant = Color(0xFF1C2A22), onSurfaceVariant = Color(0xFFA8B9AF),
    outline = Color(0xFF526B5D), outlineVariant = Color(0xFF1D3A29),
    containerLowest = Color(0xFF090B0A), containerLow = Color(0xFF0F1612), container = Color(0xFF131C16),
    containerHigh = Color(0xFF16241C), containerHighest = Color(0xFF1C2E24),
    glowCenter = Color(0xFF122C1D),
    keyTop = Color(0xFF1D2A21), keyBottom = Color(0xFF131C16),
    keyOkTop = Color(0xFF1E2E25), keyOkBottom = Color(0xFF111B15),
    powerKeyTop = Color(0xFF78D7A0), powerKeyBottom = Color(0xFF36A367),
    dPadEdge = Color(0xFF0D1510), recessWell = Color(0xFF0A0C0B),
    bannerAmberTop = Color(0xFF122A1C), bannerAmberBottom = Color(0xFF0E1F15),
)

val CrimsonPalette = VMotePalette(
    accent = Color(0xFFF0525A), onAccent = Color(0xFF1C0506),
    accentContainer = Color(0xFF4A1215), onAccentContainer = Color(0xFFFFC4C7),
    secondary = Color(0xFFF38A8F), onSecondary = Color(0xFF3A080B),
    secondaryContainer = Color(0xFF3A1D1E), onSecondaryContainer = Color(0xFFFBCCCE),
    background = Color(0xFF100A0B), onBackground = Color(0xFFF3E9EA),
    surfaceVariant = Color(0xFF2A1C1D), onSurfaceVariant = Color(0xFFB9A8A9),
    outline = Color(0xFF6B5253), outlineVariant = Color(0xFF3A1D1E),
    containerLowest = Color(0xFF0B0909), containerLow = Color(0xFF160F0F), container = Color(0xFF1E1213),
    containerHigh = Color(0xFF241617), containerHighest = Color(0xFF2E1C1D),
    glowCenter = Color(0xFF2C1213),
    keyTop = Color(0xFF2E1C1E), keyBottom = Color(0xFF1E1213),
    keyOkTop = Color(0xFF2E1E1F), keyOkBottom = Color(0xFF1B1112),
    powerKeyTop = Color(0xFFF4737A), powerKeyBottom = Color(0xFFC8323B),
    dPadEdge = Color(0xFF150D0D), recessWell = Color(0xFF0C0A0A),
    bannerAmberTop = Color(0xFF2A1213), bannerAmberBottom = Color(0xFF1F0E0F),
)

val VioletPalette = VMotePalette(
    accent = Color(0xFFA97CF5), onAccent = Color(0xFF0E051C),
    accentContainer = Color(0xFF27124A), onAccentContainer = Color(0xFFDAC4FF),
    secondary = Color(0xFFB18AF3), onSecondary = Color(0xFF1B083A),
    secondaryContainer = Color(0xFF281D3A), onSecondaryContainer = Color(0xFFDDCCFB),
    background = Color(0xFF0E0B12), onBackground = Color(0xFFEDE9F3),
    surfaceVariant = Color(0xFF211C2A), onSurfaceVariant = Color(0xFFAEA8B9),
    outline = Color(0xFF5B526B), outlineVariant = Color(0xFF281D3A),
    containerLowest = Color(0xFF0A090B), containerLow = Color(0xFF120F16), container = Color(0xFF191422),
    containerHigh = Color(0xFF1B1624), containerHighest = Color(0xFF231C2E),
    glowCenter = Color(0xFF1C122C),
    keyTop = Color(0xFF271F33), keyBottom = Color(0xFF191422),
    keyOkTop = Color(0xFF241E2E), keyOkBottom = Color(0xFF15111B),
    powerKeyTop = Color(0xFFBC97F8), powerKeyBottom = Color(0xFF8352DA),
    dPadEdge = Color(0xFF100D15), recessWell = Color(0xFF0B0A0C),
    bannerAmberTop = Color(0xFF1B122A), bannerAmberBottom = Color(0xFF140E1F),
)

val SlatePalette = VMotePalette(
    accent = Color(0xFFC9CDD4), onAccent = Color(0xFF0F1012),
    accentContainer = Color(0xFF2B2D31), onAccentContainer = Color(0xFFDEE1E5),
    secondary = Color(0xFFB8BDC5), onSecondary = Color(0xFF1E2024),
    secondaryContainer = Color(0xFF2A2B2D), onSecondaryContainer = Color(0xFFE1E3E6),
    background = Color(0xFF0E0F11), onBackground = Color(0xFFEDEEEF),
    surfaceVariant = Color(0xFF222324), onSurfaceVariant = Color(0xFFAFB0B2),
    outline = Color(0xFF5D5E60), outlineVariant = Color(0xFF2A2B2D),
    containerLowest = Color(0xFF0A0A0A), containerLow = Color(0xFF121213), container = Color(0xFF18191C),
    containerHigh = Color(0xFF1C1D1E), containerHighest = Color(0xFF242526),
    glowCenter = Color(0xFF1D1F21),
    keyTop = Color(0xFF26282C), keyBottom = Color(0xFF18191C),
    keyOkTop = Color(0xFF252627), keyOkBottom = Color(0xFF151617),
    powerKeyTop = Color(0xFFD9DCE1), powerKeyBottom = Color(0xFF9DA2AA),
    dPadEdge = Color(0xFF111111), recessWell = Color(0xFF0B0B0B),
    bannerAmberTop = Color(0xFF1D1E1F), bannerAmberBottom = Color(0xFF151618),
)
