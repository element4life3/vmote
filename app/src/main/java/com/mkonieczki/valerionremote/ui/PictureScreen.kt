package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands

@Composable
fun PictureScreen(viewModel: ConnectionViewModel) {
    // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints must
    // sit outside the scrollable Column.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= WideLayoutMinWidth) {
            WidePictureLayout(viewModel)
        } else {
            CompactPictureLayout(viewModel)
        }
    }
}

@Composable
private fun CompactPictureLayout(viewModel: ConnectionViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        PictureModeGroup("SDR", AwolCommands.PICTURE_MODES_SDR, viewModel)
        PictureModeGroup("HDR", AwolCommands.PICTURE_MODES_HDR, viewModel)
        PictureModeGroup("HDR10+", AwolCommands.PICTURE_MODES_HDR10_PLUS, viewModel)
        PictureModeGroup("Dolby Vision", AwolCommands.PICTURE_MODES_DOLBY_VISION, viewModel)
    }
}

// Same four groups as the compact layout, split into two columns so neither is stuck three
// FlowRow-wraps deep on a wide screen. Each Column's own children (Text + FlowRow) don't use
// height weights, so nesting them under the shared verticalScroll here is safe.
@Composable
private fun WidePictureLayout(viewModel: ConnectionViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                PictureModeGroup("SDR", AwolCommands.PICTURE_MODES_SDR, viewModel)
                PictureModeGroup("HDR10+", AwolCommands.PICTURE_MODES_HDR10_PLUS, viewModel)
            }
            Column(modifier = Modifier.weight(1f)) {
                PictureModeGroup("HDR", AwolCommands.PICTURE_MODES_HDR, viewModel)
                PictureModeGroup("Dolby Vision", AwolCommands.PICTURE_MODES_DOLBY_VISION, viewModel)
            }
        }
    }
}

@Composable
private fun PictureModeGroup(title: String, modes: List<AwolCommand>, viewModel: ConnectionViewModel) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { command ->
            FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(command.label) })
        }
    }
}
