package com.mkonieczki.valerionremote.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mkonieczki.valerionremote.ui.components.PanelNoteBottomPadding
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.theme.VMote
import kotlinx.coroutines.delay

private const val VOLUME_KEYS_OFF_NOTE =
    "While VMote is on screen, your phone's volume buttons change the projector's volume. Turn this on to keep them working while you use other apps or the screen is locked."
private const val VOLUME_KEYS_ON_NOTE =
    "A notification shows while the buttons control the projector. They go back to your phone when the projector is in standby, or when you tap Stop in the notification."
private const val VOLUME_KEYS_SLIDER_NOTE =
    "Dragging your phone's volume slider only works with the projector's built-in speakers. The buttons work with a receiver or soundbar too."

// Show me: wait for the tab change to land before scrolling, then keep the outline long enough to find.
private const val SPOTLIGHT_SETTLE_MS = 350L
private const val SPOTLIGHT_MS = 2_500L
private val SPOTLIGHT_ROOM_BELOW = 160.dp

/**
 * The Settings tab's Phone volume buttons box (VolumeKeysService). [spotlight]: What's new's Show me
 * sent the user here, so it scrolls into view and is outlined for a moment.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VolumeKeysPanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier, spotlight: Boolean = false) {
    val bringIntoView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val roomBelow = with(LocalDensity.current) { SPOTLIGHT_ROOM_BELOW.toPx() }
    LaunchedEffect(spotlight) {
        if (!spotlight) return@LaunchedEffect
        delay(SPOTLIGHT_SETTLE_MS)
        // Asks for room below the box too, so it sits clear of the bottom bar instead of under it.
        bringIntoView.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + roomBelow))
        delay(SPOTLIGHT_MS)
        viewModel.settingsSpotShown()
    }
    val colors = VMote.colors
    val context = LocalContext.current
    val enabled by viewModel.volumeKeysInBackground.collectAsState()
    // The notification is how it's stopped, so ask to show it. A no still turns it on: Android
    // then lists it under active apps instead.
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.setVolumeKeysInBackground(true)
    }
    val turnOn = {
        val needsAsking = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsking) askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else viewModel.setVolumeKeysInBackground(true)
    }
    RecessedPanel(modifier = modifier.bringIntoViewRequester(bringIntoView).onSizeChanged { size = it }, label = "Phone volume buttons", highlighted = spotlight) {
        Column(Modifier.padding(bottom = PanelNoteBottomPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Also in the background", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = { if (it) turnOn() else viewModel.setVolumeKeysInBackground(false) },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                )
            }
            Text(
                if (enabled) VOLUME_KEYS_ON_NOTE else VOLUME_KEYS_OFF_NOTE,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (enabled) {
                Text(VOLUME_KEYS_SLIDER_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}
