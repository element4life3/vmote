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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.sendCommand(AwolCommands.POWER_ON) }, modifier = Modifier.weight(1f)) {
                Text("Power On")
            }
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.POWER_STANDBY) }, modifier = Modifier.weight(1f)) {
                Text("Standby")
            }
        }

        Text("Input", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        Text("Volume", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.VOLUME_DOWN) }, modifier = Modifier.weight(1f)) {
                Text("Vol −")
            }
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.VOLUME_UP) }, modifier = Modifier.weight(1f)) {
                Text("Vol +")
            }
        }
        // Mute and Unmute are separate buttons rather than one toggle: nothing queries the
        // projector's mute state, so a toggle would have to guess, and a guess that's wrong
        // leaves the user pressing a button that does the opposite of its label.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 8.dp)
        ) {
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.MUTE_ON) }, modifier = Modifier.weight(1f)) {
                Text("Mute")
            }
            OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.MUTE_OFF) }, modifier = Modifier.weight(1f)) {
                Text("Unmute")
            }
        }

        Text("Navigate", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_UP) }, modifier = Modifier.size(56.dp)) { Text("▲") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_LEFT) }, modifier = Modifier.size(56.dp)) { Text("◀") }
                Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_OK) }, modifier = Modifier.size(56.dp)) { Text("OK") }
                Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_RIGHT) }, modifier = Modifier.size(56.dp)) { Text("▶") }
            }
            Button(onClick = { viewModel.sendCommand(AwolCommands.NAV_DOWN) }, modifier = Modifier.size(56.dp)) { Text("▼") }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
            listOf(
                "Return" to AwolCommands.NAV_RETURN,
                "Menu" to AwolCommands.NAV_MENU,
                "Settings" to AwolCommands.NAV_SETTINGS,
                "Home" to AwolCommands.NAV_HOME,
            ).forEach { (label, command) ->
                OutlinedButton(onClick = { viewModel.sendCommand(command) }) { Text(label) }
            }
        }
    }
}
