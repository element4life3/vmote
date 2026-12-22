package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.ProjectorAvailability
import com.mkonieczki.valerionremote.ui.components.ProjectorOffBanner

/**
 * Development only: "<tab>:<width in dp>" (e.g. "LensStatus:360") shows [BannerGallery] instead of
 * the app, so every banner can be checked for cut-off text at a phone's width without driving the
 * projector into each state. Set from a launch setting; never in a real install.
 */
var bannerGalleryForTesting: String? = null

/** Every banner state as [tab] shows it, each drawn [widthDp] wide like a screen that wide. */
@Composable
fun BannerGallery(spec: String) {
    val tab = AppTab.entries.firstOrNull { it.name.equals(spec.substringBefore(':'), ignoreCase = true) } ?: AppTab.Remote
    val widthDp = spec.substringAfter(':', "").toIntOrNull() ?: 360
    val states = listOf(
        ProjectorAvailability.Off to false,
        ProjectorAvailability.Off to true,
        ProjectorAvailability.NoNetwork to false,
        ProjectorAvailability.Waking to false,
        ProjectorAvailability.WakeFailed to false,
        ProjectorAvailability.WakeFailed to true,
        ProjectorAvailability.CodeNeeded to false,
        ProjectorAvailability.CodeWrong to false,
        ProjectorAvailability.Busy to false,
    )
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Text(
            "${tab.label} tab, ${widthDp}dp wide",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp),
        )
        states.forEach { (availability, refused) ->
            val content = bannerContent(availability, refused) ?: return@forEach
            ProjectorOffBanner(
                content = content,
                button = bannerButton(availability, tab),
                onButtonClick = {},
                // The side padding MainTabsScaffold gives the banner on a phone; less above and below, to fit them all.
                modifier = Modifier.width(widthDp.dp).padding(start = 12.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
                onHelp = bannerHelpTopic(availability, refused)?.let { {} },
            )
        }
    }
}
