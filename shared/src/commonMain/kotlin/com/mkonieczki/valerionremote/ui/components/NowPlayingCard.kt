package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.NowPlaying
import com.mkonieczki.valerionremote.ui.theme.VMote
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp

private val BadgeShape = RoundedCornerShape(8.dp)

/**
 * The Status tab's summary of what's playing, readable from across the room: big format name,
 * refresh rate and picture mode, then the audio format and picture details as outlined badges.
 * The headline glows like the readings below it rather than white, which lit up a dark room
 * (user, 2026-10-23). Idle (no signal, home screen) is the same panel without the accent outline.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NowPlayingCard(nowPlaying: NowPlaying, modifier: Modifier = Modifier) {
    val colors = VMote.colors
    val playing = nowPlaying as? NowPlaying.Playing
    val headline = when (nowPlaying) {
        is NowPlaying.Playing -> nowPlaying.headline
        is NowPlaying.Idle -> nowPlaying.headline
    }
    val subtitle = when (nowPlaying) {
        is NowPlaying.Playing -> nowPlaying.subtitle
        is NowPlaying.Idle -> nowPlaying.subtitle
    }
    RecessedPanel(modifier = modifier.semantics(mergeDescendants = true) {}, label = "Now playing", highlighted = playing != null) {
        // One line, shrinking to fit: "3840×1606 Dolby Vision" wrapped onto a second line on an
        // iPhone 13, which made the Status tab a line too tall to fit without scrolling.
        val headlineStyle = MaterialTheme.typography.headlineMedium.copy(
            fontWeight = FontWeight.Bold,
            shadow = if (playing != null) Shadow(color = colors.accent.copy(alpha = 0.35f), blurRadius = 12f) else null,
            color = if (playing != null) colors.secondary else colors.onSurfaceVariant,
        )
        BasicText(
            headline,
            style = headlineStyle,
            maxLines = 1,
            // No ellipsis: with one, the text always "fits" and never shrinks.
            autoSize = TextAutoSize.StepBased(minFontSize = HeadlineShrinkMinSize, maxFontSize = headlineStyle.fontSize, stepSize = 0.5.sp),
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        if (playing != null && (playing.audio != null || playing.details.isNotEmpty())) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp),
            ) {
                (listOfNotNull(playing.audio) + playing.details).forEach { Badge(it) }
            }
        }
    }
}

// The smallest the headline shrinks to (from 28sp) to stay on one line.
private val HeadlineShrinkMinSize = 16.sp

@Composable
private fun Badge(text: String) {
    val colors = VMote.colors
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = colors.secondary,
        modifier = Modifier
            .border(1.dp, colors.accent.copy(alpha = 0.3f), BadgeShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
