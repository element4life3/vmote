package com.mkonieczki.valerionremote.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import com.mkonieczki.valerionremote.ui.theme.VMote
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.shownMuted
import com.mkonieczki.valerionremote.ui.components.*

// POWR first on every tab: it's how the app notices standby (see projectorAvailability), and
// the first query of a round decides whether the projector answered at all.
// Folded, only the input keys and the Sound key light up, so only those are read (besides power).
val FoldedRemoteQueries = listOf(AwolCommands.POWER_QUERY, AwolCommands.INPUT_QUERY, AwolCommands.MUTE_QUERY)
val UnfoldedRemoteQueries = listOf(
    AwolCommands.POWER_QUERY,
    AwolCommands.INPUT_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    // The modes the projector takes right now, under its own names (see PictureModeList.kt).
    AwolCommands.PICTURE_MODE_LIST_QUERY,
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
    AwolCommands.MUTE_QUERY,
)
// With volume presets on, the volume is read too, for the LEVEL rocker's number (last: least urgent).
val FoldedRemoteQueriesWithVolume = FoldedRemoteQueries + AwolCommands.VOLUME_QUERY
val UnfoldedRemoteQueriesWithVolume = UnfoldedRemoteQueries + AwolCommands.VOLUME_QUERY

// "Home Screen", not "Home": the round Home key below is the remote's HOME button, and two
// identically-labelled keys doing different things on one screen is a trap.
private val InputKeys = listOf(
    "HOME SCREEN" to AwolCommands.INPUT_HOME,
    "HDMI 1" to AwolCommands.INPUT_HDMI1,
    "HDMI 2" to AwolCommands.INPUT_HDMI2,
    "HDMI 3" to AwolCommands.INPUT_HDMI3,
)

// The readings along the top of the wide and split Remotes (user 2026-10-27). Format and Audio
// come from the same %3SINF reply as Signal; the input is already lit on the input keys, and the
// picture mode on its panel.
private fun remoteReadings(readings: Map<String, String>) = listOf(
    DisplayItem("Signal", readings.shown("SINF"), weight = 1.3f),
    DisplayItem("Format", readings.shown(FORMAT_ROW), weight = 2f),
    DisplayItem("Laser", readings.shown("LASL"), weight = 0.6f),
    DisplayItem("Audio", readings.shown(AUDIO_ROW), weight = 1f),
)

@Composable
fun RemoteScreen(viewModel: ConnectionViewModel) {
    val readings by viewModel.statusValues.collectAsState()
    val presets by viewModel.volumePresetsEnabled.collectAsState()
    val (windowWidth, windowHeight) = windowSize()
    val split = splitRemoteShown(LocalPlatformUi.current.tabletScreenShortestSide(), windowWidth, windowHeight)
    // See AdaptiveLayout.kt for why 600dp and why this must sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // splitRemoteShown already rules out tablets (and so Tablet mode's panes). Not the 600dp
        // check here: upright, the Duo's rail leaves the Remote just under it (user 2026-10-27).
        if (split) {
            PollWhileVisible(viewModel, if (presets) UnfoldedRemoteQueriesWithVolume else UnfoldedRemoteQueries)
            SplitRemoteLayout(viewModel, readings, presets)
        } else if (maxWidth >= WideLayoutMinWidth) {
            PollWhileVisible(viewModel, if (presets) UnfoldedRemoteQueriesWithVolume else UnfoldedRemoteQueries)
            WideRemoteLayout(viewModel, readings, minHeight = maxHeight, presets = presets)
        } else {
            PollWhileVisible(viewModel, if (presets) FoldedRemoteQueriesWithVolume else FoldedRemoteQueries)
            CompactRemoteLayout(viewModel, readings, minHeight = maxHeight, maxWidth = maxWidth, presets = presets)
        }
    }
}

