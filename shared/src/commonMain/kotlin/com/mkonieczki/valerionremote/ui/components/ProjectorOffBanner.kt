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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.BannerButton
import com.mkonieczki.valerionremote.ui.BannerButtonAction
import com.mkonieczki.valerionremote.ui.BannerContent
import com.mkonieczki.valerionremote.ui.MinTouchTarget
import com.mkonieczki.valerionremote.ui.theme.BannerWarningBottom
import com.mkonieczki.valerionremote.ui.theme.BannerWarningTop
import com.mkonieczki.valerionremote.ui.theme.VMote

private val BannerShape = RoundedCornerShape(16.dp)
private val BannerIconSize = 34.dp
// The button's own drawn height (see BannerButtonKey below).
private val BannerButtonHeight = 40.dp
// Every RubberKey — including the banner's button — pads itself out to Material's 48dp minimum
// touch target (minimumInteractiveComponentSize), so the content row can never be shorter than
// that when a button is shown; the fixed height below never drops under it.
private val BannerContentMinHeight = MinTouchTarget.dp
// The banner shows at most this many subtitle lines; its fixed height is sized to fit them.
private const val BannerSubtitleMaxLines = 2

/**
 * The "projector is off" banner (docs/superpowers/mockups/2026-09-23-projector-off.html):
 * icon circle, bold title + small subtitle, and an optional button. [content] carries the text and
 * whether this is the reddish warning variant (WakeFailed/CodeNeeded/CodeWrong, using the theme's
 * error colour); [button] is null on the Remote tab (see BannerContent.bannerButton) and for
 * states with no action (NoNetwork, Waking).
 *
 * The banner is one fixed height in every state, on every tab, with or without a button: room for
 * a one-line title and a [BannerSubtitleMaxLines]-line subtitle (never under the button's touch
 * target). The height comes from measuring placeholder text in the banner's styles, so it follows
 * the user's font size but never the text actually shown. Text that would need more room is ellipsized rather than
 * growing the banner, and with no button the text takes the full width.
 * [Alignment.CenterVertically] centres the icon, text and button within that height.
 */
@Composable
fun ProjectorOffBanner(
    content: BannerContent,
    button: BannerButton?,
    onButtonClick: (BannerButtonAction) -> Unit,
    modifier: Modifier = Modifier,
    // Opens the help page at this state's section; null for the states that need no help. The
    // help key takes the icon's place.
    onHelp: (() -> Unit)? = null,
) {
    val colors = VMote.colors
    val accent = if (content.warning) MaterialTheme.colorScheme.error else colors.accent
    val background = if (content.warning) {
        Brush.verticalGradient(listOf(BannerWarningTop, BannerWarningBottom))
    } else {
        Brush.verticalGradient(listOf(colors.bannerAmberTop, colors.bannerAmberBottom))
    }
    val titleStyle = MaterialTheme.typography.titleSmall
    val subtitleStyle = MaterialTheme.typography.bodySmall
    // Measured, not summed from lineHeight: a laid-out Text comes out a little taller than its line
    // heights, and a height sized from them alone left no room for the subtitle's second line.
    val textMeasurer = rememberTextMeasurer()
    val contentHeight = with(LocalDensity.current) {
        val titleHeight = textMeasurer.measure("A", titleStyle).size.height
        val subtitleHeight = textMeasurer.measure(List(BannerSubtitleMaxLines) { "A" }.joinToString("\n"), subtitleStyle).size.height
        maxOf((titleHeight + subtitleHeight).toDp(), BannerContentMinHeight)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BannerShape)
            .background(background)
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), BannerShape)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .height(contentHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onHelp != null) {
            // The help key stands where the icon was, so the text keeps the width it had without
            // it: beside a Power On key there's no room for a third thing (iPhone 13, 2026-12-22:
            // a key at the far end cut "…AWOL Link is turned off" short). Its touch target is the
            // usual 48dp, but it's laid out as wide as the icon, spilling evenly into the banner's
            // padding and the gap.
            Box(
                Modifier.layout { measurable, constraints ->
                    val key = measurable.measure(constraints.copy(minWidth = 0))
                    val width = BannerIconSize.roundToPx()
                    layout(width, key.height) { key.placeRelative((width - key.width) / 2, 0) }
                },
            ) {
                RubberKey(
                    onClick = onHelp,
                    modifier = Modifier.size(BannerIconSize),
                    shape = CircleShape,
                    contentDescription = "Get help with this",
                ) {
                    Text("?", style = MaterialTheme.typography.titleSmall, color = accent)
                }
            }
        } else Box(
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
            Text(content.title, style = titleStyle, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                content.subtitle,
                style = subtitleStyle,
                color = colors.onSurfaceVariant,
                maxLines = BannerSubtitleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (button != null) {
            BannerButtonKey(button, content.warning, onClick = { onButtonClick(button.action) })
        }
    }
}

// The Power-tone, icon-plus-label button (Off's "Power On"); a plain rubber-tone, text-only key
// for anything that isn't a fresh Power On (WakeFailed's "Try again", the code states' "Enter
// code") — pressing either of those doesn't, by itself, guarantee the projector will respond.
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
