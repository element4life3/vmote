package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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

        // This Box owns all the leftover vertical space, so the manual-IP controls below
        // stay pinned and reachable no matter how many projectors answer the broadcast.
        // An unweighted LazyColumn here would expand to fill the column once the list got
        // long enough and squeeze the manual entry — the one fallback for when discovery
        // misbehaves — off the bottom, with no outer scroll to reach it.
        Box(modifier = Modifier.weight(1f)) {
            if (uiState is ConnectionUiState.Found) {
                Column {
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
            }
        }

        Text("Or enter the projector's IP manually", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = manualIp,
            onValueChange = { manualIp = it },
            label = { Text("Projector IP address") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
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
