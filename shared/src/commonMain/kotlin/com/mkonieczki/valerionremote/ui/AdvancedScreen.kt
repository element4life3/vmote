package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.LASER_LUMINANCE_MAX
import com.mkonieczki.valerionremote.net.LockableSetting
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.lockReason
import com.mkonieczki.valerionremote.net.steppedLuminance
import com.mkonieczki.valerionremote.ui.components.BottomScrollFade
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyGridSpacing
import com.mkonieczki.valerionremote.ui.components.LabelledPanelChrome
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.LevelStepper
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.LevelStepperHeight
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import kotlinx.coroutines.delay

// POWR first: see RemoteScreen's queries.
val AdvancedQueries = listOf(
    AwolCommands.POWER_QUERY,
    // Early, so locked rows (Gamma, Tone mapping) show as soon as the tab opens (see AdvancedLocks.kt).
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
    AwolCommands.MOTION_ENHANCEMENT_QUERY,
    AwolCommands.GAMMA_QUERY,
    AwolCommands.DYNAMIC_TONE_MAPPING_QUERY,
    // Color temperature moved to the Picture tab (2026-10-10).
)

// Column counts for the compact grids, named so the sizing math below and the actual KeyGrid
// calls in the composable can't drift apart.
private const val AdvancedEblColumns = 4
private const val AdvancedMotionColumns = 3
private const val AdvancedGammaColumns = 4
private const val AdvancedToneMappingColumns = 3
private const val AdvancedLensColumns = 3

/** One Lens key: its compact short label, its full name (also what TalkBack always gets), and the lens menu it opens. */
private data class LensKeySpec(val shortLabel: String, val fullLabel: String, val mode: LensMode)

// Defined once so LensPanel's keys and advancedGroupKeyRows' row count can't drift apart.
private val LensKeys = listOf(
    LensKeySpec(shortLabel = "Shift", fullLabel = "Lens Shift", mode = LensMode.Shift),
    LensKeySpec(shortLabel = "Zoom", fullLabel = "Zoom", mode = LensMode.Zoom),
    LensKeySpec(shortLabel = "Focus", fullLabel = "Focus", mode = LensMode.Focus),
)

// Compact option-key sizing (see AdaptiveSizing.kt's optionKeyHeight/optionKeyLabelSize): the
// five stacked groups' chrome (four settings panels plus the fixed luminance panel) comes from
// Panels.kt's shared constants and LevelStepper's own height, and the row count from the same
// column counts and packing the KeyGrids below use, so neither can drift from the real layout.
// CompactLayoutFitTest pins the result to the reference phone sizes.
private val AdvancedCompactOuterPadding = 16.dp // this screen's compact Column padding, both edges

// Enhanced black level, Motion enhancement, Gamma, and the shared Tone-mapping/Lens row: four
// vertical slots below the fixed luminance panel (Color temperature moved to Picture, 2026-10-10).
private const val AdvancedGroupCount = 4

/** Row count per group, from the same packing KeyGrid uses, so a mode list change can't drift the formula. */
private fun advancedGroupKeyRows(): Int {
    val eblRows = packRows(AwolCommands.ENHANCED_BLACK_LEVELS.map { 1 }, AdvancedEblColumns).size
    val motionRows = packRows(AwolCommands.MOTION_ENHANCEMENTS.map { 1 }, AdvancedMotionColumns).size
    val gammaRows = packRows(AwolCommands.GAMMA_OPTIONS.map { 1 }, AdvancedGammaColumns).size
    val toneMappingRows = packRows(AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS.map { 1 }, AdvancedToneMappingColumns).size
    val lensRows = packRows(LensKeys.map { 1 }, AdvancedLensColumns).size
    // Tone mapping and Lens sit side by side in one shared row of the vertical stack, so they
    // count once (the taller of the two), not twice.
    return eblRows + motionRows + gammaRows + maxOf(toneMappingRows, lensRows)
}

val AdvancedCompactKeyRows: Int = advancedGroupKeyRows()

// SpaceEvenly between the five stacked children (luminance + four groups) contributes nothing (see
// PictureScreen.kt's note on the same arrangement): it only ever adds slack when there's room to
// spare, never demands any, so assuming otherwise would under-shrink the keys.
val AdvancedCompactFixedHeight: Float = (
    AdvancedCompactOuterPadding * 2 +
        // The luminance panel doesn't scale with keyHeight at all: count its whole height as fixed.
        LabelledPanelChrome + LevelStepperHeight +
        LabelledPanelChrome * AdvancedGroupCount +
        KeyGridSpacing * (AdvancedCompactKeyRows - AdvancedGroupCount)
    ).value

