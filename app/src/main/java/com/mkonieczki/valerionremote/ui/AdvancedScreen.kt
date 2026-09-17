package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands

@Composable
fun AdvancedScreen(viewModel: ConnectionViewModel) {
    var luminance by remember { mutableFloatStateOf(5f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Laser Luminance: ${luminance.toInt()}", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = luminance,
            onValueChange = { luminance = it },
            onValueChangeFinished = { viewModel.sendCommand(AwolCommands.laserLuminance(luminance.toInt())) },
            valueRange = 0f..10f,
            steps = 9,
        )

        ChipGroup("Enhanced Black Level", AwolCommands.ENHANCED_BLACK_LEVELS, viewModel)
        ChipGroup("Motion Enhancement", AwolCommands.MOTION_ENHANCEMENTS, viewModel)
        ChipGroup("Gamma", AwolCommands.GAMMA_OPTIONS, viewModel)
        ChipGroup("Dynamic Tone Mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, viewModel)
        ChipGroup("Color Temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, viewModel)
    }
}

@Composable
private fun ChipGroup(title: String, options: List<AwolCommand>, viewModel: ConnectionViewModel) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { command ->
            FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(command.label) })
        }
    }
}