// "Full" (1x) sizes for the compact Remote, per design.md: Power 68dp, input keys 52dp,
// D-pad 250dp (capped to 72% of the content width), round nav keys 62dp, rockers 76x160dp. The
// whole layout then scales down together (never below 0.6x) to whatever fits the available
// height, via remoteScale — so a tall screen (the Fold's cover, most phones) gets full-size keys,
// and only a short one (360x640) shrinks them, without ever needing to scroll. The input and
// round nav keys and Power stop at the 48dp touch target (0.6x would take them to 31-41dp); remoteScale
// knows that, so it shrinks the D-pad and rockers a little more instead of overflowing.
private val RemoteHorizontalPadding = 18.dp
private val RemoteVerticalPadding = 12.dp
private val RemotePowerSize = ScaledHeight(full = 68f, min = MinTouchTarget)
val RemoteInputHeight = ScaledHeight(full = 52f, min = MinTouchTarget)
private const val RemoteFullDPadDiameter = 250f
private const val RemoteFullDPadWidthFraction = 0.72f
val RemoteNavKeySize = ScaledHeight(full = 62f, min = MinTouchTarget)
private const val RemoteFullRockerWidth = 76f
// The narrowest a compact rocker gets: SOUND's label is cut off below this (seen at 0.6x on the
// iPhone Duo's outer screen, 2026-10-27). The same width the wide Remote's rockers always are.
private const val RemoteMinRockerWidth = 56f
private val RemoteRockerHeight = ScaledHeight(full = 160f, min = RockerMinHeight.value)
private val RemoteRockerHeightWithLevel = ScaledHeight(full = 160f, min = LevelRockerMinHeight.value)
private val RemoteRockerSpacing = 18.dp
// Gap between the five stacked groups (header, inputs, D-pad, nav keys, rockers) that the scale
// leaves room for, so shrunk keys still have air between them. The layout itself spreads the
// real leftover space with Arrangement.SpaceEvenly, which never *demands* any gap — so the
// layout's own minimum height (remoteCompactMinHeight) leaves it out.
private val RemoteGroupSpacing = 14.dp
private const val RemoteGroupCount = 5

/** The D-pad's scalable size for a compact width: 250dp at 1x, or 72% of the content width if that's less. */
private fun remoteDPadDiameter(maxWidth: Float): ScaledHeight =
    ScaledHeight(full = minOf(RemoteFullDPadDiameter, (maxWidth - RemoteHorizontalPadding.value * 2) * RemoteFullDPadWidthFraction))

/** The compact Remote's five stacked groups, top to bottom; [withLevel] plans for the LEVEL rocker's taller minimum. */
private fun remoteParts(maxWidth: Float, withLevel: Boolean): List<ScaledHeight> =
    listOf(RemotePowerSize, RemoteInputHeight, remoteDPadDiameter(maxWidth), RemoteNavKeySize,
        if (withLevel) RemoteRockerHeightWithLevel else RemoteRockerHeight)

/** The compact Remote's scale for [availableHeight] x [maxWidth] dp, leaving the nominal group gaps free. */
fun remoteCompactScale(availableHeight: Float, maxWidth: Float, withLevel: Boolean = false): Float = remoteScale(
    availableHeight = availableHeight,
    fixedHeight = RemoteVerticalPadding.value * 2 + RemoteGroupSpacing.value * (RemoteGroupCount - 1),
    parts = remoteParts(maxWidth, withLevel),
)

/** What the compact Remote's Column actually needs at [scale]: padding plus every group, no gaps (SpaceEvenly). */
fun remoteCompactMinHeight(scale: Float, maxWidth: Float, withLevel: Boolean = false): Float =
    stackHeight(scale, fixedHeight = RemoteVerticalPadding.value * 2, parts = remoteParts(maxWidth, withLevel))

// SOUND is one on/off key, not a rocker: drawn a little shorter than the rockers beside it
// (135 of 160 dp, picked from mockups 2026-10-16) and centred on them.
const val SoundToggleHeightFraction = 135f / 160f

/** SOUND's height beside rockers [rockerHeight] tall. */
fun soundToggleHeight(rockerHeight: Dp): Dp = rockerHeight * SoundToggleHeightFraction

/** The bottom row's rocker width at [scale], never narrower than SOUND's label needs. */
fun remoteRockerWidth(scale: Float): Float = maxOf(RemoteFullRockerWidth * scale, RemoteMinRockerWidth)

