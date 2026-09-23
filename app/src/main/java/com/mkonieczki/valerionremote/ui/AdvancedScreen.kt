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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.LASER_LUMINANCE_MAX
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.steppedLuminance
import com.mkonieczki.valerionremote.ui.components.BottomScrollFade
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.LevelStepper
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import kotlinx.coroutines.delay

private val AdvancedQueries = listOf(
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
    AwolCommands.MOTION_ENHANCEMENT_QUERY,
    AwolCommands.GAMMA_QUERY,
    AwolCommands.DYNAMIC_TONE_MAPPING_QUERY,
    AwolCommands.COLOR_TEMPERATURE_QUERY,
)

// Column counts for the compact grids, named so the sizing math below and the actual KeyGrid
// calls in the composable can't drift apart.
private const val AdvancedEblColumns = 4
private const val AdvancedMotionColumns = 3
private const val AdvancedGammaColumns = 4
private const val AdvancedColorTempColumns = 4
private const val AdvancedToneMappingColumns = 3
private const val AdvancedLensColumns = 3

// Compact option-key sizing (see AdaptiveSizing.kt's optionKeyHeight/optionKeyLabelSize): every
// number below mirrors what this screen actually draws for the compact layout's six stacked
// groups (five settings panels plus the fixed luminance panel), so the fixed-height estimate
// can't quietly drift from the real layout (see PictureScreen.kt for the same derivation done for
// Picture's four panels — Advanced's own chrome is NOT the same number and must not reuse it).
//
// These duplicate RecessedPanel/PanelLabel's own padding/label constants from Panels.kt rather
// than importing them, because Panels.kt doesn't expose them as named values yet. A follow-up is
// promoting them to shared named constants Picture and Advanced can both reference directly; until
// then these are kept here with an explicit pointer back to Panels.kt so they can't drift silently.
private val AdvancedCompactOuterPadding = 16.dp // this screen's compact Column .padding(16.dp), both edges
private val AdvancedPanelPadding = 10.dp // Panels.kt RecessedPanel's internal .padding(10.dp), both edges
private val AdvancedPanelLabelGap = 8.dp // Panels.kt RecessedPanel's spacedBy(8.dp) between label and content
private val AdvancedPanelLabelHeight = 16.dp // Panels.kt PanelLabel's rendered row height (labelSmall's 16sp line height)
private val AdvancedRowGap = 8.dp // KeyGrid's spacing between a panel's own key rows (passed explicitly below)
private val AdvancedLuminanceStepperHeight = 48.dp // LevelStepper's +/- keys: 44dp drawn, padded to the 48dp touch-target floor (see RubberKey)

// Enhanced black level, Motion enhancement, Gamma, Color temperature, and the shared
// Tone-mapping/Lens row: five vertical slots below the fixed luminance panel.
private const val AdvancedGroupCount = 5

/** Row count per group, from the same packing KeyGrid uses, so a mode list change can't drift the formula. */
private fun advancedGroupKeyRows(): Int {
    val eblRows = packRows(AwolCommands.ENHANCED_BLACK_LEVELS.map { 1 }, AdvancedEblColumns).size
    val motionRows = packRows(AwolCommands.MOTION_ENHANCEMENTS.map { 1 }, AdvancedMotionColumns).size
    val gammaRows = packRows(AwolCommands.GAMMA_OPTIONS.map { 1 }, AdvancedGammaColumns).size
    val colorTempRows = packRows(AwolCommands.COLOR_TEMPERATURE_OPTIONS.map { 1 }, AdvancedColorTempColumns).size
    val toneMappingRows = packRows(AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS.map { 1 }, AdvancedToneMappingColumns).size
    val lensRows = packRows(List(3) { 1 }, AdvancedLensColumns).size
    // Tone mapping and Lens sit side by side in one shared row of the vertical stack, so they
    // count once (the taller of the two), not twice.
    return eblRows + motionRows + gammaRows + colorTempRows + maxOf(toneMappingRows, lensRows)
}

private val AdvancedCompactKeyRows: Int = advancedGroupKeyRows()

// SpaceEvenly between the six stacked children (luminance + five groups) contributes nothing (see
// PictureScreen.kt's note on the same arrangement): it only ever adds slack when there's room to
// spare, never demands any, so assuming otherwise would under-shrink the keys.
private val AdvancedCompactFixedHeight: Float = (
    AdvancedCompactOuterPadding * 2 +
        // The luminance panel doesn't scale with keyHeight at all: count its whole height as fixed.
        AdvancedPanelPadding * 2 + AdvancedPanelLabelGap + AdvancedPanelLabelHeight + AdvancedLuminanceStepperHeight +
        (AdvancedPanelPadding * 2 + AdvancedPanelLabelGap + AdvancedPanelLabelHeight) * AdvancedGroupCount +
        AdvancedRowGap * (AdvancedCompactKeyRows - AdvancedGroupCount)
    ).value

// Controller ruling (see part2-report.md): RubberKey's minimumInteractiveComponentSize() floors
// every key row at 48dp of actual layout height regardless of the drawn key height, so a row
// "sized" below 48dp by AdaptiveSizing.kt's optionKeyHeight (whose shared floor is still 40dp)
// doesn't really occupy less space on screen — using that 40dp floor here would understate
// Advanced's real content height and could wrongly predict a fit. A follow-up is moving the
// shared floor in AdaptiveSizing.kt to 48dp for both Picture and Advanced; until then this local
// clamp keeps Advanced's own math correct without editing the shared file. optionKeyLabelSize's
// 40-52dp label-size interpolation is unaffected by this and is reused as-is.
private fun advancedOptionKeyHeight(availableHeight: Float, fixedHeight: Float, keyRows: Int): Float =
    ((availableHeight - fixedHeight) / keyRows).coerceIn(48f, 52f)

