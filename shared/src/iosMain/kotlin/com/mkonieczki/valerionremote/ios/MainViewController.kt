@file:OptIn(ExperimentalForeignApi::class)

package com.mkonieczki.valerionremote.ios

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.mkonieczki.valerionremote.ui.AppRoot
import com.mkonieczki.valerionremote.ui.ConnectionViewModel
import com.mkonieczki.valerionremote.ui.LocalPlatformUi
import com.mkonieczki.valerionremote.ui.startTabForTesting
import com.mkonieczki.valerionremote.ui.theme.ValerionRemoteTheme
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.UIKit.UIViewController
import platform.posix.getenv

// One for the app's life, like Android's activity-scoped view model across rotations.
private val viewModel by lazy {
    ConnectionViewModel(IosProjectorPlatform()).also { vm ->
        // Development only: `SIMCTL_CHILD_VMOTE_TEST_IP=127.0.0.1 xcrun simctl launch ...` connects
        // straight to that address (the Mac's stand-in projector), since the Simulator can't be tapped
        // from a script. Never set in a real install.
        getenv("VMOTE_TEST_IP")?.toKString()?.takeIf { it.isNotBlank() }?.let(vm::connectTo)
        // Likewise `SIMCTL_CHILD_VMOTE_TEST_TAB=Status` opens on that tab.
        startTabForTesting = getenv("VMOTE_TEST_TAB")?.toKString()?.takeIf { it.isNotBlank() }
        // And `SIMCTL_CHILD_VMOTE_TEST_BANNERS=LensStatus:390` shows every banner at that width
        // instead of the app (ui/BannerGallery.kt).
        com.mkonieczki.valerionremote.ui.bannerGalleryForTesting = getenv("VMOTE_TEST_BANNERS")?.toKString()?.takeIf { it.isNotBlank() }
    }
}
private val platformUi = IosPlatformUi()

/** The iPhone app's one screen: VMote, as RemoteActivity shows it on Android. Called from Swift. */
fun MainViewController(): UIViewController = ComposeUIViewController {
    // Nothing is drawn until the saved theme is read, so the app never flashes Cinema first.
    val theme by viewModel.appTheme.collectAsState()
    theme?.let { current ->
        ValerionRemoteTheme(current) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                CompositionLocalProvider(LocalPlatformUi provides platformUi) {
                    AppRoot(viewModel)
                }
            }
        }
    }
}
