package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DiscoveryScreen(viewModel: ConnectionViewModel, uiState: ConnectionUiState) {
    var manualIp by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Find your Valerion projector", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { viewModel.search() }, enabled = uiState !is ConnectionUiState.Searching) {
            Text(if (uiState is ConnectionUiState.Searching) "Searching..." else "Search")
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (uiState is ConnectionUiState.Found) {
            Text("Found projectors", style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(uiState.projectors) { projector ->
                    ListItem(
                        headlineContent = { Text(projector.ipAddress) },
                        modifier = Modifier.clickable { viewModel.connectTo(projector.ipAddress) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Text("Or enter the projector's IP manually", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = manualIp,
            onValueChange = { manualIp = it },
            label = { Text("Projector IP address") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { viewModel.connectTo(manualIp) },
            enabled = manualIp.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Connect")
        }
    }
}
