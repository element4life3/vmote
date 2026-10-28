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
import com.mkonieczki.valerionremote.net.Scene
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.ASPECT_RATIO_LOCKED_MESSAGE
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.GAME_HINT
import com.mkonieczki.valerionremote.net.PicturePanel
import com.mkonieczki.valerionremote.net.aspectRatioLocked
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.showsGameHint
import com.mkonieczki.valerionremote.ui.components.BottomScrollFade
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyGridSpacing
import com.mkonieczki.valerionremote.ui.components.LabelledPanelChrome
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.PanelContentGap
import com.mkonieczki.valerionremote.ui.components.PanelLabelHeight
import com.mkonieczki.valerionremote.ui.components.PanelPadding
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

// POWR first: see RemoteScreen's queries.
val PictureQueries = listOf(
    AwolCommands.POWER_QUERY,
    // With SINF, what decides whether aspect ratio is locked (see aspectRatioLocked). Before PICL, so
    // a game sighting pairs the list with this round's input.
    AwolCommands.INPUT_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    // The modes the projector takes right now, under its own names (see PictureModeList.kt).
    AwolCommands.PICTURE_MODE_LIST_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    // Moved here from the Advanced tab with its card (2026-10-10).
    AwolCommands.COLOR_TEMPERATURE_QUERY,
    AwolCommands.ASPECT_RATIO_QUERY,
)

// Shows only the playing format's modes (see PictureModeList.kt), then color temperature (moved
// from Advanced at the user's request, 2026-10-10), then aspect ratio below, folded and unfolded alike (spec 2026-10-09, mockup "Aspect ratio below"). Folded, the keys are sized
// exactly like Advanced's (optionKeyHeight/optionKeyLabelSize: 48-52dp, 13-16sp), at the user's
// request for uniformity (2026-10-10); unfolded they stay 56dp. A short phone scrolls, with the
// scroll fade.
private val PicturePadding = 16.dp
private val PictureGap = 12.dp
private const val PictureHintHeight = 20f
private const val PictureLineHeight = 18f
private const val PictureMaxModeRows = 3 // 8 modes in 3 columns
private const val PictureColorTempRows = 1 // Warm 1, Warm 2, Standard, Cool in one row
private const val PictureRatioRows = 3 // two rows of ratios, one anamorphic row
private const val PictureColorTempColumns = 4

/** Key rows in the tallest compact content: the longest mode list, color temperature and the aspect card. */
const val PictureCompactKeyRows = PictureMaxModeRows + PictureColorTempRows + PictureRatioRows

/**
 * Everything in the tallest compact content but the keys themselves: padding, the hint, the
 * mode card (with its source and game lines), the color temperature card and a locked aspect
 * card, with their gaps.
 */
val PictureCompactFixedHeight: Float = run {
    val gap = PanelContentGap.value
    val modeCard = LabelledPanelChrome.value + PictureLineHeight + gap +
        (PictureMaxModeRows - 1) * KeyGridSpacing.value + gap + PictureLineHeight
    val aspectCard = LabelledPanelChrome.value + PictureLineHeight + gap + KeyGridSpacing.value + gap +
        PanelLabelHeight.value + gap
    val colorTempCard = LabelledPanelChrome.value
    PicturePadding.value * 2 + PictureHintHeight + PictureGap.value * 3 + modeCard + colorTempCard + aspectCard
}

// Scenes (2026-10-12): the card's keys are the scenes plus "+ New", 3 to a row folded. With no
// scenes it's the plain title and the one "+ New scene" key (user 2026-10-13); with scenes the
// title line holds the Edit key (ScenesHeaderHeight).
private const val PictureScenesColumns = 3

fun pictureScenesKeyRows(sceneCount: Int): Int =
    (sceneCount + 1 + PictureScenesColumns - 1) / PictureScenesColumns

/** [PictureCompactFixedHeight] plus the Scenes card's chrome; [sceneCount] null while Scenes is off. */
fun pictureCompactFixedHeight(sceneCount: Int?): Float {
    if (sceneCount == null) return PictureCompactFixedHeight
    val rows = pictureScenesKeyRows(sceneCount)
    val title = if (sceneCount == 0) PanelLabelHeight.value else ScenesHeaderHeight.value
    val card = PanelPadding.value * 2 + title + PanelContentGap.value + (rows - 1) * KeyGridSpacing.value
    return PictureCompactFixedHeight + PictureGap.value + card
}

