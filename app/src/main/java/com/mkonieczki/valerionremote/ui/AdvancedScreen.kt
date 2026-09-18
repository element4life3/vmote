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

    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= WideLayoutMinWidth) {
            WideAdvancedLayout(viewModel, luminance, onLuminanceChange = { luminance = it })
        } else {
            CompactAdvancedLayout(viewModel, luminance, onLuminanceChange = { luminance = it })
        }
    }
}

@Composable
private fun CompactAdvancedLayout(
    viewModel: ConnectionViewModel,
    luminance: Float,
    onLuminanceChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        LuminanceSlider(viewModel, luminance, onLuminanceChange)

        ChipGroup("Enhanced Black Level", AwolCommands.ENHANCED_BLACK_LEVELS, viewModel)
        ChipGroup("Motion Enhancement", AwolCommands.MOTION_ENHANCEMENTS, viewModel)
        ChipGroup("Gamma", AwolCommands.GAMMA_OPTIONS, viewModel)
        ChipGroup("Dynamic Tone Mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, viewModel)
        ChipGroup("Color Temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, viewModel)
    }
}

// The slider stays full width at the top (it benefits from the extra width); the five chip
// groups split into two columns below. Column children are Text + FlowRow only, no height
// weights, so this is safe under the shared verticalScroll.
@Composable
private fun WideAdvancedLayout(
    viewModel: ConnectionViewModel,
    luminance: Float,
    onLuminanceChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        LuminanceSlider(viewModel, luminance, onLuminanceChange)

        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                ChipGroup("Enhanced Black Level", AwolCommands.ENHANCED_BLACK_LEVELS, viewModel)
                ChipGroup("Motion Enhancement", AwolCommands.MOTION_ENHANCEMENTS, viewModel)
                ChipGroup("Gamma", AwolCommands.GAMMA_OPTIONS, viewModel)
            }
            Column(modifier = Modifier.weight(1f)) {
                ChipGroup("Dynamic Tone Mapping", AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS, viewModel)
                ChipGroup("Color Temperature", AwolCommands.COLOR_TEMPERATURE_OPTIONS, viewModel)
            }
        }
    }
}

@Composable
private fun LuminanceSlider(
    viewModel: ConnectionViewModel,
    luminance: Float,
    onLuminanceChange: (Float) -> Unit,
) {
    Text("Laser Luminance: ${luminance.toInt()}", style = MaterialTheme.typography.labelLarge)
    Slider(
        value = luminance,
        onValueChange = onLuminanceChange,
        onValueChangeFinished = { viewModel.sendCommand(AwolCommands.laserLuminance(luminance.toInt())) },
        valueRange = 0f..10f,
        steps = 9,
    )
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
