package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.net.pictureGroupOf
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

// Folded, only the input keys light up, so only the input is read.
private val FoldedRemoteQueries = listOf(AwolCommands.INPUT_QUERY)
private val UnfoldedRemoteQueries = listOf(
    AwolCommands.INPUT_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.ENHANCED_BLACK_LEVEL_QUERY,
)

// "Home Screen", not "Home": the round Home key below is the remote's HOME button, and two
// identically-labelled keys doing different things on one screen is a trap.
private val InputKeys = listOf(
    "HOME SCREEN" to AwolCommands.INPUT_HOME,
    "HDMI 1" to AwolCommands.INPUT_HDMI1,
    "HDMI 2" to AwolCommands.INPUT_HDMI2,
    "HDMI 3" to AwolCommands.INPUT_HDMI3,
)

@Composable
fun RemoteScreen(viewModel: ConnectionViewModel) {
    val readings by viewModel.statusValues.collectAsState()
    // See AdaptiveLayout.kt for why 600dp and why this must sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= WideLayoutMinWidth) {
            PollWhileVisible(viewModel, UnfoldedRemoteQueries)
            WideRemoteLayout(viewModel, readings, minHeight = maxHeight)
        } else {
            PollWhileVisible(viewModel, FoldedRemoteQueries)
            CompactRemoteLayout(viewModel, readings, minHeight = maxHeight)
        }
    }
}

@Composable
private fun CompactRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>, minHeight: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // Stretches the content (not just the viewport) to fill tall screens like the Fold's
            // cover screen, so the groups spread out instead of leaving a dead band at the
            // bottom; still scrolls normally when the content is taller than this.
            .heightIn(min = minHeight)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PowerKey(viewModel)
            Text(
                "VALERION",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 3.5.sp),
                color = OnInkVariant,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            StandbyKey(viewModel)
        }
        InputRow(viewModel, readings, height = 36.dp)
        NavigationPad(viewModel, diameter = 188.dp)
        NavKeys(viewModel, size = 48.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            VolumeRocker(viewModel, height = 108.dp)
            SoundRocker(viewModel, height = 108.dp)
        }
    }
}

// Unfolded (see docs/superpowers/mockups/2026-09-23-unfolded-remote.html): a display window,
// power + inputs, the pad between the two rockers, the round keys, then the picture-mode and
// black-level panels that use the rest of the inner screen.
@Composable
private fun WideRemoteLayout(viewModel: ConnectionViewModel, readings: Map<String, String>, minHeight: Dp) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // Stretches the content (not just the viewport) to fill tall screens like the Fold's
            // inner screen, so the groups spread out instead of leaving a dead band at the
            // bottom; still scrolls normally when the content is taller than this.
            .heightIn(min = minHeight)
            .padding(20.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        DisplayCells(
            listOf(
                DisplayItem("Input", readings.shown("INPT"), weight = 0.8f),
                DisplayItem("Signal", readings.shown("SINF"), weight = 1.5f),
                DisplayItem("Picture", readings.shown("PICT"), weight = 1.2f),
                DisplayItem("Laser", readings.shown("LASL"), weight = 0.7f),
            )
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PowerKey(viewModel)
            StandbyKey(viewModel)
            InputRow(viewModel, readings, height = 40.dp, modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VolumeRocker(viewModel, height = 124.dp)
            NavigationPad(viewModel, diameter = 220.dp)
            SoundRocker(viewModel, height = 124.dp)
        }
        NavKeys(viewModel, size = 52.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PictureModePanel(viewModel, readings, modifier = Modifier.weight(1.75f))
            RecessedPanel(modifier = Modifier.weight(1f), label = "Black level") {
                KeyGrid(AwolCommands.ENHANCED_BLACK_LEVELS, columns = 2) { command, keyModifier ->
                    TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings))
                }
            }
        }
    }
}

// Shows only the group for what's playing. When the group can't be told (nothing fresh, or a
// mode name we don't recognise), keep showing the last one rather than jumping to SDR.
@Composable
private fun PictureModePanel(viewModel: ConnectionViewModel, readings: Map<String, String>, modifier: Modifier) {
    val detected = pictureGroupOf(readings["PICT"], readings["SINF"])
    var lastGroup by rememberSaveable { mutableStateOf(PictureGroup.SDR) }
    LaunchedEffect(detected) { if (detected != null) lastGroup = detected }
    val group = detected ?: lastGroup
    RecessedPanel(modifier = modifier, label = "Picture mode", tag = "${group.label} modes") {
        KeyGrid(group.modes.energySavingLast(), columns = 4, span = { if (it.label == "Energy Saving") 2 else 1 }) { command, keyModifier ->
            TextKey(command.label, { viewModel.sendSetting(command) }, keyModifier, active = isActive(command, readings))
        }
    }
}

@Composable
private fun PowerKey(viewModel: ConnectionViewModel) {
    RoundIconKey(KeyIcons.Power, "Power on", { viewModel.powerOn() }, size = 56.dp, tone = KeyTone.Power)
}

@Composable
private fun StandbyKey(viewModel: ConnectionViewModel) {
    RoundIconKey(KeyIcons.Standby, "Standby", { viewModel.sendCommand(AwolCommands.POWER_STANDBY) }, size = 56.dp)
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
        onUp = { viewModel.sendCommand(AwolCommands.NAV_UP) },
        onDown = { viewModel.sendCommand(AwolCommands.NAV_DOWN) },
        onLeft = { viewModel.sendCommand(AwolCommands.NAV_LEFT) },
        onRight = { viewModel.sendCommand(AwolCommands.NAV_RIGHT) },
        onOk = { viewModel.sendCommand(AwolCommands.NAV_OK) },
        diameter = diameter,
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
private fun VolumeRocker(viewModel: ConnectionViewModel, height: Dp) {
    Rocker(
        label = "VOL",
        topIcon = KeyIcons.Plus, topDescription = "Volume up",
        onTop = { viewModel.sendCommand(AwolCommands.VOLUME_UP) },
        bottomIcon = KeyIcons.Minus, bottomDescription = "Volume down",
        onBottom = { viewModel.sendCommand(AwolCommands.VOLUME_DOWN) },
        height = height,
    )
}

// Mute and Unmute stay separate (top and bottom of the rocker) rather than one toggle: nothing
// reads the projector's mute state, so a toggle would have to guess.
@Composable
private fun SoundRocker(viewModel: ConnectionViewModel, height: Dp) {
    Rocker(
        label = "SOUND",
        topIcon = KeyIcons.Mute, topDescription = "Mute",
        onTop = { viewModel.sendCommand(AwolCommands.MUTE_ON) },
        bottomIcon = KeyIcons.Unmute, bottomDescription = "Unmute",
        onBottom = { viewModel.sendCommand(AwolCommands.MUTE_OFF) },
        height = height,
    )
}
