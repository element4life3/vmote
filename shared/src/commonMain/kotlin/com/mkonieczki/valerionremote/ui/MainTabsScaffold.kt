package com.mkonieczki.valerionremote.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.window.core.layout.WindowWidthSizeClass
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.ProjectorAvailability
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.LocalSwipeLock
import com.mkonieczki.valerionremote.ui.components.ProjectorOffBanner
import com.mkonieczki.valerionremote.ui.components.SwipeLock
import com.mkonieczki.valerionremote.ui.components.focusRing
import kotlinx.coroutines.launch

/**
 * A plain mutable box, remembered across recompositions but not a Compose [androidx.compose.runtime.State]
 * — writing to [value] doesn't touch the snapshot system, so it's safe to do from inside the
 * composable body (see `lastBannerState` in [MainTabsScaffold]) without triggering Compose's
 * "state written during composition" recomposition. Nothing here ever needs to be observed on its
 * own: [MainTabsScaffold] is already recomposed whenever `availability` changes (via
 * `collectAsState`), so a plain remembered field is enough to remember the last value across those
 * recompositions.
 */
class MutableRef<T>(var value: T)

/**
 * The banner's total height, including the margin above/below it — for CompactLayoutFitTest to
 * size the compact Remote's available height around when the banner is up, alongside
 * `SystemAndTabBarChrome`.
 *
 * The banner is one fixed height in every state and on every tab (see ProjectorOffBanner): room
 * for a one-line title and a two-line subtitle (~52dp), + 24dp of its own vertical padding, + 12dp
 * of margin here. Measured on the emulator at the default font size: 222px at density 468 = 76dp
 * of banner, so 88dp with the margin — identical for Off, Waking and Couldn't wake projector, with and
 * without a button.
 */
const val BannerHeight = 88f

// The tabs are pages of a pager, in tab-bar order: AppTab.entries is the one source of that order.
val TabPageCount = AppTab.entries.size

/** The pager page [this] tab sits on. */
val AppTab.page: Int get() = ordinal

/** The tab on [page] of [tabs]; a page past either end is the end tab (the pager doesn't wrap around). */
fun tabAt(page: Int, tabs: List<AppTab> = AppTab.entries): AppTab = tabs[page.coerceIn(0, tabs.size - 1)]

/**
 * Whether [page] polls the projector: only the page the pager has settled on. While a swipe is
 * under way the next page is already composed and partly on screen, but the settled page keeps
 * polling until the pager comes to rest on another — so two tabs never poll at once.
 */
fun pagePolls(page: Int, settledPage: Int): Boolean = page == settledPage

/**
 * Development only: the name of the tab to open on (iOS: VMOTE_TEST_TAB, set beside VMOTE_TEST_IP),
 * since the Simulator can't be tapped from a script. Never set in a real install.
 */
var startTabForTesting: String? = null

