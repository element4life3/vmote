package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.pictureGroupOf
import com.mkonieczki.valerionremote.ui.components.BottomScrollFade
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey

private val PictureQueries = listOf(AwolCommands.PICTURE_MODE_QUERY, AwolCommands.SIGNAL_INFO_QUERY)

// Compact option-key sizing (see AdaptiveSizing.kt's optionKeyHeight/optionKeyLabelSize): every
// number below mirrors what ModeGroupPanel actually draws for the four stacked panels, so the
// fixed-height estimate can't quietly drift from the real layout.
private val PictureCompactOuterPadding = 16.dp // the Column's own .padding(16.dp), both edges
private val PicturePanelPadding = 10.dp // RecessedPanel's internal .padding(10.dp), both edges
private val PicturePanelLabelGap = 8.dp // RecessedPanel's spacedBy(8.dp) between label and content
private val PicturePanelLabelHeight = 16.dp // PanelLabel's rendered row height (labelSmall's 16sp line height)
private val PictureRowGap = 7.dp // KeyGrid's compact spacing between a panel's own key rows
private const val PictureGroupCount = 4

private fun pictureCompactColumns(group: PictureGroup): Int = if (group.modes.size == 4) 4 else 3

/** How many key rows the compact grids render in total, from the same packing KeyGrid uses. */
private val PictureCompactKeyRows: Int = PictureGroup.entries.sumOf { group ->
    val columns = pictureCompactColumns(group)
    val spans = group.modes.energySavingLast().map { if (it.label == "Energy Saving") columns else 1 }
    packRows(spans, columns).size
}

// The compact Column's verticalArrangement is Arrangement.SpaceEvenly, which only ever *adds*
// breathing room between the four panels when there's space to spare — it never demands any, so
// it contributes nothing here; assuming otherwise would under-shrink the keys and force a scroll
// that a nominal "spacing" guess would have wrongly promised room for. PictureRowGap only covers
// the extra rows a panel needs beyond its first (Energy Saving's own row).
private val PictureCompactFixedHeight: Float = (
    PictureCompactOuterPadding * 2 +
        (PicturePanelPadding * 2 + PicturePanelLabelGap + PicturePanelLabelHeight) * PictureGroupCount +
        PictureRowGap * (PictureCompactKeyRows - PictureGroupCount)
    ).value

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val nowPlaying = pictureGroupOf(readings["PICT"], readings["SINF"])

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = optionKeyHeight(
            availableHeight = maxHeight.value,
            fixedHeight = PictureCompactFixedHeight,
            keyRows = PictureCompactKeyRows,
        ).dp
        val labelSize = optionKeyLabelSize(keyHeight.value).sp
        val panel: @Composable (PictureGroup) -> Unit = { group ->
            ModeGroupPanel(viewModel, group, readings, playing = group == nowPlaying, wide = wide, compactKeyHeight = keyHeight, compactLabelSize = labelSize)
        }
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                // Folded, there are four stacked panels to spread across tall screens like the
                // Fold's cover screen, so the content is stretched to fill (still scrolls
                // normally when taller than that); unfolded, the two-column block stays
                // top-aligned instead of floating in the middle of the inner screen.
                .then(if (wide) Modifier else Modifier.heightIn(min = maxHeight))
                .padding(if (wide) 20.dp else PictureCompactOuterPadding),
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
        // Compact only: a hint that there's more below when the shrunk keys still don't all fit
        // (below the 40dp floor). Wide never scrolls, so it never shows one.
        if (!wide) BottomScrollFade(scrollState)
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
    compactKeyHeight: Dp,
    compactLabelSize: TextUnit,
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
                height = if (wide) 56.dp else compactKeyHeight,
                fontSize = if (wide) 13.sp else compactLabelSize,
            )
        }
    }
}