/** The bottom row's rocker height at [scale]; with LEVEL showing, never below its minimum. */
fun remoteRockerHeight(scale: Float, withLevel: Boolean): Float =
    (if (withLevel) RemoteRockerHeightWithLevel else RemoteRockerHeight).at(scale)

@Composable
private fun CompactRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>, minHeight: Dp, maxWidth: Dp, presets: Boolean) {
    val colors = VMote.colors
    val scale = remoteCompactScale(availableHeight = minHeight.value, maxWidth = maxWidth.value, withLevel = presets)
    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                // Stretches the content (not just the viewport) to fill tall screens like the Fold's
                // cover screen, so the groups spread out instead of leaving a dead band at the
                // bottom; still scrolls normally when the content is taller than this.
                .heightIn(min = minHeight)
                .padding(horizontal = RemoteHorizontalPadding, vertical = RemoteVerticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            val powerSize = RemotePowerSize.at(scale).dp
            val model by viewModel.projectorModel.collectAsState()
            // The one power key on the left, the model centred in the rest of the row ("VMOTE" in
            // the middle of the screen; see wordmarkCentredOnScreen).
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PowerKey(viewModel, size = powerSize)
                Text(
                    remoteWordmark(model),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.5.sp),
                    color = colors.onSurfaceVariant,
                    // One line whatever the model: "VISIONMASTER PRO2" is the longest known.
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                if (wordmarkCentredOnScreen(model)) Spacer(Modifier.width(powerSize))
            }
            InputRow(viewModel, readings, height = RemoteInputHeight.at(scale).dp)
            NavigationPad(viewModel, diameter = remoteDPadDiameter(maxWidth.value).at(scale).dp)
            NavKeys(viewModel, size = RemoteNavKeySize.at(scale).dp)
            Row(horizontalArrangement = Arrangement.spacedBy(RemoteRockerSpacing), verticalAlignment = Alignment.CenterVertically) {
                val rockerWidth = remoteRockerWidth(scale).dp
                val rockerHeight = remoteRockerHeight(scale, withLevel = presets).dp
                VolumeRocker(viewModel, width = rockerWidth, height = rockerHeight)
                if (presets) VolumeLevelRocker(viewModel, readings, width = rockerWidth, height = rockerHeight)
                SoundToggle(viewModel, readings, width = rockerWidth, height = soundToggleHeight(rockerHeight))
            }
        }
        // A hint that there's more below on short screens where the compact layout still has to
        // scroll a little even at its minimum scale (e.g. 360x600). Wide never scrolls (its own
        // Column doesn't call this), so it never shows one.
        BottomScrollFade(scrollState)
    }
}

// The wide Remote's scalable parts: the D-pad (220dp at 1x; the rockers beside it are always
// shorter, so it sets the pad row's height) and the round keys (52dp, never below the touch
// target). Between the five groups there's always at least WideRemoteMinGap.
private val WideRemoteDPad = ScaledHeight(full = 220f)
private val WideRemoteNavKey = ScaledHeight(full = 52f, min = MinTouchTarget)
const val WideRemoteMinGap = 14f
private const val WideRemoteGapCount = 4

/**
 * The wide Remote's scale for [availableHeight] dp inside the padding, of which the display
 * window, inputs and panels take [fixedHeight]: 1x whenever it fits (the Fold's inner screen,
 * tablets), smaller on a short window, never below remoteScale's 0.6x (then the tab scrolls).
 */
fun wideRemoteScale(availableHeight: Float, fixedHeight: Float): Float = remoteScale(
    availableHeight = availableHeight,
    fixedHeight = fixedHeight + WideRemoteMinGap * WideRemoteGapCount,
    parts = listOf(WideRemoteDPad, WideRemoteNavKey),
)

// Unfolded rocker height: 124dp at 1x, or with presets on, LEVEL's minimum (its middle holds the
// number and label), so VOL, LEVEL and SOUND stay one height. Shrinks with the pad on a short
// window (see wideRemoteScale), but never below a rocker's minimum.
fun wideRemoteRockerHeight(presets: Boolean, scale: Float = 1f): Dp =
    maxOf(124.dp * scale, if (presets) LevelRockerMinHeight else RockerMinHeight)

