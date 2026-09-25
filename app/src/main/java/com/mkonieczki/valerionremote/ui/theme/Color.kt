package com.mkonieczki.valerionremote.ui.theme

import androidx.compose.ui.graphics.Color

// "Cinema" palette: warm near-black surfaces with a projector-lamp orange accent. The app is
// always dark — it's a remote used in a darkened room — so there is no light counterpart.

val LampOrange = Color(0xFFF08A3E)
val OnLampOrange = Color(0xFF1C0F05)
val EmberContainer = Color(0xFF4A2A12)
val OnEmberContainer = Color(0xFFFFDCC4)
val Apricot = Color(0xFFF3B88A)
val OnApricot = Color(0xFF3A1E08)
val ApricotContainer = Color(0xFF3A2A1D)
val OnApricotContainer = Color(0xFFFBE0CC)

val Ink = Color(0xFF0D0D10)
val OnInk = Color(0xFFF3EFE9)
val InkVariant = Color(0xFF2A221C)
val OnInkVariant = Color(0xFFB9B2A8)
val InkOutline = Color(0xFF6B5D52)
val InkOutlineVariant = Color(0xFF3A2A1D)

// Tonal surface containers, lowest to highest, all tinted warm toward the accent.
val InkContainerLowest = Color(0xFF09090B)
val InkContainerLow = Color(0xFF16120F)
val InkContainer = Color(0xFF1C1612)
val InkContainerHigh = Color(0xFF241C16)
val InkContainerHighest = Color(0xFF2E241C)

// The radial glow behind the hero projector, blending from ember into Ink.
val GlowCenter = Color(0xFF2C1D12)

val ErrorRed = Color(0xFFFFB4AB)
val OnErrorRed = Color(0xFF690005)
val ErrorContainer = Color(0xFF93000A)
val OnErrorContainer = Color(0xFFFFDAD6)

// The circular "lens housing" the projector glyph sits in on the launch screen.
val CoreInner = Color(0xFF3A2616)
val CoreOuter = Color(0xFF1A130E)
val CoreRim = Color(0xFF4A321F)

// Soft-touch rubber keys (docs/superpowers/specs/2026-09-23-rubber-remote-redesign-design.md).
val KeyTop = Color(0xFF2A221C)
val KeyBottom = Color(0xFF1A1510)
val KeyOkTop = Color(0xFF2E251E)
val KeyOkBottom = Color(0xFF1B1611)
val PowerKeyTop = Color(0xFFF59A55)
val PowerKeyBottom = Color(0xFFD9702A)
val DPadEdge = Color(0xFF15110D)
// The near-black inset well that groups keys (RecessedPanel). The luminance bar's dark cells
// are InkContainerHigh, not this.
val RecessWell = Color(0xFF0A0A0C)

// The projector-off banner's recessed backgrounds (ui/components/ProjectorOffBanner.kt): amber for
// Off/NoNetwork/Waking, reddish for the warning variant (WakeFailed/CodeNeeded/CodeWrong).
val BannerAmberTop = Color(0xFF2A1C12)
val BannerAmberBottom = Color(0xFF1F150E)
val BannerWarningTop = Color(0xFF2A1716)
val BannerWarningBottom = Color(0xFF1F1211)