fun pictureCompactKeyRows(sceneCount: Int?): Int =
    PictureCompactKeyRows + (sceneCount?.let(::pictureScenesKeyRows) ?: 0)

/** What the editor sheet is open on: an existing scene, or null for a new one. */
data class SceneEdit(val scene: Scene?)

/**
 * The Picture tab, or with [pane] its section of Tablet mode's combined screen
 * (TabletRemoteScreen): there Scenes moves elsewhere on that screen, the keys keep one height,
 * the section is centered top to bottom, and [below] follows Aspect ratio.
 */
@Composable
fun PictureScreen(viewModel: ConnectionViewModel, pane: TabletPane? = null, below: @Composable () -> Unit = {}) {
    PollWhileVisible(viewModel, PictureQueries)
    val readings by viewModel.statusValues.collectAsState()
    val sightings by viewModel.gameSightings.collectAsState()
    val panel = viewModel.picturePanel.collectAsState().value
    val aspectLocked = aspectRatioLocked(readings["INPT"], readings["SINF"])
    val scenesOn by viewModel.scenesEnabled.collectAsState()
    val sceneList by viewModel.scenes.collectAsState()
    val sceneCount = if (scenesOn) sceneList.size else null
    var editingScene by remember { mutableStateOf<SceneEdit?>(null) }
    editingScene?.let { edit ->
        SceneEditorSheet(viewModel, edit.scene, onDismiss = { editingScene = null })
    }

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) {
            56.dp
        } else if (pane != null) {
            TabletKeyHeight
        } else {
            optionKeyHeight(maxHeight.value, pictureCompactFixedHeight(sceneCount), pictureCompactKeyRows(sceneCount)).dp
        }
        val fontSize = if (wide) 13.sp else optionKeyLabelSize(keyHeight.value).sp
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .then(if (pane != null) Modifier.heightIn(min = maxHeight) else Modifier)
                .padding(if (wide) WidePadding else PicturePadding),
            verticalArrangement = Arrangement.spacedBy(
                if (wide) 14.dp else PictureGap,
                if (pane != null) Alignment.CenterVertically else Alignment.Top,
            ),
        ) {
            PictureHint()
            if (panel == null) {
                NothingPlayingPanel()
            } else {
                PictureModePanel(viewModel, panel, readings, showsGameHint(panel, readings["INPT"], sightings), wide, keyHeight, fontSize)
            }
            ColorTemperaturePanel(viewModel, readings, wide, keyHeight, fontSize)
            AspectRatioPanel(
                readings, aspectLocked, wide, keyHeight, fontSize,
                onSend = { viewModel.sendSetting(it) },
                onLockedTap = { viewModel.showLockedSetting(ASPECT_RATIO_LOCKED_MESSAGE) },
            )
            if (scenesOn && pane == null) {
                ScenesPanel(viewModel, wide, keyHeight, fontSize, onEdit = { editingScene = SceneEdit(it) })
            }
            below()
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

// Warm 1, Warm 2, Standard, Cool, the current one lit. Works in every format; Warm 1 and Warm 2
// are refused when the projector's menu isn't in English (US), and the refusal says so
// (COLOR_TEMPERATURE_LANGUAGE_MESSAGE).
@Composable
private fun ColorTemperaturePanel(
    viewModel: ConnectionViewModel,
    readings: Map<String, String>,
    wide: Boolean,
    keyHeight: Dp,
    fontSize: TextUnit,
) {
    RecessedPanel(label = "Color temperature") {
        KeyGrid(AwolCommands.COLOR_TEMPERATURE_OPTIONS, columns = PictureColorTempColumns, spacing = KeyGridSpacingFor(wide)) { command, keyModifier ->
            TextKey(
                command.label,
                { viewModel.sendSetting(command) },
                keyModifier,
                active = isActive(command, readings),
                height = keyHeight,
                fontSize = fontSize,
            )
        }
    }
}

// The Remote's Picture mode box shows it too (wide and split), to match this tab (user 2026-10-27).
@Composable
internal fun NothingPlayingPanel(modifier: Modifier = Modifier) {
    val colors = VMote.colors
    RecessedPanel(modifier = modifier, label = "Picture mode") {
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