// The wide Remote's five groups, top to bottom; only the pad row and the round keys scale.
private enum class WideRemoteSlot { Display, Inputs, Pad, NavKeys, Panels }

// Unfolded (see docs/superpowers/mockups/2026-09-23-unfolded-remote.html): a display window,
// power + inputs, the pad between the two rockers, the round keys, then the picture-mode and
// black-level panels that use the rest of the inner screen.
//
// Laid out by hand rather than as a Column: the pad and round keys scale to whatever height the
// other three groups leave (wideRemoteScale), so a short wide window (a phone on its side, Mac.apk's
// landscape window) shrinks them instead of running the round keys into the panels. The Fold's
// inner screen and tablets have the room for 1x and look exactly as before.
@Composable
private fun WideRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>, minHeight: Dp, presets: Boolean) {
    SubcomposeLayout(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(WidePadding),
    ) { constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        fun measure(slot: WideRemoteSlot, content: @Composable () -> Unit): Placeable =
            subcompose(slot, content).single().measure(loose)

        val display = measure(WideRemoteSlot.Display) {
            DisplayCells(remoteReadings(readings))
        }
        val inputs = measure(WideRemoteSlot.Inputs) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PowerKey(viewModel)
                InputRow(viewModel, readings, height = 40.dp, modifier = Modifier.weight(1f))
            }
        }
        val panels = measure(WideRemoteSlot.Panels) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PictureModePanel(viewModel, readings, modifier = Modifier.weight(1.75f))
                RecessedPanel(modifier = Modifier.weight(1f), label = "Black level") {
                    KeyGrid(AwolCommands.ENHANCED_BLACK_LEVELS, columns = 2) { command, keyModifier ->
                        TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings))
                    }
                }
            }
        }
        // The height inside the padding: what the groups and the gaps between them share.
        val available = (minHeight - WidePadding * 2).roundToPx()
        val scale = wideRemoteScale(
            availableHeight = available.toDp().value,
            fixedHeight = (display.height + inputs.height + panels.height).toDp().value,
        )
        val pad = measure(WideRemoteSlot.Pad) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val rockerHeight = wideRemoteRockerHeight(presets, scale)
                if (presets) {
                    // LEVEL takes VOL's place beside the D-pad; VOL sits one place further out, drawn
                    // outside this slot so the row's centering (and the D-pad and SOUND) stay put.
                    Box {
                        VolumeLevelRocker(viewModel, readings, height = rockerHeight)
                        Box(Modifier.offset(x = -(56.dp + 12.dp))) { VolumeRocker(viewModel, height = rockerHeight) }
                    }
                } else {
                    VolumeRocker(viewModel, height = rockerHeight)
                }
                NavigationPad(viewModel, diameter = WideRemoteDPad.at(scale).dp)
                SoundToggle(viewModel, readings, height = soundToggleHeight(rockerHeight))
            }
        }
        val navKeys = measure(WideRemoteSlot.NavKeys) {
            NavKeys(viewModel, size = WideRemoteNavKey.at(scale).dp)
        }
        // The spare height goes between the groups (the display window starts on the same line as
        // the other tabs' first panels and the rail's first tab; see WidePadding), never less than
        // WideRemoteMinGap; when even the smallest keys don't fit, the tab scrolls.
        val groups = listOf(display, inputs, pad, navKeys, panels)
        val content = groups.sumOf { it.height }
        val gaps = groups.size - 1
        val height = maxOf(available, content + WideRemoteMinGap.dp.roundToPx() * gaps)
        val gap = (height - content) / gaps
        layout(width, height) {
            var y = 0
            groups.forEach { group ->
                group.placeRelative(Alignment.CenterHorizontally.align(group.width, width, layoutDirection), y)
                y += group.height + gap
            }
        }
    }
}

