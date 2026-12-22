package com.mkonieczki.valerionremote

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mkonieczki.valerionremote.net.VolumeKeysAction
import com.mkonieczki.valerionremote.net.volumeKeysAction
import com.mkonieczki.valerionremote.ui.ConnectionUiState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import com.mkonieczki.valerionremote.ui.AndroidPlatformUi
import com.mkonieczki.valerionremote.ui.AppRoot
import com.mkonieczki.valerionremote.ui.LocalNetworkGate
import com.mkonieczki.valerionremote.ui.LocalPlatformUi
import com.mkonieczki.valerionremote.ui.ConnectionViewModel
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.ui.theme.LauncherIcons
import com.mkonieczki.valerionremote.ui.theme.ValerionRemoteTheme

class RemoteActivity : ComponentActivity() {
    private val connectionViewModel: ConnectionViewModel by viewModels {
        viewModelFactory { initializer { ConnectionViewModel(AndroidProjectorPlatform(application)) } }
    }

    private val platformUi by lazy { AndroidPlatformUi(this) }

    // The phone volume button VMote took over (see onKeyDown), so its release goes to the
    // projector too, and a button it didn't take is left alone.
    private var heldVolumeKey: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, so the system bars get light icons regardless of the
        // phone's own light/dark setting (the default would follow the system and could
        // draw dark icons on the dark background).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Development only (debug builds): `am start ... --es vmote_test_banners LensStatus:360` shows
        // every banner at that width instead of the app (ui/BannerGallery.kt).
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            com.mkonieczki.valerionremote.ui.bannerGalleryForTesting = intent.getStringExtra("vmote_test_banners")
        }
        setContent {
            // Nothing is drawn until the saved theme is read (the window background shows), so
            // the app never flashes Cinema before switching to the user's theme.
            val theme by connectionViewModel.appTheme.collectAsState()
            theme?.let { current ->
                ValerionRemoteTheme(current) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        CompositionLocalProvider(LocalPlatformUi provides platformUi) {
                            LocalNetworkGate { AppRoot(connectionViewModel) }
                        }
                    }
                }
            }
        }
        // Settings → Device volume buttons → Also in the background. Decided only while VMote is on
        // screen: Android doesn't let a background app start the service (VolumeKeysService
        // stops itself once the projector is in standby).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    connectionViewModel.volumeKeysInBackground,
                    connectionViewModel.uiState,
                    connectionViewModel.availability,
                    VolumeKeys.stoppedByUser,
                ) { enabled, state, availability, stopped ->
                    volumeKeysAction(enabled, state is ConnectionUiState.Connected, availability, stopped)
                }.collect { action ->
                    when (action) {
                        VolumeKeysAction.Start -> if (!VolumeKeys.running.value) VolumeKeys.start(this@RemoteActivity)
                        VolumeKeysAction.Stop -> if (VolumeKeys.running.value) VolumeKeys.stop(this@RemoteActivity)
                        VolumeKeysAction.Leave -> Unit
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        VolumeKeys.appVisible.value = true
        // Stop in the notification lasts until VMote is opened again.
        VolumeKeys.stoppedByUser.value = false
    }

    // While VMote is open and the projector is on, the phone's volume buttons change the
    // projector's volume instead of the phone's, repeating while held like the on-screen VOL keys
    // (Denon/Marantz-style). Off or out of reach, they change the phone's volume as usual.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val command = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> AwolCommands.VOLUME_UP
            KeyEvent.KEYCODE_VOLUME_DOWN -> AwolCommands.VOLUME_DOWN
            else -> null
        }
        if (command != null && (heldVolumeKey == keyCode || connectionViewModel.volumeButtonsControlProjector)) {
            // Android's own key repeats are swallowed: KeyRepeater paces the repeats itself.
            if (event.repeatCount == 0 && heldVolumeKey != keyCode) {
                heldVolumeKey = keyCode
                connectionViewModel.pressAndHold(command)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == heldVolumeKey) {
            heldVolumeKey = null
            connectionViewModel.releaseHeldKey()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    // The launcher icon follows the theme, swapped only once the user has left the app: doing it
    // while they're in it can close the app on some launchers.
    override fun onStop() {
        super.onStop()
        // A rotation or fold isn't leaving.
        if (!isChangingConfigurations) {
            VolumeKeys.appVisible.value = false
            if (VolumeKeys.running.value) connectionViewModel.closeSessionForBackground()
        }
        val theme = connectionViewModel.appTheme.value
        if (LauncherIcons.shouldSwapIcons(isChangingConfigurations, theme)) {
            LauncherIcons.apply(this, theme!!)
        }
    }

    // Leaving the app mid-press never sends its key-up here: let go so the repeat stops.
    override fun onPause() {
        super.onPause()
        if (heldVolumeKey != null) {
            heldVolumeKey = null
            connectionViewModel.releaseHeldKey()
        }
    }
}
