package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.ASPECT_RATIO_LOCKED_MESSAGE
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.GAME_HINT
import com.mkonieczki.valerionremote.net.PicturePanel
import com.mkonieczki.valerionremote.net.aspectRatioLocked
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.picturePanelOf
import com.mkonieczki.valerionremote.net.panelToShow
import com.mkonieczki.valerionremote.net.showsGameHint
import com.mkonieczki.valerionremote.ui.components.BottomScrollFade
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyGridSpacing
import com.mkonieczki.valerionremote.ui.components.LabelledPanelChrome
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.PanelContentGap
import com.mkonieczki.valerionremote.ui.components.PanelLabelHeight
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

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

// Shows only the playing format's modes (see PictureModeList.kt), then aspect ratio below, folded
// and unfolded alike (spec 2026-10-09, mockup "Aspect ratio below"). Keys stay at the 48dp touch
// target folded (56dp unfolded); a short phone scrolls, with the scroll fade.
private val PicturePadding = 16.dp
private val PictureGap = 12.dp
private const val PictureKeyHeight = 48f
private const val PictureHintHeight = 20f
private const val PictureLineHeight = 18f
private const val PictureMaxModeRows = 3 // 8 modes in 3 columns

/** The tallest compact content: the longest mode list with the game line, and a locked aspect card. */
internal val PictureTabCompactHeight: Float = run {
    val gap = PanelContentGap.value
    val modeGrid = PictureMaxModeRows * PictureKeyHeight + (PictureMaxModeRows - 1) * KeyGridSpacing.value
    val modeCard = LabelledPanelChrome.value + PictureLineHeight + gap + modeGrid + gap + PictureLineHeight
    val ratioGrid = 2 * PictureKeyHeight + KeyGridSpacing.value
    val aspectCard = LabelledPanelChrome.value + PictureLineHeight + gap + ratioGrid + gap + PanelLabelHeight.value + gap + PictureKeyHeight
    PicturePadding.value * 2 + PictureHintHeight + PictureGap.value * 2 + modeCard + aspectCard
}

/**
 * The picture card to show: the one [picturePanelOf] gives, but the last one stays (see
 * [panelToShow]) while a round's readings are still arriving, and goes when the projector isn't on.
 */
@Composable
internal fun rememberShownPanel(readings: Map<String, String>): PicturePanel? {
    val powerOn = readings["POWR"]?.trim() == "1"
    var last by remember { mutableStateOf<PicturePanel?>(null) }
    val panel = panelToShow(picturePanelOf(readings), last, powerOn)
    LaunchedEffect(panel, powerOn) { last = if (powerOn) panel else null }
    return panel
}

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val sightings by viewModel.gameSightings.collectAsState()
    val panel = rememberShownPanel(readings)
    val aspectLocked = aspectRatioLocked(readings["INPT"], readings["SINF"])

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) 56.dp else PictureKeyHeight.dp
        val fontSize = if (wide) 13.sp else 14.sp
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(if (wide) WidePadding else PicturePadding),
            verticalArrangement = Arrangement.spacedBy(if (wide) 14.dp else PictureGap),
        ) {
            PictureHint()
            if (panel == null) {
                NothingPlayingPanel()
            } else {
                PictureModePanel(viewModel, panel, readings, showsGameHint(panel, readings["INPT"], sightings), wide, keyHeight, fontSize)
            }
            AspectRatioPanel(
                readings, aspectLocked, wide, keyHeight, fontSize,
                onSend = { viewModel.sendSetting(it) },
                onLockedTap = { viewModel.showLockedSetting(ASPECT_RATIO_LOCKED_MESSAGE) },
            )
        }
        if (!wide) BottomScrollFade(scrollState)
    }
}

@Composable
private fun PictureHint() {
    val colors = VMote.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = PictureHintHeight.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(colors.accent, CircleShape))
        Text("Showing modes for what's currently playing", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

// The playing format's card: outlined and tagged like the old playing group, its source under the
// title, the projector's own modes (or AWOL's, locked where the projector would refuse them).
@Composable
private fun PictureModePanel(
    viewModel: ConnectionViewModel,
    panel: PicturePanel,
    readings: Map<String, String>,
    gameHint: Boolean,
    wide: Boolean,
    keyHeight: Dp,
    fontSize: TextUnit,
) {
    val colors = VMote.colors
    val dimmed = LocalKeysDimmed.current
    val columns = when {
        wide -> 4
        panel.keys.size == 4 -> 4
        else -> 3
    }
    RecessedPanel(label = panel.group.label, tag = "● Now playing", highlighted = true) {
        panel.source?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 2.dp))
        }
        KeyGrid(panel.keys, columns = columns, spacing = KeyGridSpacingFor(wide)) { key, keyModifier ->
            val lock = key.lock
            TextKey(
                key.command.label,
                { if (lock != null) viewModel.showLockedSetting(lock) else viewModel.sendSetting(key.command) },
                // The dimmed keys already fade; a locked one mustn't fade twice.
                if (lock != null && !dimmed) keyModifier.alpha(LockedKeyAlpha) else keyModifier,
                active = lock == null && isActive(key.command, readings),
                height = keyHeight,
                fontSize = if (key.command.label == "Energy Saving") energySavingLabelSize(fontSize.value).sp else fontSize,
            )
        }
        if (gameHint) {
            Text(GAME_HINT, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 2.dp))
        }
    }
}

@Composable
private fun NothingPlayingPanel() {
    val colors = VMote.colors
    RecessedPanel(label = "Picture mode") {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Nothing is playing", style = MaterialTheme.typography.titleSmall)
            Text("Picture modes appear here when something plays.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