// Shows only the playing format's modes, from the projector's list when it gives one (see
// PictureModeList.kt). When nothing says what's playing, keep showing the last card (see
// ConnectionViewModel.picturePanel) rather than jumping to SDR. A fallback mode the projector would refuse fades and says why.
@Composable
private fun PictureModePanel(viewModel: ConnectionViewModel, readings: Map<String, String>, modifier: Modifier) {
    val panel = viewModel.picturePanel.collectAsState().value
    val dimmed = LocalKeysDimmed.current
    if (panel == null) {
        NothingPlayingPanel(modifier)
        return
    }
    RecessedPanel(modifier = modifier, label = "Picture mode", tag = "${panel.group.label} modes") {
        KeyGrid(panel.keys, columns = 4) { key, keyModifier ->
            val lock = key.lock
            TextKey(
                key.command.label,
                { if (lock != null) viewModel.showLockedSetting(lock) else viewModel.sendSetting(key.command) },
                if (lock != null && !dimmed) keyModifier.alpha(LockedKeyAlpha) else keyModifier,
                active = lock == null && isActive(key.command, readings),
                fontSize = if (key.command.label == "Energy Saving") energySavingLabelSize(13f).sp else 13.sp,
                // The split Remote's narrower boxes cut the longer names off on the Fold 6 (user 2026-10-27).
                shrinkToFit = true,
            )
        }
    }
}

// The one power key, always in the accent color (the user's choice): a tap turns the projector on; while it's
// on, holding the key turns it off — a stray tap mustn't end a film. See powerKeyMode. Whether
// it's off shows in the banner and the key's pulse.
//
// Amendment to design.md: the Remote tab's banner has no button for Off/WakeFailed (unlike the
// other tabs'), so the key pulses instead to draw the eye to the one key that fixes it. Not the
// security code states: Power can't fix those, so their banner keeps an Enter code button on the
// Remote tab too (see BannerContent.bannerButton). A slow (~2s) scale-and-glow "breathe", not a
// flash; skipped entirely when the system's "Remove animations" setting is on.
private const val PowerPulseDurationMs = 2000
private const val PowerPulseMaxScale = 0.07f
private const val PowerPulseMaxGlow = 0.4f
private const val PowerPulseMaxGrow = 0.35f

// How long the lit key must be held to turn the projector off, while a ring fills around it.
private const val PowerHoldMs = 1000

