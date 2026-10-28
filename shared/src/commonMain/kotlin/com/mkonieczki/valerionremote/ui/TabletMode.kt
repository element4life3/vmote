package com.mkonieczki.valerionremote.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Tablet mode (user 2026-10-27): on big tablets the Remote tab shows Remote, Picture and Advanced
// together (TabletRemoteScreen), and the Picture and Advanced tabs go away. Only tablets: the
// platform says whether this is one (PlatformUi.tabletScreenShortestSide: an iPad, or an Android
// device with no hinge), so foldables never get it, however big their inner screen.

/**
 * The shortest side, in points, a tablet's screen needs for Tablet mode: the 11-inch iPads (834)
 * and up and the regular iPad (820), not the iPad mini (744), whose screen is too small for three
 * sections. On the mini the tabs stay separate, as on the unfolded iPhone Duo.
 */
val TabletModeMinSide = 800.dp

/** Whether this device offers Tablet mode at all, and so shows its switch in Settings. */
fun tabletModeAvailable(tabletShortestSide: Dp?): Boolean =
    tabletShortestSide != null && tabletShortestSide >= TabletModeMinSide

/**
 * Whether the combined screen shows now: offered, switched on ([enabled]), and VMote's window
 * big enough. Split view can leave it a fraction of the screen; then the tabs come back until
 * it has the room again.
 */
fun tabletModeShown(tabletShortestSide: Dp?, enabled: Boolean, windowWidth: Dp, windowHeight: Dp): Boolean =
    enabled && tabletModeAvailable(tabletShortestSide) && minOf(windowWidth, windowHeight) >= TabletModeMinSide

/**
 * Whether the tabs go along the bottom (TabletBottomBar) instead of the rail: any tablet, the
 * mini included, or foldable unfolded, held upright. Its width is better spent on the tabs'
 * content and it has height to spare; sideways it's the other way round. On a foldable the split
 * Remote needs that width (user 2026-10-27). A window narrower than the wide layouts (a phone,
 * split view) keeps the phone layout's own bottom bar instead.
 */
fun tabsAlongBottom(windowWidth: Dp, windowHeight: Dp): Boolean =
    windowHeight > windowWidth && windowWidth >= WideLayoutMinWidth

/** The tabs, in order: Tablet mode's Remote tab already holds Picture and Advanced. */
fun visibleTabs(tabletMode: Boolean): List<AppTab> =
    if (tabletMode) listOf(AppTab.Remote, AppTab.LensStatus, AppTab.Settings) else AppTab.entries.toList()

/**
 * The page to show once the tabs become [tabs] (Tablet mode switched, or the window resized):
 * [current]'s, or the Remote tab's when [current] went away, since Remote now holds it.
 */
fun pageAfterTabsChange(current: AppTab, tabs: List<AppTab>): Int = tabs.indexOf(current).coerceAtLeast(0)

/**
 * What the combined screen polls: the readings its Remote, Picture and Advanced sections show.
 * One poll for all three, since a new poll replaces the last (ConnectionViewModel.startPolling).
 * The Remote section is the compact one, so its folded-screen queries.
 */
fun tabletRemoteQueries(presets: Boolean) =
    ((if (presets) FoldedRemoteQueriesWithVolume else FoldedRemoteQueries) + PictureQueries + AdvancedQueries).distinct()

/**
 * How the combined screen holds the Picture and Advanced sections: [Upright], stacked under the
 * Remote and Picture row; [Sideways], as columns beside the Remote. Null on their own tabs.
 */
enum class TabletPane { Upright, Sideways }

/** Key height for the sections' option keys in the combined screen: the wide Advanced tab's. */
val TabletKeyHeight = 46.dp

/** VMote's window, width to height: the whole screen, or its share of it in split view. */
@Composable
fun windowSize(): Pair<Dp, Dp> = LocalWindowInfo.current.containerSize.let { size ->
    with(LocalDensity.current) { size.width.toDp() to size.height.toDp() }
}

/** [tabletModeShown] for this device, window and setting: for the tabs and for Settings' wording. */
@Composable
fun isTabletModeShown(viewModel: ConnectionViewModel): Boolean {
    val enabled by viewModel.tabletMode.collectAsState()
    val (width, height) = windowSize()
    return tabletModeShown(LocalPlatformUi.current.tabletScreenShortestSide(), enabled, width, height)
}
