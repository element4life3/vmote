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

@Composable
private fun PictureModeGroup(title: String, modes: List<AwolCommand>, viewModel: ConnectionViewModel) {
    Text(title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { command ->
            FilterChip(selected = false, onClick = { viewModel.sendCommand(command) }, label = { Text(command.label) })
        }
    }
}
