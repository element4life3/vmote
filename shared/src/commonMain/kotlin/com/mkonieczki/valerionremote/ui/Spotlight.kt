package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// What's new's Show me sent the user to a box in Settings: wait for the tab to settle, scroll the box
// into view, keep it outlined for a moment (the box draws that itself), then tell the view model.
private const val SPOTLIGHT_SETTLE_MS = 350L
private const val SPOTLIGHT_MS = 2_500L
// Room asked for below the box too, so it sits clear of the bottom bar instead of under it.
private val SPOTLIGHT_ROOM_BELOW = 160.dp

/** Scrolls this box into view while [active], then calls [onShown] (ConnectionViewModel.settingsSpotShown). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.spotlight(active: Boolean, onShown: () -> Unit): Modifier {
    val bringIntoView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val roomBelow = with(LocalDensity.current) { SPOTLIGHT_ROOM_BELOW.toPx() }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        delay(SPOTLIGHT_SETTLE_MS)
        bringIntoView.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + roomBelow))
        delay(SPOTLIGHT_MS)
        onShown()
    }
    return bringIntoViewRequester(bringIntoView).onSizeChanged { size = it }
}