/**
 * The Advanced tab, or with [pane] its section of Tablet mode's combined screen
 * (TabletRemoteScreen), centered top to bottom with [below] (Scenes) at the end. Upright it is
 * full width: Laser luminance joins the left column and Lens the right. Sideways it is a narrow
 * column, and Laser luminance moves to the Picture column ([TabletLaser]). Enhanced black level
 * was to go with it, but three rows of HDR picture modes left no room for it there on an 11-inch
 * tablet, so it heads this column instead.
 */
@Composable
fun AdvancedScreen(viewModel: ConnectionViewModel, pane: TabletPane? = null, below: @Composable () -> Unit = {}) {
    PollWhileVisible(viewModel, AdvancedQueries)
    val readings by viewModel.statusValues.collectAsState()

    // The lens panel, open while its projector menu is (see LensPanel.kt). A step's new state is
    // taken only if its commands were let through — except closing, which always closes.
    var lens by rememberSaveable(stateSaver = LensPanelSaver) { mutableStateOf<LensPanelState?>(null) }
    val applyLensStep: (LensStep) -> Unit = { step ->
        if (viewModel.sendCommands(step.commands) || step.state == null) lens = step.state
    }
    // Which lens keys this model gets (only the Max can shift; see lensModesFor).
    val model by viewModel.projectorModel.collectAsState()
    val lensModes = lensModesFor(model)
    lens?.let {
        LensSheet(
            it, lensModes,
            onStep = applyLensStep,
            onSend = { commands -> viewModel.sendCommands(commands) },
            onHold = { command -> viewModel.pressAndHold(command) },
            onRelease = viewModel::releaseHeldKey,
        )
    }

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) {
            46.dp
        } else if (pane != null) {
            TabletKeyHeight
        } else {
            optionKeyHeight(maxHeight.value, AdvancedCompactFixedHeight, AdvancedCompactKeyRows).dp
        }
        val labelSize = if (wide) 13.sp else optionKeyLabelSize(keyHeight.value).sp
        val gammaLock = lockReason(LockableSetting.Gamma, readings["SINF"])
        val toneMappingLock = lockReason(LockableSetting.ToneMapping, readings["SINF"])
        val setting: @Composable (String, List<AwolCommand>, Int, String?) -> Unit = { title, options, columns, lock ->
            LockablePanel(viewModel, title, options, columns, readings, keyHeight, labelSize, lock)
        }
        // Between the groups: a little tighter in Tablet mode, where Advanced shares the screen.
        val gap = if (pane != null) 10.dp else 14.dp
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                // Folded, there are five stacked groups to spread across tall screens like the
                // Fold's cover screen (still scrolls normally when taller than that); unfolded,
                // the two-column block stays top-aligned instead of floating in the middle of
                // the inner screen.
                .then(if (wide && pane == null) Modifier else Modifier.heightIn(min = maxHeight))
                .padding(
                    // Tablet mode upright: less above and below, for Scenes' row on the 11-inch iPad.
                    if (wide && pane != null) PaddingValues(horizontal = WidePadding, vertical = 10.dp)
                    else PaddingValues(if (wide) WidePadding else AdvancedCompactOuterPadding)
                ),
            verticalArrangement = when {
                pane != null -> Arrangement.spacedBy(gap, Alignment.CenterVertically)
                wide -> Arrangement.spacedBy(14.dp)
                else -> Arrangement.SpaceEvenly
            },
        ) {
            if (pane == null) LuminancePanel(viewModel, readings["LASL"])
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                        if (pane != null) LuminancePanel(viewModel, readings["LASL"])
                        setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, AdvancedEblColumns, null)
                        setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, AdvancedMotionColumns, null)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                        setting("Gamma", AwolCommands.GAMMA_OPTIONS, AdvancedGammaColumns, gammaLock)
                        setting("Dynamic tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, AdvancedToneMappingColumns, toneMappingLock)
                        // Tablet mode: under Tone mapping, at a normal key height (user 2026-10-27).
                        if (pane != null) LensPanel(lensModes, onOpen = { applyLensStep(openLensPanel(it)) }, keyHeight = 64.dp, compact = false)
                    }
                }
                // Full-width row under the two columns, same treatment Lens had on Status
                // (icon + full-name keys), now that Lens lives here instead.
                if (pane == null) LensPanel(lensModes, onOpen = { applyLensStep(openLensPanel(it)) }, keyHeight = 104.dp, compact = false)
            } else {
                setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, AdvancedEblColumns, null)
                setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, AdvancedMotionColumns, null)
                setting("Gamma", AwolCommands.GAMMA_OPTIONS, AdvancedGammaColumns, gammaLock)
                // Tone mapping and Lens share the last row, half-width each.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LockablePanel(viewModel, "Tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, AdvancedToneMappingColumns,
                        readings, keyHeight, labelSize, toneMappingLock, Modifier.weight(1f))
                    LensPanel(lensModes, onOpen = { applyLensStep(openLensPanel(it)) }, keyHeight = keyHeight, compact = true, modifier = Modifier.weight(1f))
                }
            }
            below()
        }
        // Compact only: a hint that there's more below when the shrunk keys still don't all fit.
        // Wide never scrolls, so it never shows one.
        if (!wide) BottomScrollFade(scrollState)
    }
}