@Composable
private fun PowerKey(viewModel: ConnectionViewModel, size: Dp = 56.dp) {
    val colors = VMote.colors
    val availability by viewModel.availability.collectAsState()
    val mode = powerKeyMode(availability)
    val pulsing = powerKeyPulses(availability) && LocalPlatformUi.current.animationsEnabled()
    val phase: State<Float> = if (pulsing) {
        rememberInfiniteTransition(label = "powerPulse").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(PowerPulseDurationMs, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "powerPulsePhase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val holdProgress = remember { Animatable(0f) }
    // Set when a hold turned it off, so the release that follows isn't also taken as a tap (which
    // would show the "hold to turn off" hint just after it went off). Not Compose state: only
    // read in the click handler.
    val holdFired = remember { MutableRef(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val swipeLock = LocalSwipeLock.current
    val tapTimeoutMs = LocalPlatformUi.current.tapTimeoutMs
    // Purely visual, and purely draw-phase: drawBehind and graphicsLayer{} both defer reading
    // `phase` and `holdProgress` to the draw phase instead of the composable body, so the 60fps
    // animations never trigger recomposition. Neither affects the key's measured size either, so
    // the model wordmark beside it never moves — the glow and ring paint outside the key's own
    // circular clip instead of growing a real layout box.
    RoundIconKey(
        KeyIcons.Power,
        if (mode == PowerKeyMode.TURN_ON) "Power on" else "Power off, hold",
        {
            when {
                mode == PowerKeyMode.TURN_ON -> viewModel.onPowerPressed()
                holdFired.value -> holdFired.value = false
                else -> viewModel.showHoldToTurnOffHint()
            }
        },
        modifier = Modifier
            .then(
                if (mode == PowerKeyMode.TURN_OFF) {
                    Modifier
                        // Watches the press without consuming it, so the key still sinks and its
                        // tap (the hint) still fires on a short press.
                        .pointerInput(mode) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                holdFired.value = false
                                val hold = scope.launch {
                                    holdProgress.snapTo(0f)
                                    holdProgress.animateTo(1f, tween(PowerHoldMs, easing = LinearEasing))
                                    holdFired.value = true
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.powerOff()
                                }
                                // Like the repeating keys (see SwipeLock): once the key has been down
                                // for Android's tap timeout (the delay a key's press waits for inside a
                                // scrollable), a finger drifting sideways mustn't swipe the tab and
                                // cancel the hold. A quick flick that starts here is still a swipe.
                                // Let go however the gesture ends, including the key being disposed.
                                val lockSwipe = scope.launch {
                                    delay(tapTimeoutMs)
                                    swipeLock.hold(holdFired)
                                }
                                try {
                                    waitForUpOrCancellation()
                                } finally {
                                    hold.cancel()
                                    lockSwipe.cancel()
                                    swipeLock.letGo(holdFired)
                                    scope.launch { holdProgress.snapTo(0f) }
                                }
                            }
                        }
                        // Holding is awkward with TalkBack: offer turning off as an action instead.
                        .semantics {
                            customActions = listOf(CustomAccessibilityAction("Turn off") { viewModel.powerOff(); true })
                        }
                } else {
                    Modifier
                }
            )
            .drawBehind {
                if (pulsing) {
                    drawCircle(
                        color = colors.accent.copy(alpha = (phase.value * PowerPulseMaxGlow).coerceIn(0f, 1f)),
                        radius = this.size.minDimension / 2f * (1f + phase.value * PowerPulseMaxGrow),
                    )
                }
                val progress = holdProgress.value
                if (progress > 0f) {
                    val stroke = 4.dp.toPx()
                    val inset = -stroke * 1.5f
                    drawArc(
                        color = colors.accent,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(this.size.width - 2 * inset, this.size.height - 2 * inset),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
            .graphicsLayer {
                val s = 1f + phase.value * PowerPulseMaxScale
                scaleX = s
                scaleY = s
            },
        size = size,
        tone = KeyTone.Power,
    )
}

@Composable
private fun InputRow(
    viewModel: ConnectionViewModel,
    readings: Map<String, String>,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        InputKeys.forEach { (label, command) ->
            val weight = if (command == AwolCommands.INPUT_HOME) 1.5f else 1f
            RubberKey(
                onClick = { viewModel.sendSetting(command) },
                modifier = Modifier.weight(weight).height(height),
                active = isActive(command, readings),
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.5.sp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun NavigationPad(viewModel: ConnectionViewModel, diameter: Dp) {
    DPad(
        onUp = { viewModel.pressAndHold(AwolCommands.NAV_UP) },
        onDown = { viewModel.pressAndHold(AwolCommands.NAV_DOWN) },
        onLeft = { viewModel.pressAndHold(AwolCommands.NAV_LEFT) },
        onRight = { viewModel.pressAndHold(AwolCommands.NAV_RIGHT) },
        onOk = { viewModel.sendCommand(AwolCommands.NAV_OK) },
        diameter = diameter,
        onArrowRelease = viewModel::releaseHeldKey,
    )
}

@Composable
private fun NavKeys(viewModel: ConnectionViewModel, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RoundIconKey(KeyIcons.Return, "Return", { viewModel.sendCommand(AwolCommands.NAV_RETURN) }, size = size)
        RoundIconKey(KeyIcons.Home, "Home", { viewModel.sendCommand(AwolCommands.NAV_HOME) }, size = size)
        RoundIconKey(KeyIcons.Menu, "Menu", { viewModel.sendCommand(AwolCommands.NAV_MENU) }, size = size)
        RoundIconKey(KeyIcons.Settings, "Settings", { viewModel.sendCommand(AwolCommands.NAV_SETTINGS) }, size = size)
    }
}

@Composable
private fun VolumeRocker(viewModel: ConnectionViewModel, height: Dp, width: Dp = 56.dp) {
    Rocker(
        label = "VOL",
        topIcon = KeyIcons.Plus, topDescription = "Volume up",
        onTop = { viewModel.pressAndHold(AwolCommands.VOLUME_UP) },
        bottomIcon = KeyIcons.Minus, bottomDescription = "Volume down",
        onBottom = { viewModel.pressAndHold(AwolCommands.VOLUME_DOWN) },
        width = width,
        height = height,
        onRelease = viewModel::releaseHeldKey,
    )
}

// Volume presets: ▲/▼ send the next preset level (see stepVolumeLevel), one per tap. The number is
// the level just sent until the projector answers (see pendingVolumeLevel), else its %3VOLM reading.
@Composable
private fun VolumeLevelRocker(viewModel: ConnectionViewModel, readings: Map<String, String>, height: Dp, width: Dp = 56.dp) {
    val pending by viewModel.pendingVolumeLevel.collectAsState()
    val shown = pending ?: readings["VOLM"]?.toIntOrNull()
    val receiverLock by viewModel.receiverLockReading.collectAsState()
    LevelRocker(
        value = shown?.toString() ?: NO_VALUE,
        onUp = { viewModel.stepVolumeLevel(up = true, current = shown) },
        onDown = { viewModel.stepVolumeLevel(up = false, current = shown) },
        width = width,
        height = height,
        locked = receiverLock != null,
    )
}

// How long a tapped mute state is shown before falling back to the projector's reading.
private const val PENDING_MUTE_MS = 2_000L

// One key that mutes or unmutes, showing the projector's %1AVMT state (also when muted with the
// projector's own remote). A tap shows its new state at once; if the projector refuses it, the
// reading takes over again after a moment (see shownMuted). Unmuting at volume 0 takes one
// volume-up step as well (see ConnectionViewModel.toggleMute).
@Composable
private fun SoundToggle(viewModel: ConnectionViewModel, readings: Map<String, String>, height: Dp, width: Dp = 56.dp) {
    val reading = readings["AVMT"]
    var pending by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(reading) { if (pending != null && shownMuted(reading, null) == pending) pending = null }
    LaunchedEffect(pending) {
        if (pending != null) {
            delay(PENDING_MUTE_MS)
            pending = null
        }
    }
    val muted = shownMuted(reading, pending)
    TogglePill(
        icon = if (muted) KeyIcons.Mute else KeyIcons.Unmute,
        label = "SOUND",
        state = if (muted) "MUTED" else "ON",
        on = muted,
        description = if (muted) "Unmute" else "Mute",
        // Only a press that was let through shows its new state: with the projector off or out of
        // reach, nothing was sent, so the key keeps showing the projector's last reading.
        onClick = { if (viewModel.toggleMute(muted)) pending = !muted },
        width = width,
        height = height,
    )
}

// A foldable unfolded, either way up (splitRemoteShown): the compact Remote on the left; the
// readings, Picture mode, Black level and Scenes on the right. The right half scrolls on its own
// when Scenes runs past the bottom, and the Remote stays put (user 2026-10-27).
@Composable
private fun SplitRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>, presets: Boolean) {
    Row(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            CompactRemoteLayout(viewModel, readings, minHeight = maxHeight, maxWidth = maxWidth, presets = presets)
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(WidePadding),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            // Format is too long to share a box at this width (the Fold 6's "HDR10 · 10-bit · 4:2:0 ·
            // BT.2020"), so it gets the second box to itself; Laser sits at the right (user 2026-10-27).
            val (signal, format, laser, audio) = remoteReadings(readings)
            // Shrunk to fit rather than cut off, upright on the Fold 6 especially (user 2026-10-27).
            DisplayCells(listOf(signal.copy(weight = 1.4f), audio, laser.copy(weight = 0.6f)), shrinkToFit = true)
            DisplayCells(listOf(format), shrinkToFit = true)
            PictureModePanel(viewModel, readings, modifier = Modifier.fillMaxWidth())
            RecessedPanel(modifier = Modifier.fillMaxWidth(), label = "Black level") {
                KeyGrid(AwolCommands.ENHANCED_BLACK_LEVELS, columns = 4) { command, keyModifier ->
                    TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings))
                }
            }
            TabletScenes(viewModel, wide = false, keyHeight = TabletKeyHeight)
        }
    }
}
