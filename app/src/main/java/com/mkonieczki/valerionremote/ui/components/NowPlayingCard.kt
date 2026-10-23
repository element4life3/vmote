package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.NowPlaying
import com.mkonieczki.valerionremote.ui.theme.VMote

private val BadgeShape = RoundedCornerShape(8.dp)

/**
 * The Status tab's summary of what's playing, readable from across the room: big format name,
 * refresh rate and picture mode, then the audio format (filled) and picture details (outlined).
 * Idle (no signal, home screen) is the same panel without the accent outline.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NowPlayingCard(nowPlaying: NowPlaying, modifier: Modifier = Modifier) {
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
        Text(
            headline,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = if (playing != null) colors.onBackground else colors.onSurfaceVariant,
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
                playing.audio?.let { Badge(it, filled = true) }
                playing.details.forEach { Badge(it, filled = false) }
            }
        }
    }
}

@Composable
private fun Badge(text: String, filled: Boolean) {
    val colors = VMote.colors
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = if (filled) colors.onSecondary else colors.secondary,
        modifier = Modifier
            .then(
                if (filled) Modifier.background(colors.secondary, BadgeShape)
                else Modifier
                    .background(colors.accent.copy(alpha = 0.12f), BadgeShape)
                    .border(1.dp, colors.accent.copy(alpha = 0.4f), BadgeShape),
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
