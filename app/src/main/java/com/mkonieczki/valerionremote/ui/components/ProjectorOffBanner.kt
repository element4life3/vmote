package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.BannerButton
import com.mkonieczki.valerionremote.ui.BannerButtonAction
import com.mkonieczki.valerionremote.ui.BannerContent
import com.mkonieczki.valerionremote.ui.theme.BannerAmberBottom
import com.mkonieczki.valerionremote.ui.theme.BannerAmberTop
import com.mkonieczki.valerionremote.ui.theme.BannerWarningBottom
import com.mkonieczki.valerionremote.ui.theme.BannerWarningTop
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.OnInk
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

private val BannerShape = RoundedCornerShape(16.dp)
private val BannerIconSize = 34.dp
private val AmberBackground = Brush.verticalGradient(listOf(BannerAmberTop, BannerAmberBottom))
private val WarningBackground = Brush.verticalGradient(listOf(BannerWarningTop, BannerWarningBottom))

/**
 * The "projector is off" banner (docs/superpowers/mockups/2026-09-23-projector-off.html):
 * icon circle, bold title + small subtitle, and an optional button. [content] carries the text and
 * whether this is the reddish warning variant (WakeFailed/WakeFailedNoMac, using the theme's error
 * colour); [button] is null on the Remote tab (see BannerContent.bannerButton) and for states with
 * no action (NoNetwork, Waking).
 */
@Composable
fun ProjectorOffBanner(
    content: BannerContent,
    button: BannerButton?,
    onButtonClick: (BannerButtonAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (content.warning) MaterialTheme.colorScheme.error else LampOrange
    val background = if (content.warning) WarningBackground else AmberBackground
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BannerShape)
            .background(background)
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), BannerShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.size(BannerIconSize).clip(CircleShape).background(accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            if (content.spinner) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = accent, strokeWidth = 2.5.dp)
            } else {
                Icon(
                    if (content.warning) KeyIcons.Warning else KeyIcons.Power,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                // Announces itself to TalkBack whenever the banner appears or its text changes
                // (e.g. Off -> Waking -> Wake failed), instead of relying on the user to notice a
                // silent visual change; mergeDescendants reads the title and subtitle as one
                // utterance rather than two separate announcements.
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(content.title, style = MaterialTheme.typography.titleSmall, color = OnInk)
            Text(content.subtitle, style = MaterialTheme.typography.bodySmall, color = OnInkVariant)
        }
        if (button != null) {
            BannerButtonKey(button, content.warning, onClick = { onButtonClick(button.action) })
        }
    }
}

// The Power-tone, icon-plus-label button (Off's "Power On"); a plain rubber-tone, text-only key
// for anything that isn't a fresh Power On (WakeFailed's "Try again", WakeFailedNoMac's "Open
// Status") — pressing either of those doesn't, by itself, guarantee the projector will respond.
@Composable
private fun BannerButtonKey(button: BannerButton, warning: Boolean, onClick: () -> Unit) {
    val isPowerOn = !warning && button.action == BannerButtonAction.PowerOn
    RubberKey(
        onClick = onClick,
        modifier = Modifier.height(40.dp),
        tone = if (isPowerOn) KeyTone.Power else KeyTone.Rubber,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPowerOn) {
                Icon(KeyIcons.Power, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(button.label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), maxLines = 1)
        }
    }
}
