package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

enum class AppTab(val label: String) {
    Remote("Remote"),
    Picture("Picture"),
    Advanced("Advanced"),
    LensStatus("Lens & Status"),
}

@Composable
fun MainTabsScaffold(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    // rememberSaveable, not remember: folding or unfolding the device is a configuration
    // change that recreates the activity, and plain remember would drop the user back to
    // the Remote tab on every fold — during the exact interaction this app is built for.
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Remote) }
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
            when (selectedTab) {
                AppTab.Remote -> RemoteScreen(viewModel)
                AppTab.Picture -> PictureScreen(viewModel)
                AppTab.Advanced -> AdvancedScreen(viewModel)
                AppTab.LensStatus -> LensStatusScreen(viewModel, connectedIpAddress)
            }
        }
    }
}
