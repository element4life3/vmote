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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.mkonieczki.valerionremote.ui.MinTouchTarget
import com.mkonieczki.valerionremote.ui.theme.BannerAmberBottom
import com.mkonieczki.valerionremote.ui.theme.BannerAmberTop
import com.mkonieczki.valerionremote.ui.theme.BannerWarningBottom
import com.mkonieczki.valerionremote.ui.theme.BannerWarningTop
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.OnInk
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

private val BannerShape = RoundedCornerShape(16.dp)
private val BannerIconSize = 34.dp
// The button's own drawn height (see BannerButtonKey below).
private val BannerButtonHeight = 40.dp
// Every RubberKey — including the banner's button — pads itself out to Material's 48dp minimum
// touch target (minimumInteractiveComponentSize), so a WITH-button banner actually occupies 48dp
// of Row height even though the button only draws at BannerButtonHeight (40dp). Flooring the
// banner's content row at that same 48dp, not at 40dp, is what actually makes a no-button state
// (Remote's Off/WakeFailed) match a with-button one — flooring at 40dp alone left the no-button
// banner a few dp shorter, since nothing in it hits the touch-target floor.
private val BannerContentMinHeight = MinTouchTarget.dp
// A fixed-width slot for the trailing button, reserved whether or not [button] is actually shown
// (and however wide its own label happens to be — "Power On" is the widest of the three at about
// 115dp; this leaves headroom). Without this, the text column's available width — and so how many
// lines its subtitle wraps to, and so the banner's height — depended on both the tab (a button
// takes space; Remote's Off/WakeFailed don't show one) and the label (different labels are
// different widths). That was the actual cause of WakeFailedNoMac coming out visibly taller on
// Remote/Advanced (button present, subtitle wraps to 2 lines) than on Status (no button there —
// see BannerContent.bannerButton — subtitle fits on 1 line): same text, different available width,
// different wrap. Reserving one constant width for every banner, on every tab, in every state,
// means the same [content] always wraps the same way and so is always the same height everywhere.
private val BannerTrailingSlotWidth = 128.dp
private val AmberBackground = Brush.verticalGradient(listOf(BannerAmberTop, BannerAmberBottom))
private val WarningBackground = Brush.verticalGradient(listOf(BannerWarningTop, BannerWarningBottom))

/**
 * The "projector is off" banner (docs/superpowers/mockups/2026-09-23-projector-off.html):
 * icon circle, bold title + small subtitle, and an optional button. [content] carries the text and
 * whether this is the reddish warning variant (WakeFailed/WakeFailedNoMac, using the theme's error
 * colour); [button] is null on the Remote tab (see BannerContent.bannerButton) and for states with
 * no action (NoNetwork, Waking).
 *
 * The content row is held to at least [BannerContentMinHeight], and the trailing button — or the
 * empty space where it would go — is always [BannerTrailingSlotWidth] wide, regardless of whether
 * [button] is present or which label it has. Together these mean the same [content] renders at
 * exactly the same height on every tab: a state with a two-line subtitle (WakeFailedNoMac) is
 * taller than the floor, but taller identically everywhere, not just on the tabs with a button.
 * [Alignment.CenterVertically] then centres the icon, text and button within that height, and the
 * button is end-aligned within its slot so it still sits flush against the banner's edge.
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
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .heightIn(min = BannerContentMinHeight),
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
        Box(modifier = Modifier.width(BannerTrailingSlotWidth), contentAlignment = Alignment.CenterEnd) {
            if (button != null) {
                BannerButtonKey(button, content.warning, onClick = { onButtonClick(button.action) })
            }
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
        modifier = Modifier.height(BannerButtonHeight),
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
