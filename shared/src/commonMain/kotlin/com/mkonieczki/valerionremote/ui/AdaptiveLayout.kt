package com.mkonieczki.valerionremote.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Width threshold, shared by all four tab screens, above which a screen switches from its
// compact single-column layout to a wider multi-column arrangement (checked against
// BoxWithConstraints's maxWidth in each screen).
//
// 600dp is also where NavigationSuiteScaffold (see MainTabsScaffold) switches from a bottom
// bar to a side navigation rail, so the in-tab layout and the navigation chrome change
// together at the same breakpoint. The target device is ~360dp folded and ~674dp unfolded,
// which sits cleanly on either side of this threshold.
val WideLayoutMinWidth = 600.dp

// Every wide layout's outer padding. Its top edge is the line the unfolded screen lines up on:
// each tab's first panel, the projector-off banner and the rail's first tab all start this far
// below the status bar (see MainTabsScaffold).
val WidePadding = 20.dp

/**
 * Whether the Remote tab splits in two, the Remote on the left and the readings, Picture mode,
 * Black level and Scenes on the right: a foldable unfolded and held sideways (user 2026-10-27).
 * Not a tablet ([tabletShortestSide] null, see TabletMode.kt), wider than tall, and at least
 * [WideLayoutMinWidth] tall. A phone, or a foldable folded shut, held sideways is far shorter
 * (about 400dp), and both halves would need scrolling there.
 */
fun splitRemoteShown(tabletShortestSide: Dp?, windowWidth: Dp, windowHeight: Dp): Boolean =
    tabletShortestSide == null && windowWidth > windowHeight && windowHeight >= WideLayoutMinWidth
