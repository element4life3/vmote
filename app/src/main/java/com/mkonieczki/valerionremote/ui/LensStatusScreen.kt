package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import kotlinx.coroutines.delay

// The projector sends unsolicited UDP replies to refreshStatus()'s queries and never signals
// "done", so there's nothing to await; show the pull-to-refresh indicator for a fixed duration
// instead of leaving it permanently off.
private const val REFRESH_INDICATOR_MS = 800L

private val STATUS_LABELS = linkedMapOf(
    "POWR" to "Power",
    "INPT" to "Input",
    "SINF" to "Signal",
    "FANS" to "Fan speed",
    "TEMP" to "Temperature",
    "LEDS" to "LED status",
)

private fun friendlyValue(code: String, raw: String): String = when (code) {
    "POWR" -> when (raw) {
        "0" -> "Standby"; "1" -> "On"; "2" -> "Off"; else -> raw
    }
    "INPT" -> when (raw) {
        "30" -> "Home"; "31" -> "HDMI 1"; "32" -> "HDMI 2"; "33" -> "HDMI 3"; else -> raw
    }
    "LEDS" -> when (raw) {
        "0" -> "Normal"; "1" -> "Overtemperature"; "2" -> "Open circuit"
        "3" -> "Fan error"; "4" -> "Startup error"; "6" -> "Obstacle detection"
        else -> raw
    }
    else -> raw
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensStatusScreen(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    val statusValues by viewModel.statusValues.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.refreshStatus() }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(REFRESH_INDICATOR_MS)
            isRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            viewModel.refreshStatus()
            isRefreshing = true
        },
        modifier = Modifier.fillMaxSize()
    ) {
        // Scrollable like the other three screens: the lens buttons, the explanatory line and
        // the six-row status card together overflow a short screen in landscape or at large
        // accessibility font sizes, and without this there is no way to reach the rest.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // A dead UDP "connection" is otherwise invisible: send() to an unroutable address
            // succeeds silently, so this is the only place a user can tell nothing has come
            // back and get out of it.
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Connected to $connectedIpAddress", style = MaterialTheme.typography.bodyMedium)
                    if (statusValues.isEmpty()) {
                        Text(
                            "No reply from the projector yet — check the IP and that it's on the same Wi-Fi.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    TextButton(
                        onClick = { viewModel.disconnect() },
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Disconnect")
                    }
                }
            }

            Text(
                "Lens",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.LENS_SHIFT_MENU) }, modifier = Modifier.weight(1f)) {
                    Text("Lens Shift")
                }
                OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.ZOOM_MENU) }, modifier = Modifier.weight(1f)) {
                    Text("Zoom")
                }
                OutlinedButton(onClick = { viewModel.sendCommand(AwolCommands.FOCUS_MENU) }, modifier = Modifier.weight(1f)) {
                    Text("Focus")
                }
            }
            Text(
                "Opens the projector's on-screen menu — adjust with the D-pad on the Remote tab.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp)
            )

            Text("Status", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
            Card {
                Column(modifier = Modifier.padding(16.dp)) {
                    STATUS_LABELS.forEach { (code, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                statusValues[code]?.let { friendlyValue(code, it) } ?: "—",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}
