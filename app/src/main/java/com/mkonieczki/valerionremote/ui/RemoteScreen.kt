package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands

@Composable
fun RemoteScreen(viewModel: ConnectionViewModel) {
    // See AdaptiveLayout.kt for why 600dp and why it must live outside the scrollable Column:
    // a verticalScroll parent gives its child unbounded height, which would make maxHeight
    // (though not maxWidth) meaningless for a BoxWithConstraints nested inside it.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= WideLayoutMinWidth) {
            WideRemoteLayout(viewModel)
        } else {
            CompactRemoteLayout(viewModel)
        }
    }
}

@Composable
private fun CompactRemoteLayout(viewModel: ConnectionViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        PowerRow(viewModel)

        Text("Input", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        InputChips(viewModel)

        Text("Volume", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        VolumeButtons(viewModel)
        MuteButtons(viewModel, modifier = Modifier.padding(top = 8.dp))

        Text("Navigate", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        DPad(viewModel, modifier = Modifier.fillMaxWidth())

        MenuButtons(viewModel, modifier = Modifier.padding(top = 12.dp))
    }
}

// Matches an approved mockup: power + input share a row at the top, then volume/navigate/menu
// split into three columns below. The centre D-pad column is left unweighted so it sizes to
// its own content (three 56dp buttons wide); the side columns share the rest of the width.
@Composable
private fun WideRemoteLayout(viewModel: ConnectionViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            PowerRow(viewModel, modifier = Modifier.weight(1f))
            InputChips(viewModel, modifier = Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.padding(top = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Volume", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 8.dp))
                VolumeColumn(viewModel)
            }
            Column {
                Text("Navigate", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 8.dp))
                DPad(viewModel)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Menu", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 8.dp))
                MenuColumn(viewModel)
            }
        }
    }
}

@Composable
private fun PowerRow(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { viewModel.sendCommand(AwolCommands.POWER_ON) }, modifier = Modifier.weight(1f)) {
            Text("Power On")
        }
        OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.POWER_STANDBY) }, modifier = Modifier.weight(1f)) {
            Text("Standby")
        }
    }
}

@Composable
private fun InputChips(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            // "Home Screen", not "Home": the Navigate row below has its own Home button
            // (the remote's HOME key), and two identically-labelled buttons doing
            // different things on one screen is a trap.
            "Home Screen" to AwolCommands.INPUT_HOME,
            "HDMI 1" to AwolCommands.INPUT_HDMI1,
            "HDMI 2" to AwolCommands.INPUT_HDMI2,
            "HDMI 3" to AwolCommands.INPUT_HDMI3,
        ).forEach { (label, command) ->
            FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(label) })
        }
    }
}

// Row pairs, used by the compact layout (unchanged from before this refactor). The wide
// layout instead stacks the same four atomic buttons vertically via VolumeColumn below —
// both call the same VolDownButton/VolUpButton/MuteOnButton/MuteOffButton so the command
// wiring exists in exactly one place.
@Composable
private fun VolumeButtons(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VolDownButton(viewModel, Modifier.weight(1f))
        VolUpButton(viewModel, Modifier.weight(1f))
    }
}

// Mute and Unmute are separate buttons rather than one toggle: nothing queries the
// projector's mute state, so a toggle would have to guess, and a guess that's wrong
// leaves the user pressing a button that does the opposite of its label.
@Composable
private fun MuteButtons(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MuteOnButton(viewModel, Modifier.weight(1f))
        MuteOffButton(viewModel, Modifier.weight(1f))
    }
}

@Composable
private fun VolumeColumn(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VolDownButton(viewModel, Modifier.fillMaxWidth())
        VolUpButton(viewModel, Modifier.fillMaxWidth())
        MuteOnButton(viewModel, Modifier.fillMaxWidth())
        MuteOffButton(viewModel, Modifier.fillMaxWidth())
    }
}

@Composable
private fun VolDownButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.VOLUME_DOWN) }, modifier = modifier) { Text("Vol −") }
}

@Composable
private fun VolUpButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.VOLUME_UP) }, modifier = modifier) { Text("Vol +") }
}

@Composable
private fun MuteOnButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.MUTE_ON) }, modifier = modifier) { Text("Mute") }
}

@Composable
private fun MuteOffButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.MUTE_OFF) }, modifier = modifier) { Text("Unmute") }
}

// modifier is applied to the outer Column, not baked in as fillMaxWidth: the compact layout
// wants the cross centred under a full-width heading, but the wide layout's centre column
// must size to its own content (three 56dp buttons wide) so the side columns can share the
// rest of the row via weight(1f) — an unweighted fillMaxWidth child would otherwise claim
// all the remaining Row width before the weighted siblings are measured.
@Composable
private fun DPad(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        DPadButton("▲") { viewModel.sendCommand(AwolCommands.NAV_UP) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DPadButton("◀") { viewModel.sendCommand(AwolCommands.NAV_LEFT) }
            DPadButton("OK") { viewModel.sendCommand(AwolCommands.NAV_OK) }
            DPadButton("▶") { viewModel.sendCommand(AwolCommands.NAV_RIGHT) }
        }
        DPadButton("▼") { viewModel.sendCommand(AwolCommands.NAV_DOWN) }
    }
}

// No content padding: Button's default 24dp per side leaves a 56dp circle only 8dp for its
// label, which broke "OK" onto two lines.
@Composable
private fun DPadButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.size(56.dp), contentPadding = PaddingValues(0.dp)) {
        Text(label)
    }
}

// FlowRow of unweighted buttons, used by the compact layout (unchanged from before this
// refactor). The wide layout stacks the same four atomic buttons vertically via MenuColumn.
@Composable
private fun MenuButtons(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReturnButton(viewModel)
        MenuButton(viewModel)
        SettingsButton(viewModel)
        HomeButton(viewModel)
    }
}

@Composable
private fun MenuColumn(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReturnButton(viewModel, Modifier.fillMaxWidth())
        MenuButton(viewModel, Modifier.fillMaxWidth())
        SettingsButton(viewModel, Modifier.fillMaxWidth())
        HomeButton(viewModel, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ReturnButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.NAV_RETURN) }, modifier = modifier) { Text("Return") }
}

@Composable
private fun MenuButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.NAV_MENU) }, modifier = modifier) { Text("Menu") }
}

@Composable
private fun SettingsButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.NAV_SETTINGS) }, modifier = modifier) { Text("Settings") }
}

@Composable
private fun HomeButton(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.NAV_HOME) }, modifier = modifier) { Text("Home") }
}