@Composable
fun AdvancedScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, AdvancedQueries)
    val readings by viewModel.statusValues.collectAsState()

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= WideLayoutMinWidth
        val keyHeight = if (wide) {
            46.dp
        } else {
            advancedOptionKeyHeight(maxHeight.value, AdvancedCompactFixedHeight, AdvancedCompactKeyRows).dp
        }
        val labelSize = if (wide) 13.sp else optionKeyLabelSize(keyHeight.value).sp
        val setting: @Composable (String, List<AwolCommand>, Int) -> Unit = { title, options, columns ->
            SettingPanel(viewModel, title, options, columns, readings, keyHeight, labelSize)
        }
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                // Folded, there are six stacked groups to spread across tall screens like the
                // Fold's cover screen (still scrolls normally when taller than that); unfolded,
                // the two-column block stays top-aligned instead of floating in the middle of
                // the inner screen.
                .then(if (wide) Modifier else Modifier.heightIn(min = maxHeight))
                .padding(if (wide) 20.dp else AdvancedCompactOuterPadding),
            verticalArrangement = if (wide) Arrangement.spacedBy(14.dp) else Arrangement.SpaceEvenly,
        ) {
            LuminancePanel(viewModel, readings["LASL"])
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, AdvancedEblColumns)
                        setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, AdvancedMotionColumns)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        setting("Gamma", AwolCommands.GAMMA_OPTIONS, AdvancedGammaColumns)
                        setting("Dynamic tone mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, AdvancedToneMappingColumns)
                        setting("Color temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, AdvancedColorTempColumns)
                    }
                }
                // Full-width row under the two columns, same treatment Lens had on Status
                // (icon + full-name keys), now that Lens lives here instead.
                LensPanel(viewModel, keyHeight = 104.dp, compact = false)
            } else {
                setting("Enhanced black level", AwolCommands.ENHANCED_BLACK_LEVELS, AdvancedEblColumns)
                setting("Motion enhancement", AwolCommands.MOTION_ENHANCEMENTS, AdvancedMotionColumns)
                setting("Gamma", AwolCommands.GAMMA_OPTIONS, AdvancedGammaColumns)
                setting("Color temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, AdvancedColorTempColumns)
                // Tone mapping and Lens share the last row, half-width each.
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RecessedPanel(modifier = Modifier.weight(1f), label = "Tone mapping") {
                        KeyGrid(AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, columns = AdvancedToneMappingColumns, spacing = AdvancedRowGap) { command, keyModifier ->
                            TextKey(
                                command.label,
                                { viewModel.sendSetting(command) },
                                keyModifier,
                                active = isActive(command, readings),
                                height = keyHeight,
                                fontSize = labelSize,
                            )
                        }
                    }
                    LensPanel(viewModel, keyHeight = keyHeight, compact = true, modifier = Modifier.weight(1f))
                }
            }
        }
        // Compact only: a hint that there's more below when the shrunk keys still don't all fit.
        // Wide never scrolls, so it never shows one.
        if (!wide) BottomScrollFade(scrollState)
    }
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

@Composable
private fun SettingPanel(
    viewModel: ConnectionViewModel,
    title: String,
    options: List<AwolCommand>,
    columns: Int,
    readings: Map<String, String>,
    keyHeight: Dp,
    labelSize: TextUnit,
) {
    RecessedPanel(label = title) {
        KeyGrid(options, columns = columns, spacing = AdvancedRowGap) { command, keyModifier ->
            TextKey(
                command.label,
                { viewModel.sendSetting(command) },
                keyModifier,
                active = isActive(command, readings),
                height = keyHeight,
                fontSize = labelSize,
            )
        }
    }
}

// Lens moved here from Status. Compact shares the bottom row with Tone mapping (short labels,
// smaller icon, TalkBack keeps the full name); wide gets its own full-width row (full labels), the
// same treatment Lens had on Status before the move. Either way it sends the same commands as
// before via sendCommand, and the "adjust with the D-pad" hint is gone (it was more confusing than
// helpful once Lens sat next to keys that don't open a menu).
@Composable
private fun LensPanel(viewModel: ConnectionViewModel, keyHeight: Dp, compact: Boolean, modifier: Modifier = Modifier) {
    RecessedPanel(modifier = modifier, label = "Lens") {
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) AdvancedRowGap else 10.dp)) {
            LensKey(KeyIcons.LensShift, if (compact) "Shift" else "Lens Shift", AwolCommands.LENS_SHIFT_MENU, viewModel, keyHeight, Modifier.weight(1f), accessibleLabel = "Lens Shift", compact = compact)
            LensKey(KeyIcons.Zoom, "Zoom", AwolCommands.ZOOM_MENU, viewModel, keyHeight, Modifier.weight(1f), compact = compact)
            LensKey(KeyIcons.Focus, "Focus", AwolCommands.FOCUS_MENU, viewModel, keyHeight, Modifier.weight(1f), compact = compact)
        }
    }
}

@Composable
private fun LensKey(
    icon: ImageVector,
    label: String,
    command: AwolCommand,
    viewModel: ConnectionViewModel,
    height: Dp,
    modifier: Modifier,
    accessibleLabel: String = label,
    compact: Boolean = false,
) {
    RubberKey(
        onClick = { viewModel.sendCommand(command) },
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
