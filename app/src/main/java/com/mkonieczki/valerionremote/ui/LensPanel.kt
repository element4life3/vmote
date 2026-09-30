package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands

// The lens panel's rules: which projector menu is open and what each key sends. AWOL Link can only
// open the projector's Lens shift / Zoom / Focus menus; adjusting is done with the remote's keys,
// so the panel carries its own D-pad. Measured on the user's Visionmaster Max (2026-09-30):
// - one Back closes a lens menu completely;
// - opening another lens menu stacks it on top (each then needs its own Back), so switching
//   closes the open one first;
// - the menus stay up until closed (no timeout seen);
// - in Zoom, Menu swaps between size (left/right) and position (all four arrows); in Lens shift it
//   resets the position; Focus doesn't use it;
// - the remote's "hold OK to reset zoom" can't be sent: AWOL Link has single presses only, and
//   rapid OK presses did nothing.
// Closing always sends exactly one Back: a Back with no menu open would go back in whatever app is
// playing, so the panel must never send one it doesn't need.

enum class LensMode(val menu: AwolCommand) {
    Shift(AwolCommands.LENS_SHIFT_MENU),
    Zoom(AwolCommands.ZOOM_MENU),
    Focus(AwolCommands.FOCUS_MENU),
}

enum class LensArrow { Up, Down, Left, Right }

/** The panel while it's open (so the mode's menu is open on the projector). */
data class LensPanelState(val mode: LensMode, val zoomPosition: Boolean = false)

/** What a panel action leads to: the new state (null once the panel is closed) and what to send, in order. */
data class LensStep(val state: LensPanelState?, val commands: List<AwolCommand>)

fun openLensPanel(mode: LensMode): LensStep = LensStep(LensPanelState(mode), listOf(mode.menu))

fun LensPanelState.switchTo(mode: LensMode): LensStep =
    if (mode == this.mode) LensStep(this, emptyList())
    else LensStep(LensPanelState(mode), listOf(AwolCommands.NAV_RETURN, mode.menu))

fun LensPanelState.close(): LensStep = LensStep(null, listOf(AwolCommands.NAV_RETURN))

fun LensPanelState.pressMenu(): LensStep = when (mode) {
    LensMode.Zoom -> LensStep(copy(zoomPosition = !zoomPosition), listOf(AwolCommands.NAV_MENU))
    else -> LensStep(this, listOf(AwolCommands.NAV_MENU))
}

val LensPanelState.showsMenuKey: Boolean get() = mode != LensMode.Focus

val LensPanelState.litArrows: Set<LensArrow>
    get() = when {
        mode == LensMode.Zoom && zoomPosition -> LensArrow.entries.toSet()
        mode == LensMode.Zoom -> setOf(LensArrow.Left, LensArrow.Right)
        else -> setOf(LensArrow.Up, LensArrow.Down)
    }

val LensPanelState.title: String
    get() = when (mode) {
        LensMode.Shift -> "Lens shift"
        LensMode.Zoom -> if (zoomPosition) "Zoom position" else "Zoom"
        LensMode.Focus -> "Focus"
    }


/** Every state the panel can show, so the sheet can size itself to the tallest and never jump. */
val AllLensPanelStates: List<LensPanelState> = listOf(
    LensPanelState(LensMode.Shift),
    LensPanelState(LensMode.Zoom),
    LensPanelState(LensMode.Zoom, zoomPosition = true),
    LensPanelState(LensMode.Focus),
)

val LensPanelState.instruction: String
    get() = when (mode) {
        LensMode.Shift -> "Up and down move the picture. ≡ resets the lens position."
        LensMode.Zoom ->
            if (zoomPosition) "Arrows move the zoomed picture. ≡ goes back to zoom size."
            else "Left and right zoom in and out. ≡ moves the zoomed picture."
        LensMode.Focus -> "Up and down sharpen the picture."
    }

/** A caution shown after the instruction, in the accent colour: Zoom's reset can't be done from here. */
val LensPanelState.note: String?
    get() = if (mode == LensMode.Zoom) "To reset the zoom, hold OK on the projector's remote." else null
