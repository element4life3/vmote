package com.mkonieczki.valerionremote.ui

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * False when the system's "Remove animations" accessibility setting is on. That setting drives
 * ANIMATOR_DURATION_SCALE to 0 (also TRANSITION_ and WINDOW_ANIMATION_SCALE, but this app has no
 * transitions/window animations of its own to skip), so a decorative loop like the Remote tab's
 * pulsing Power key can render statically instead of animating regardless. Read once per
 * composition rather than observed, like the rest of the app's layout constants.
 */
@Composable
fun animationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}
