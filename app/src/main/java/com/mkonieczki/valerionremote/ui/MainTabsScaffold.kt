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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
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
private class MutableRef<T>(var value: T)

/**
 * The banner's rough total height (icon circle/title/subtitle/button, its own internal padding,
 * and the margin above/below it) — for CompactLayoutFitTest to size the compact Remote's
 * available height around when the banner is up, alongside `SystemAndTabBarChrome`.
 *
 * The banner reserves the same width for its trailing button slot on every tab and in every state
 * (see ProjectorOffBanner's `BannerTrailingSlotWidth`), and floors its content at the same minimum
 * height (`BannerContentMinHeight`) whether or not a button is actually shown — so a given state's
 * title/subtitle wraps, and so renders, at the same height on every tab. Measured via
 * `adb shell uiautomator dump` on the emulator (1080x2424, density 390) while showing
 * WakeFailedNoMac's two-line subtitle — the tallest banner state, and so the right one to size a
 * fit test around, confirmed identical on Status, Remote and Advanced: outer bounds y:[152,367],
 * i.e. 215px / (390/160 dpi-per-dp) ≈ 88dp. One-line-subtitle states (Off, NoNetwork, Waking, and
 * WakeFailed when its subtitle fits on one line) come out a few dp shorter, but identically so on
 * every tab.
 */
internal const val BannerHeight = 88f

enum class AppTab(val label: String) {
    Remote("Remote"),
    Picture("Picture"),
    Advanced("Advanced"),
    // Short: the label has to fit the navigation rail's width on the unfolded screen, where
    // "Lens & Status" was clipped at the left edge.
    LensStatus("Status"),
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

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val tint = if (selected) selectedTint else unselectedTint
                item(
                    selected = selected,
                    onClick = { selectedTab = tab },
                    icon = {
                        when (tab) {
                            AppTab.Remote -> RemoteIcon(tint)
                            AppTab.Picture -> PictureIcon(tint)
                            AppTab.Advanced -> AdvancedIcon(tint)
                            AppTab.LensStatus -> LensStatusIcon(tint)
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
                                    BannerButtonAction.PowerOn -> viewModel.powerOn()
                                    BannerButtonAction.OpenStatus -> selectedTab = AppTab.LensStatus
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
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
                            AppTab.LensStatus -> LensStatusScreen(viewModel, connectedIpAddress)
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