@Composable
fun MainTabsScaffold(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    snackbarHostState: SnackbarHostState
) {
    // The tabs are pages: swipe left/right on a tab's content for the next/previous one (no
    // wrap-around), or tap the bar/rail to go straight to one. rememberPagerState is saved, not
    // just remembered: folding or unfolding the device is a configuration change that recreates
    // the activity, and the user would otherwise land back on the Remote tab on every fold — during
    // the exact interaction this app is built for.
    //
    // Tablet mode (TabletMode.kt) folds Picture and Advanced into the Remote tab, so the tabs, and
    // the pages, are the visible ones rather than every AppTab.
    val (windowWidth, windowHeight) = windowSize()
    val tabletMode = isTabletModeShown(viewModel)
    val tabs = visibleTabs(tabletMode)
    val scope = rememberCoroutineScope()
    val startPage = remember { tabs.indexOfFirst { it.name.equals(startTabForTesting, ignoreCase = true) }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = startPage) { tabs.size }
    // When the tabs change (Tablet mode switched in Settings, split view), stay on the same tab, or
    // on Remote when it was Picture or Advanced, now part of it.
    val lastTabs = remember { mutableStateOf(tabs) }
    LaunchedEffect(tabs) {
        val before = lastTabs.value
        if (before != tabs) {
            pagerState.scrollToPage(pageAfterTabsChange(tabAt(pagerState.currentPage, before), tabs))
            lastTabs.value = tabs
        }
    }
    // The page the pager is heading for, so the bar/rail highlight (and the banner's button) follows
    // a swipe as it goes, and jumps straight to a tapped tab rather than through the ones between.
    val selectedTab = tabAt(pagerState.targetPage, tabs)
    val goTo: (AppTab) -> Unit = { tab -> scope.launch { pagerState.animateScrollToPage(tabs.indexOf(tab).coerceAtLeast(0)) } }
    // Off while a hold-to-repeat key is held (see SwipeLock): a drifting finger mustn't swipe.
    val swipeLock = remember { SwipeLock() }
    val availability by viewModel.availability.collectAsState()
    val awolLinkRefused by viewModel.awolLinkRefused.collectAsState()
    // What's new → Show me: to the Settings tab, where the box scrolls into view (SettingsScreen).
    val settingsSpot by viewModel.settingsSpot.collectAsState()
    LaunchedEffect(settingsSpot) {
        if (settingsSpot != null) pagerState.animateScrollToPage(tabs.indexOf(AppTab.Settings))
    }
    // NavigationSuiteScope.() -> Unit (navigationSuiteItems) is a plain, non-@Composable
    // lambda — item() just registers metadata for later composition, so composable reads
    // like MaterialTheme.colorScheme must happen out here, in the @Composable body, and be
    // captured rather than read inside the lambda below.
    val selectedTint = MaterialTheme.colorScheme.primary
    val unselectedTint = MaterialTheme.colorScheme.onSurfaceVariant
    // The scaffold's own default, worked out here so the rail/bar choice is known below. A short,
    // wide window (a phone on its side) gets the bottom bar by Material's rule, but at 600dp the
    // tabs switch to their wide layouts (WideLayoutMinWidth), which have no room for one: the bar
    // covered most of the Remote on an iPhone held sideways. So the rail from 600dp, as the tabs.
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val layoutType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptiveInfo).let { type ->
        // Medium starts at 600dp, WideLayoutMinWidth. (Android's window-core 1.3 has no
        // isWidthAtLeastBreakpoint yet; iOS's newer one marks this deprecated.)
        @Suppress("DEPRECATION")
        val wide = adaptiveInfo.windowSizeClass.windowWidthSizeClass != WindowWidthSizeClass.COMPACT
        if (type == NavigationSuiteType.NavigationBar && wide) NavigationSuiteType.NavigationRail else type
    }
    // A tablet, or a foldable unfolded, held upright has its tabs along the bottom instead (TabletBottomBar).
    val alongBottom = tabsAlongBottom(windowWidth, windowHeight)
    val rail = layoutType == NavigationSuiteType.NavigationRail && !alongBottom
    // The iPhone Duo's outer screen keeps its clock and camera in a column down one side (the
    // right, 84pt). Apple's own tab bars stand upright in that column there, so VMote's do too
    // (SideTabColumn), in place of the bottom bar; the scaffold then shows no navigation itself.
    val sideColumn =
        if (LocalPlatformUi.current.tabsInSideColumn && layoutType == NavigationSuiteType.NavigationBar) sideStatusColumn() else null
    // Wide, the rail stands on the right, centered top to bottom (RightRail), as in the iPhone Duo's
    // own apps unfolded, and the same on every foldable and tablet; the scaffold then shows no
    // navigation itself.

    NavigationSuiteScaffold(
        layoutType = if (sideColumn != null || rail || alongBottom) NavigationSuiteType.None else layoutType,
        navigationSuiteItems = {
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (selected) selectedTint else unselectedTint
                item(
                    selected = selected,
                    onClick = { goTo(tab) },
                    icon = { TabIcon(tab, tint) },
                    label = { Text(tab.label) },
                    modifier = Modifier.focusRing(TabFocusShape),
                )
            }
        }
    ) {
        // The app draws edge to edge. NavigationSuiteScaffold consumes the insets only on the
        // side its bar occupies (the bottom, folded), so padding by what's left of safeDrawing adds
        // the status bar and cutout space the tabs were drawing under, without doubling the space
        // the navigation already takes.
        // Not the keyboard, though: only sheets have text boxes, and on iPhone a sheet shares the
        // tabs' window, so its keyboard would squeeze the tab behind it.
        val edges = WindowInsets.safeDrawing.exclude(WindowInsets.ime)
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().windowInsetsPadding(
                        // The rail on the right takes that side's inset itself.
                        if (rail) edges.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                        else edges
                    )
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        val content = bannerContent(availability, awolLinkRefused)
                        // AnimatedVisibility keeps composing its content while it plays the exit
                        // animation, by which point `availability`/`content` have already moved on (e.g.
                        // to Unknown/On) — so the fade/slide would animate out nothing. Remember the last
                        // state that had a banner and keep showing its content/button until the exit
                        // animation (played against `visible`, which does track the live state) finishes.
                        // A plain MutableRef, not a Compose State: writing it right here, in the composable
                        // body, would otherwise be a "state written during composition" (its value isn't
                        // read by anything else that could re-trigger recomposition from the write itself —
                        // MainTabsScaffold already recomposes on every `availability` change via
                        // `collectAsState`, so nothing is lost by not going through the snapshot system).
                        val lastBannerState = remember { MutableRef<ProjectorAvailability?>(null) }
                        val lastBannerContent = remember { MutableRef<BannerContent?>(null) }
                        if (content != null) {
                            lastBannerState.value = availability
                            lastBannerContent.value = content
                        }
                        val displayState = lastBannerState.value
                        val displayContent = lastBannerContent.value
                        // Slides/fades in and out (design.md: "Slides in/out (animated visibility)"), and
                        // expands/shrinks its height in step with the slide/fade (rather than snapping to
                        // the banner's full height on the very first frame) so the tabs below — which size
                        // their keys from BoxWithConstraints's maxHeight — shrink smoothly instead of
                        // jumping, folded or unfolded, with no separate wiring needed beyond this Column.
                        AnimatedVisibility(
                            visible = content != null,
                            enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -it } + expandVertically(tween(200)),
                            exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it } + shrinkVertically(tween(150)),
                        ) {
                            if (displayState != null && displayContent != null) {
                                val platform = LocalPlatformUi.current
                                val helpTopic = bannerHelpTopic(displayState, awolLinkRefused)
                                ProjectorOffBanner(
                                    onHelp = helpTopic?.let { topic ->
                                        { if (!platform.openWebPage(helpUrl(topic))) viewModel.showNotice("No browser found") }
                                    },
                                    content = displayContent,
                                    button = bannerButton(displayState, selectedTab),
                                    onButtonClick = { action ->
                                        when (action) {
                                            BannerButtonAction.PowerOn -> viewModel.onPowerPressed()
                                            BannerButtonAction.EnterCode -> viewModel.openCodePrompt()
                                        }
                                    },
                                    // Unfolded, the banner starts on the same line as the tabs' panels.
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, top = if (rail) WidePadding else 6.dp, bottom = 6.dp),
                                )
                            }
                        }
                        // Every key but Power dims (stays pressable) while the projector can't take
                        // commands; see LocalKeysDimmed's doc for which composables read it.
                        CompositionLocalProvider(
                            LocalKeysDimmed provides availability.blocksPresses,
                            LocalSwipeLock provides swipeLock,
                        ) {
                            // Only the pages swiped across are composed (beyondViewportPageCount 0): a tab
                            // off screen does nothing. Each page fills the pager, so the tabs' fit logic
                            // (BoxWithConstraints) sees the same size it did before the pager. Keyed by tab,
                            // so a page keeps its saved state while it's off screen.
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.weight(1f).fillMaxSize(),
                                beyondViewportPageCount = 0,
                                userScrollEnabled = !swipeLock.locked,
                                key = { tabAt(it, tabs) },
                            ) { page ->
                                CompositionLocalProvider(
                                    LocalPollingActive provides pagePolls(page, pagerState.settledPage),
                                ) {
                                    when (tabAt(page, tabs)) {
                                        AppTab.Remote -> if (tabletMode) TabletRemoteScreen(viewModel) else RemoteScreen(viewModel)
                                        AppTab.Picture -> PictureScreen(viewModel)
                                        AppTab.Advanced -> AdvancedScreen(viewModel)
                                        AppTab.LensStatus -> LensStatusScreen(viewModel)
                                        AppTab.Settings -> SettingsScreen(viewModel, connectedIpAddress)
                                    }
                                }
                            }
                        }
                        if (alongBottom) {
                            TabletBottomBar(tabs, selectedTab, onSelect = goTo, selectedTint = selectedTint, unselectedTint = unselectedTint)
                        }
                    }
                    // Inside the scaffold's content, so errors sit above the navigation bar/rail
                    // instead of covering it.
                    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
                }
                if (rail) {
                    RightRail(
                        tabs = tabs,
                        selectedTab = selectedTab,
                        onSelect = goTo,
                        selectedTint = selectedTint,
                        unselectedTint = unselectedTint,
                    )
                }
            }
            if (sideColumn != null) {
                SideTabColumn(
                    selectedTab = selectedTab,
                    onSelect = { tab -> scope.launch { pagerState.animateScrollToPage(tab.page) } },
                    selectedTint = selectedTint,
                    unselectedTint = unselectedTint,
                    modifier = Modifier
                        .align(if (sideColumn.onRight) Alignment.BottomEnd else Alignment.BottomStart)
                        .width(sideColumn.width)
                        // Not the keyboard: a sheet's keyboard would lift the tabs up under the clock.
                        .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime).only(WindowInsetsSides.Bottom)),
                )
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, tint: Color) {
    when (tab) {
        AppTab.Remote -> RemoteIcon(tint)
        AppTab.Picture -> PictureIcon(tint)
        AppTab.Advanced -> AdvancedIcon(tint)
        AppTab.LensStatus -> LensStatusIcon(tint)
        AppTab.Settings -> Icon(KeyIcons.Gear, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

// The rail on wide screens, on the right and centered top to bottom. Where the screen keeps its clock in a column down the right (the iPhone
// Duo unfolded on its side), the rail stands in that column, below the clock, rather than beside it.
@Composable
private fun RightRail(tabs: List<AppTab>, selectedTab: AppTab, onSelect: (AppTab) -> Unit, selectedTint: Color, unselectedTint: Color) {
    val density = LocalDensity.current
    val endInset = with(density) { WindowInsets.safeDrawing.getRight(density, LocalLayoutDirection.current).toDp() }
    NavigationRail(
        modifier = Modifier.widthIn(min = endInset),
        // Not the keyboard: a sheet's keyboard would push the tabs up the rail.
        windowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime).only(WindowInsetsSides.Vertical),
    ) {
        Spacer(Modifier.weight(1f))
        tabs.forEach { tab ->
            val selected = tab == selectedTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { TabIcon(tab, if (selected) selectedTint else unselectedTint) },
                label = { Text(tab.label) },
                modifier = Modifier.focusRing(TabFocusShape),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/** A status column down one side of the screen: which side, and how wide. */
private class SideColumn(val onRight: Boolean, val width: Dp)

// Wider than any rounded corner or landscape notch inset, which come in pairs anyway.
// The keyboard focus ring around a tab in a bar or rail.
private val TabFocusShape = RoundedCornerShape(16.dp)

private val SideColumnMinWidth = 56.dp

/**
 * The side status column, if the screen has one: a wide safe-area inset on one side only (the
 * iPhone Duo's outer screen: 84pt on the right). A phone on its side has an inset on both sides.
 */
@Composable
private fun sideStatusColumn(): SideColumn? {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing
    val left = with(density) { insets.getLeft(density, direction).toDp() }
    val right = with(density) { insets.getRight(density, direction).toDp() }
    return when {
        right >= SideColumnMinWidth && left < SideColumnMinWidth / 2 -> SideColumn(onRight = true, width = right)
        left >= SideColumnMinWidth && right < SideColumnMinWidth / 2 -> SideColumn(onRight = false, width = left)
        else -> null
    }
}

// The side tabs' pill: icons only, 48pt each (the touch target), with a little room at either end.
private val SideTabPillWidth = 50.dp
private val SideTabSize = 48.dp
private val SideTabPillPadding = 8.dp

// The tabs standing upright in the side status column, at its foot (below the clock and camera,
// and in thumb reach): a pill of icons, the current one in the accent color. Behind it, a second,
// darker pill rises above it holding the current page's name, read top to bottom, since the icons
// have no labels. Only the name's pill changes size from tab to tab (upward, animated); the tabs'
// pill never moves under a finger.
@Composable
private fun SideTabColumn(
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
    selectedTint: Color,
    unselectedTint: Color,
    modifier: Modifier = Modifier,
) {
    val pillColor = NavigationBarDefaults.containerColor
    // A shade between the tabs' pill and the screen, so the name's pill sits behind the tabs'.
    val namePillColor = lerp(pillColor, MaterialTheme.colorScheme.background, 0.45f)
    Box(modifier = modifier.fillMaxHeight().padding(bottom = 12.dp), contentAlignment = Alignment.BottomCenter) {
        // The name's pill runs down behind the tabs' pill to the same foot.
        Column(
            modifier = Modifier
                .width(SideTabPillWidth)
                .background(namePillColor, RoundedCornerShape(percent = 50))
                .animateContentSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                selectedTab.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 3.5.sp),
                color = unselectedTint.copy(alpha = 0.7f),
                maxLines = 1,
                // The tabs say the same to screen readers.
                modifier = Modifier.padding(top = 20.dp, bottom = 14.dp).readingDown().clearAndSetSemantics { },
            )
            Spacer(Modifier.height(SideTabPillPadding * 2 + SideTabSize * AppTab.entries.size))
        }
        Column(
            modifier = Modifier
                .width(SideTabPillWidth)
                .background(pillColor, RoundedCornerShape(percent = 50))
                .padding(vertical = SideTabPillPadding)
                .selectableGroup(),
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SideTabSize)
                        .focusRing(CircleShape)
                        .selectable(
                            selected = selected,
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        )
                        .semantics { contentDescription = tab.label },
                    contentAlignment = Alignment.Center,
                ) {
                    TabIcon(tab, if (selected) selectedTint else unselectedTint)
                }
            }
        }
    }
}

