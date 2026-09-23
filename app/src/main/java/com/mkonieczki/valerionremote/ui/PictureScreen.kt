package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.pictureGroupOf
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey

private val PictureQueries = listOf(AwolCommands.PICTURE_MODE_QUERY, AwolCommands.SIGNAL_INFO_QUERY)

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val nowPlaying = pictureGroupOf(readings["PICT"], readings["SINF"])

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val panel: @Composable (PictureGroup) -> Unit = { group ->
            ModeGroupPanel(viewModel, group, readings, playing = group == nowPlaying, wide = wide)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Folded, there are four stacked panels to spread across tall screens like the
                // Fold's cover screen, so the content is stretched to fill (still scrolls
                // normally when taller than that); unfolded, the two-column block stays
                // top-aligned instead of floating in the middle of the inner screen.
                .then(if (wide) Modifier else Modifier.heightIn(min = maxHeight))
                .padding(if (wide) 20.dp else 16.dp),
            verticalArrangement = if (wide) Arrangement.spacedBy(14.dp) else Arrangement.SpaceEvenly,
        ) {
            if (wide) {
                // Two columns so every group is visible at once on the inner screen.
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        panel(PictureGroup.SDR)
                        panel(PictureGroup.HDR10_PLUS)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        panel(PictureGroup.HDR)
                        panel(PictureGroup.DOLBY_VISION)
                    }
                }
            } else {
                PictureGroup.entries.forEach { panel(it) }
            }
        }
    }
}

// The group matching what's playing is outlined and tagged; its active mode is lit. Every group
// stays pressable, since the reading can lag the content by a few seconds.
@Composable
private fun ModeGroupPanel(
    viewModel: ConnectionViewModel,
    group: PictureGroup,
    readings: Map<String, String>,
    playing: Boolean,
    wide: Boolean,
) {
    val fourModes = group.modes.size == 4
    val columns = when {
        wide && fourModes -> 2
        fourModes -> 4
        else -> 3
    }
    RecessedPanel(
        label = group.label,
        tag = if (playing) "● Now playing" else null,
        highlighted = playing,
    ) {
        KeyGrid(
            group.modes.energySavingLast(),
            columns = columns,
            span = { if (it.label == "Energy Saving") columns else 1 },
            spacing = if (wide) 10.dp else 7.dp,
        ) { command, keyModifier ->
            TextKey(
                command.label,
                { viewModel.sendSetting(command) },
                keyModifier,
                active = isActive(command, readings),
                height = if (wide) 56.dp else 34.dp,
            )
        }
    }
}
