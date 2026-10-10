package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.ASPECT_RATIO_LOCKED_MESSAGE
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.aspectRatioLocked
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.pictureGroupOf
import com.mkonieczki.valerionremote.net.pictureModeLock
import com.mkonieczki.valerionremote.ui.components.BottomScrollFade
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyGridSpacing
import com.mkonieczki.valerionremote.ui.components.LabelledPanelChrome
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey

// POWR first: see RemoteScreen's queries.
internal val PictureQueries = listOf(
    AwolCommands.POWER_QUERY,
    // With SINF, what decides whether aspect ratio is locked (see aspectRatioLocked). Before PICL, so
    // a game sighting pairs the list with this round's input.
    AwolCommands.INPUT_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    // The modes the projector takes right now, under its own names (see PictureModeList.kt).
    AwolCommands.PICTURE_MODE_LIST_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.ASPECT_RATIO_QUERY,
)

// Compact option-key sizing (see AdaptiveSizing.kt's optionKeyHeight/optionKeyLabelSize): the
// four stacked mode panels' chrome comes from Panels.kt's shared constants, and the row count from the
// same column choice and packing ModeGroupPanel's KeyGrid uses, so neither can drift from the
// real layout. CompactLayoutFitTest pins the result to the reference phone sizes.
private val PictureCompactOuterPadding = 16.dp // the compact Column's own padding, both edges
private const val PictureGroupCount = 4

private fun pictureCompactColumns(group: PictureGroup): Int = if (group.modes.size == 4) 4 else 3

/** How many key rows the compact grids render in total, from the same packing KeyGrid uses. Every mode (including "Energy Saving") is a single-column key, so reordering it to last doesn't change the count. */
internal val PictureCompactKeyRows: Int = PictureGroup.entries.sumOf { group ->
    val columns = pictureCompactColumns(group)
    packRows(group.modes.map { 1 }, columns).size
}

// The compact Column's verticalArrangement is Arrangement.SpaceEvenly, which only ever *adds*
// breathing room between the four panels when there's space to spare — it never demands any, so
// it contributes nothing here; assuming otherwise would under-shrink the keys and force a scroll
// that a nominal "spacing" guess would have wrongly promised room for. KeyGridSpacing only covers
// the extra rows a panel needs beyond its first (Energy Saving's own row).
internal val PictureCompactFixedHeight: Float = (
    PictureCompactOuterPadding * 2 +
        LabelledPanelChrome * PictureGroupCount +
        KeyGridSpacing * (PictureCompactKeyRows - PictureGroupCount) +
        // The aspect-ratio panel under the mode panels: a labelled panel around one row that holds
        // the 48dp touch-target minimum, so none of it shrinks with the keys.
        LabelledPanelChrome + AspectRatioRowHeight.dp
    ).value

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val nowPlaying = pictureGroupOf(readings["PICT"], readings["SINF"])
    val aspectLocked = aspectRatioLocked(readings["INPT"], readings["SINF"])
    // Opens while locked too, to show the options; it follows the lock live (keys dim and the line
    // under the title changes), and a tap on a locked key says why instead of sending.
    var aspectSheetOpen by rememberSaveable { mutableStateOf(false) }
    if (aspectSheetOpen) {
        AspectRatioSheet(
            readings, aspectLocked,
            onSend = { viewModel.sendSetting(it) },
            onLockedTap = { viewModel.showLockedSetting(ASPECT_RATIO_LOCKED_MESSAGE) },
            onDismiss = { aspectSheetOpen = false },
        )
    }
    val aspectPanel: @Composable (Modifier) -> Unit = { modifier ->
        AspectRatioPanel(
            readings["ASPR"], aspectLocked,
            onOpen = { aspectSheetOpen = true },
            modifier = modifier,
        )
    }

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
            ModeGroupPanel(viewModel, group, readings, nowPlaying = nowPlaying, wide = wide, compactKeyHeight = keyHeight, compactLabelSize = labelSize)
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
                .padding(if (wide) WidePadding else PictureCompactOuterPadding),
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
                // Full width under the two columns, like Lens on the Advanced tab.
                aspectPanel(Modifier)
            } else {
                PictureGroup.entries.forEach { panel(it) }
                aspectPanel(Modifier)
            }
        }
        // Compact only: a hint that there's more below when the shrunk keys still don't all fit
        // (below the 48dp floor). Wide never scrolls, so it never shows one.
        if (!wide) BottomScrollFade(scrollState)
    }
}

// The group matching what's playing is outlined and tagged; its active mode is lit. Modes the
// projector would refuse (see PictureModeLocks.kt) fade like Advanced's locked keys, and a tap says
// why instead of sending; a group with every mode locked is tagged "Locked". The reading can lag the
// content by a few seconds, so a tap in that gap may show the reason once before the next poll.
@Composable
private fun ModeGroupPanel(
    viewModel: ConnectionViewModel,
    group: PictureGroup,
    readings: Map<String, String>,
    nowPlaying: PictureGroup?,
    wide: Boolean,
    compactKeyHeight: Dp,
    compactLabelSize: TextUnit,
) {
    val columns = if (wide) {
        if (group.modes.size == 4) 2 else 3
    } else {
        pictureCompactColumns(group)
    }
    val playing = group == nowPlaying
    val lockOf = { command: AwolCommand -> pictureModeLock(command, nowPlaying, readings["INPT"]) }
    val allLocked = group.modes.all { lockOf(it) != null }
    RecessedPanel(
        label = group.label,
        tag = when {
            playing -> "● Now playing"
            allLocked -> "Locked"
            else -> null
        },
        highlighted = playing,
    ) {
        KeyGrid(
            group.modes.energySavingLast(),
            columns = columns,
            spacing = if (wide) 10.dp else KeyGridSpacing,
            // A short last row only ever holds "Energy Saving" alone (see energySavingLast()),
            // so centring it lands it in the middle column, under the row above.
            centerLastRow = true,
        ) { command, keyModifier ->
            val baseLabelSize = if (wide) 13f else compactLabelSize.value
            val lock = lockOf(command)
            TextKey(
                command.label,
                { if (lock != null) viewModel.showLockedSetting(lock) else viewModel.sendSetting(command) },
                if (lock != null) keyModifier.alpha(LockedKeyAlpha) else keyModifier,
                active = lock == null && isActive(command, readings),
                height = if (wide) 56.dp else compactKeyHeight,
                fontSize = if (command.label == "Energy Saving") {
                    energySavingLabelSize(baseLabelSize).sp
                } else {
                    baseLabelSize.sp
                },
            )
        }
    }
}