// Turns its content a quarter turn clockwise, so a line of text reads top to bottom, and takes
// up the turned size in the layout.
private fun Modifier.readingDown(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        Constraints(maxWidth = constraints.maxHeight, maxHeight = constraints.maxWidth)
    )
    layout(placeable.height, placeable.width) {
        placeable.placeWithLayer(
            x = (placeable.height - placeable.width) / 2,
            y = (placeable.width - placeable.height) / 2,
        ) { rotationZ = 90f }
    }
}

// A tablet or unfolded foldable held upright (tabsAlongBottom): the tabs along the bottom, grouped in the middle and
// with no bar behind them, so they sit on the page like the tablet's own content (user 2026-10-27).
@Composable
private fun TabletBottomBar(tabs: List<AppTab>, selectedTab: AppTab, onSelect: (AppTab) -> Unit, selectedTint: Color, unselectedTint: Color) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        NavigationBar(
            modifier = Modifier.widthIn(max = 120.dp * tabs.size),
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets(0),
        ) {
            tabs.forEach { tab ->
                val selected = tab == selectedTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    icon = { TabIcon(tab, if (selected) selectedTint else unselectedTint) },
                    label = { Text(tab.label) },
                    modifier = Modifier.focusRing(TabFocusShape),
                )
            }
        }
    }
}
