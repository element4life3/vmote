package com.mkonieczki.valerionremote.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.ProjectorAvailability
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.ProjectorOffBanner

/**
 * A plain mutable box, remembered across recompositions but not a Compose [androidx.compose.runtime.State]
 * — writing to [value] doesn't touch the snapshot system, so it's safe to do from inside the
 * composable body (see `lastBannerState` in [MainTabsScaffold]) without triggering Compose's
 * "state written during composition" recomposition. Nothing here ever needs to be observed on its
 * own: [MainTabsScaffold] is already recomposed whenever `availability` changes (via
 * `collectAsState`), so a plain remembered field is enough to remember the last value across those
 * recompositions.
 */
internal class MutableRef<T>(var value: T)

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
internal const val BannerHeight = 88f

enum class AppTab(val label: String) {
    Remote("Remote"),
    Picture("Picture"),
    Advanced("Advanced"),
    // Short: the label has to fit the navigation rail's width on the unfolded screen, where
    // "Lens & Status" was clipped at the left edge.
    LensStatus("Status"),
    Settings("Settings"),
}

@Composable
fun MainTabsScaffold(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    snackbarHostState: SnackbarHostState
) {
    // rememberSaveable, not remember: folding or unfolding the device is a configuration
    // change that recreates the activity, and plain remember would drop the user back to
    // the Remote tab on every fold — during the exact interaction this app is built for.
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Remote) }
    val availability by viewModel.availability.collectAsState()
    // NavigationSuiteScope.() -> Unit (navigationSuiteItems) is a plain, non-@Composable
    // lambda — item() just registers metadata for later composition, so composable reads
    // like MaterialTheme.colorScheme must happen out here, in the @Composable body, and be
    // captured rather than read inside the lambda below.
    val selectedTint = MaterialTheme.colorScheme.primary
    val unselectedTint = MaterialTheme.colorScheme.onSurfaceVariant
    // The scaffold's own default, worked out here so the rail/bar choice is known below.
    val layoutType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfo())
    val rail = layoutType == NavigationSuiteType.NavigationRail
    // Unfolded, the rail's first tab starts on the same line as the tabs' first panels and the
    // banner (WidePadding below the status bar). The rail already leaves 5dp above its first item's
    // highlight (its 4dp top padding plus the item's own; measured on the emulator), so the first
    // item gets the rest. The bottom bar (folded) is left exactly as it was.
    val firstRailItemPadding = Modifier.padding(top = WidePadding - 5.dp)

    NavigationSuiteScaffold(
        layoutType = layoutType,
        navigationSuiteItems = {
            AppTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (selected) selectedTint else unselectedTint
                item(
                    modifier = if (rail && tab == AppTab.entries.first()) firstRailItemPadding else Modifier,
                    selected = selected,
                    onClick = { selectedTab = tab },
                    icon = {
                        when (tab) {
                            AppTab.Remote -> RemoteIcon(tint)
                            AppTab.Picture -> PictureIcon(tint)
                            AppTab.Advanced -> AdvancedIcon(tint)
                            AppTab.LensStatus -> LensStatusIcon(tint)
                            AppTab.Settings -> Icon(KeyIcons.Gear, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                        }
                    },
                    label = { Text(tab.label) },
                )
            }
        }
    ) {
        // The app draws edge to edge. NavigationSuiteScaffold consumes the insets only on the
        // side its bar/rail occupies (bottom folded, start unfolded), so padding by what's left
        // of safeDrawing adds the status bar and cutout space the tabs were drawing under,
        // without doubling the space the navigation already takes.
        Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(modifier = Modifier.fillMaxSize()) {
                val content = bannerContent(availability)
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
                if (content != null) lastBannerState.value = availability
                val displayState = lastBannerState.value
                val displayContent = displayState?.let(::bannerContent)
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
                        ProjectorOffBanner(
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
                CompositionLocalProvider(LocalKeysDimmed provides availability.blocksPresses) {
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            AppTab.Remote -> RemoteScreen(viewModel)
                            AppTab.Picture -> PictureScreen(viewModel)
                            AppTab.Advanced -> AdvancedScreen(viewModel)
                            AppTab.LensStatus -> LensStatusScreen(viewModel)
                            AppTab.Settings -> SettingsScreen(viewModel, connectedIpAddress)
                        }
                    }
                }
            }
            // Inside the scaffold's content, so errors sit above the navigation bar/rail
            // instead of covering it.
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}
