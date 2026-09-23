package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.formatFanSpeeds
import com.mkonieczki.valerionremote.net.formatSignalInfo
import com.mkonieczki.valerionremote.net.formatTemperatures
import kotlinx.coroutines.delay

// refreshStatus()'s replies arrive asynchronously on the connection's responses flow, with no
// "done" signal, so there's nothing to await; show the pull-to-refresh indicator for a fixed duration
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
    "SINF" -> formatSignalInfo(raw) ?: raw
    "FANS" -> formatFanSpeeds(raw) ?: "—"
    "TEMP" -> formatTemperatures(raw) ?: "—"
    else -> raw
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensStatusScreen(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    val statusValues by viewModel.statusValues.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    PollWhileVisibleCompat(viewModel)

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(REFRESH_INDICATOR_MS)
            isRefreshing = false
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            viewModel.pollNow()
            isRefreshing = true
        },
        modifier = Modifier.fillMaxSize()
    ) {
        // See AdaptiveLayout.kt for the shared 600dp breakpoint and why BoxWithConstraints
        // must sit outside the scrollable content (here, outside both layouts' Row/Column).
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= WideLayoutMinWidth) {
                WideLensStatusLayout(viewModel, connectedIpAddress, statusValues)
            } else {
                CompactLensStatusLayout(viewModel, connectedIpAddress, statusValues)
            }
        }
    }
}

@Composable
private fun CompactLensStatusLayout(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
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
        ConnectionCard(viewModel, connectedIpAddress, statusValues)

        LensHeading()
        LensButtons(viewModel)
        LensExplanation(modifier = Modifier.padding(top = 8.dp))

        StatusHeading()
        StatusCard(statusValues)
    }
}

// Two columns instead of one long stack: connection + lens controls on the left, the status
// card on the right, so both are visible without scrolling past one to see the other. The
// verticalScroll here applies to the Row as a whole (both columns scroll together); weight(1f)
// on the two Columns is width-axis only, and neither column's own children use height weights,
// so this is safe under the unbounded height the scroll modifier imposes.
@Composable
private fun WideLensStatusLayout(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            ConnectionCard(viewModel, connectedIpAddress, statusValues)

            LensHeading()
            LensButtons(viewModel)
            LensExplanation(modifier = Modifier.padding(top = 8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            StatusHeading()
            StatusCard(statusValues)
        }
    }
}

// "Connected" only means an address was recorded (ProjectorConnection opens its session
// lazily), so this card is where a user can see that nothing has come back and get out.
@Composable
private fun ConnectionCard(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    var editingMac by rememberSaveable { mutableStateOf(false) }

    Card(modifier = modifier) {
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text("Wake from standby", style = MaterialTheme.typography.labelLarge)
            Text(
                wakeMacAddress?.let { "MAC address $it" }
                    ?: "Add the projector's MAC address so Power On can wake it from standby.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
            TextButton(onClick = { editingMac = true }, modifier = Modifier.padding(top = 4.dp)) {
                Text(if (wakeMacAddress == null) "Set MAC address" else "Change")
            }
        }
    }

    if (editingMac) {
        WakeMacDialog(
            initial = wakeMacAddress.orEmpty(),
            onSave = viewModel::setWakeMacAddress,
            onRemove = if (wakeMacAddress == null) null else {
                { viewModel.clearWakeMacAddress(); editingMac = false }
            },
            onDismiss = { editingMac = false }
        )
    }
}

@Composable
private fun WakeMacDialog(
    initial: String,
    onSave: (String) -> Boolean,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var input by rememberSaveable { mutableStateOf(initial) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    val save = { if (onSave(input)) onDismiss() else invalid = true }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Projector MAC address") },
        text = {
            Column {
                Text(
                    "In standby the projector goes offline, so Power On wakes it using its MAC address. " +
                        "You'll find it in the projector's settings, on the network or About screen.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; invalid = false },
                    label = { Text("MAC address") },
                    placeholder = { Text("a1:b2:c3:d4:e5:f6") },
                    singleLine = true,
                    isError = invalid,
                    supportingText = if (invalid) {
                        { Text("Enter the 12-character address, like a1:b2:c3:d4:e5:f6") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = save) { Text("Save") } },
        dismissButton = {
            Row {
                if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun LensHeading(modifier: Modifier = Modifier) {
    Text(
        "Lens",
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier.padding(top = 24.dp, bottom = 8.dp)
    )
}

@Composable
private fun LensButtons(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    // Three equal buttons get ~100dp each on the cover screen; Button's default 24dp side
    // padding left "Lens Shift" too little room and wrapped it onto two lines.
    val padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { viewModel.sendCommand(AwolCommands.LENS_SHIFT_MENU) },
            modifier = Modifier.weight(1f),
            contentPadding = padding
        ) {
            Text("Lens Shift")
        }
        OutlinedButton(
            onClick = { viewModel.sendCommand(AwolCommands.ZOOM_MENU) },
            modifier = Modifier.weight(1f),
            contentPadding = padding
        ) {
            Text("Zoom")
        }
        OutlinedButton(
            onClick = { viewModel.sendCommand(AwolCommands.FOCUS_MENU) },
            modifier = Modifier.weight(1f),
            contentPadding = padding
        ) {
            Text("Focus")
        }
    }
}

@Composable
private fun LensExplanation(modifier: Modifier = Modifier) {
    Text(
        "Opens the projector's on-screen menu — adjust with the D-pad on the Remote tab.",
        style = MaterialTheme.typography.bodySmall,
        modifier = modifier
    )
}

@Composable
private fun StatusHeading(modifier: Modifier = Modifier) {
    Text("Status", style = MaterialTheme.typography.labelLarge, modifier = modifier.padding(top = 24.dp, bottom = 8.dp))
}

@Composable
private fun StatusCard(statusValues: Map<String, String>, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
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

// Temporary until Task 8: poll the Status tab's readings while it is shown.
@Composable
private fun PollWhileVisibleCompat(viewModel: ConnectionViewModel) {
    DisposableEffect(Unit) {
        val job = viewModel.startPolling(
            listOf(
                AwolCommands.POWER_QUERY,
                AwolCommands.INPUT_QUERY,
                AwolCommands.SIGNAL_INFO_QUERY,
                AwolCommands.FAN_SPEED_QUERY,
                AwolCommands.TEMPERATURE_QUERY,
                AwolCommands.LED_STATUS_QUERY,
            )
        )
        onDispose { viewModel.stopPolling(job) }
    }
}