/** Laser luminance, for Tablet mode's Picture column sideways (see [AdvancedScreen]). */
@Composable
fun TabletLaser(viewModel: ConnectionViewModel) {
    val readings by viewModel.statusValues.collectAsState()
    LuminancePanel(viewModel, readings["LASL"])
}

// How long a sent luminance level is stepped from before falling back to the reading.
private const val PENDING_LEVEL_MS = 2_000L

// −/+ send one step from the projector's own reading (or from the level just sent, until that is
// read back), so the level can't drift from a guess.
// Until a reading arrives both keys are disabled (the old slider started at a made-up 5).
@Composable
private fun LuminancePanel(viewModel: ConnectionViewModel, reading: String?) {
    // The level last sent and not yet read back: two quick presses before the re-query lands
    // step twice from it, not twice to reading+1. The bar keeps showing the reading.
    var pending by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(reading) { pending = null }
    // A refused set leaves the reading unchanged, so also let go after a while: otherwise the
    // next press would step from a level the projector never took.
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(PENDING_LEVEL_MS)
            pending = null
        }
    }
    RecessedPanel(label = "Laser luminance") {
        LevelStepper(
            level = reading?.toIntOrNull(),
            max = LASER_LUMINANCE_MAX,
            onStep = { delta ->
                steppedLuminance((pending ?: reading?.toIntOrNull())?.toString(), delta)?.let {
                    viewModel.sendSetting(AwolCommands.laserLuminance(it))
                    pending = it
                }
            },
            decreaseDescription = "Laser luminance down",
            increaseDescription = "Laser luminance up",
        )
    }
}


// A row of setting keys. When the playing format locks it ([lock] is the reason, see
// AdvancedLocks.kt), the keys fade and highlight nothing, the label says "Locked" (short, so the
// half-width Tone mapping panel never grows a second label line), and a tap shows [lock] instead
// of sending a command the projector would refuse.
@Composable
private fun LockablePanel(
    viewModel: ConnectionViewModel,
    title: String,
    options: List<AwolCommand>,
    columns: Int,
    readings: Map<String, String>,
    keyHeight: Dp,
    labelSize: TextUnit,
    lock: String?,
    modifier: Modifier = Modifier,
) {
    RecessedPanel(modifier = modifier, label = title, tag = lock?.let { "Locked" }) {
        KeyGrid(options, columns = columns) { command, keyModifier ->
            TextKey(
                command.label,
                { if (lock != null) viewModel.showLockedSetting(lock) else viewModel.sendSetting(command) },
                if (lock != null) keyModifier.alpha(LockedKeyAlpha) else keyModifier,
                active = lock == null && isActive(command, readings),
                height = keyHeight,
                fontSize = labelSize,
            )
        }
    }
}

// Compact shares the bottom row with Tone mapping (short labels, smaller icon, TalkBack keeps the
// full name); wide gets its own full-width row (full labels). Each key opens the lens panel, which
// opens the projector's menu and carries the D-pad to work it.
@Composable
private fun LensPanel(modes: List<LensMode>, onOpen: (LensMode) -> Unit, keyHeight: Dp, compact: Boolean, modifier: Modifier = Modifier) {
    RecessedPanel(modifier = modifier, label = "Lens") {
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) KeyGridSpacing else 10.dp)) {
            LensKeys.filter { it.mode in modes }.forEach { spec ->
                LensKey(
                    spec.mode.icon,
                    if (compact) spec.shortLabel else spec.fullLabel,
                    { onOpen(spec.mode) },
                    keyHeight,
                    Modifier.weight(1f),
                    accessibleLabel = spec.fullLabel,
                    compact = compact,
                )
            }
        }
    }
}

@Composable
private fun LensKey(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    height: Dp,
    modifier: Modifier,
    accessibleLabel: String = label,
    compact: Boolean = false,
) {
    RubberKey(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(14.dp),
        // The visible label is short on compact (Shift/Zoom/Focus); TalkBack always gets the full name.
        contentDescription = accessibleLabel,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 18.dp else 24.dp))
            Text(
                label,
                style = if (compact) MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp) else MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}
