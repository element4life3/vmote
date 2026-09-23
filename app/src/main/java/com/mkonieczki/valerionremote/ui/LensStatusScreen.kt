package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant
import kotlinx.coroutines.delay

// Pull-to-refresh runs one poll round; its replies arrive asynchronously with no "done" signal,
// so the indicator shows for a fixed time.
private const val REFRESH_INDICATOR_MS = 800L

private val STATUS_LABELS = linkedMapOf(
    "POWR" to "Power",
    "INPT" to "Input",
    "SINF" to "Signal",
    "PICT" to "Picture mode",
    "LASL" to "Laser",
    "FANS" to "Fan speed",
    "TEMP" to "Temperature",
    "LEDS" to "LED status",
)

private val StatusQueries = listOf(
    AwolCommands.POWER_QUERY,
    AwolCommands.INPUT_QUERY,
    AwolCommands.SIGNAL_INFO_QUERY,
    AwolCommands.PICTURE_MODE_QUERY,
    AwolCommands.LASER_LUMINANCE_QUERY,
    AwolCommands.FAN_SPEED_QUERY,
    AwolCommands.TEMPERATURE_QUERY,
    AwolCommands.LED_STATUS_QUERY,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensStatusScreen(viewModel: ConnectionViewModel, connectedIpAddress: String) {
    PollWhileVisible(viewModel, StatusQueries)
    val statusValues by viewModel.statusValues.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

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
        // must sit outside the scrollable content.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= WideLayoutMinWidth) {
                WideLensStatusLayout(viewModel, connectedIpAddress, statusValues)
            } else {
                CompactLensStatusLayout(viewModel, connectedIpAddress, statusValues, maxHeight)
            }
        }
    }
}

@Composable
private fun CompactLensStatusLayout(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
    minHeight: Dp,
) {
    // Scrollable: at large font sizes or in landscape the panels overflow a short screen.
    // Fill applies folded (spreads the panels across a tall cover screen); unfolded stays top-aligned.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .heightIn(min = minHeight)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        ConnectionCard(viewModel, connectedIpAddress)
        LensSection(viewModel, keyHeight = 68.dp)
        PanelLabel("Status")
        StatusDisplay(statusValues, rowPadding = 6.dp)
    }
}

// Connection and lens on the left, the readout on the right; both columns scroll together.
@Composable
private fun WideLensStatusLayout(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    statusValues: Map<String, String>,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ConnectionCard(viewModel, connectedIpAddress)
            LensSection(viewModel, keyHeight = 104.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelLabel("Status")
            StatusDisplay(statusValues, rowPadding = 14.dp)
        }
    }
}

@Composable
private fun StatusDisplay(statusValues: Map<String, String>, rowPadding: Dp) {
    DisplayRows(
        STATUS_LABELS.map { (code, label) -> DisplayItem(label, statusValues.shown(code)) },
        rowPadding = rowPadding,
    )
}

// "Connected" only means an address was recorded (ProjectorConnection opens its session
// lazily), so this card is where a user can see that nothing has come back and get out.
@Composable
private fun ConnectionCard(
    viewModel: ConnectionViewModel,
    connectedIpAddress: String,
    modifier: Modifier = Modifier,
) {
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    // Not "no readings right now": those also age out, e.g. ten seconds after Standby.
    val hasReplied by viewModel.hasReplied.collectAsState()
    var editingMac by rememberSaveable { mutableStateOf(false) }

    RecessedPanel(modifier = modifier, label = "Connection") {
        Text("Connected to $connectedIpAddress", style = MaterialTheme.typography.bodyMedium)
        if (!hasReplied) {
            Text(
                "No reply from the projector yet — check the IP and that it's on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = OnInkVariant,
            )
        }
        Text(
            wakeMacAddress?.let { "Wake from standby: MAC $it" }
                ?: "Add the projector's MAC address so Power On can wake it from standby.",
            style = MaterialTheme.typography.bodySmall,
            color = OnInkVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextKey("Disconnect", { viewModel.disconnect() }, Modifier.weight(1f), height = 40.dp)
            TextKey(
                if (wakeMacAddress == null) "Set MAC address" else "Change MAC",
                { editingMac = true },
                Modifier.weight(1f),
                height = 40.dp,
            )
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
private fun LensSection(viewModel: ConnectionViewModel, keyHeight: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelLabel("Lens")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LensKey(KeyIcons.LensShift, "Lens Shift", AwolCommands.LENS_SHIFT_MENU, viewModel, keyHeight, Modifier.weight(1f))
            LensKey(KeyIcons.Zoom, "Zoom", AwolCommands.ZOOM_MENU, viewModel, keyHeight, Modifier.weight(1f))
            LensKey(KeyIcons.Focus, "Focus", AwolCommands.FOCUS_MENU, viewModel, keyHeight, Modifier.weight(1f))
        }
        LensExplanation()
    }
}

@Composable
private fun LensKey(
    icon: ImageVector,
    label: String,
    command: AwolCommand,
    viewModel: ConnectionViewModel,
    height: Dp,
    modifier: Modifier,
) {
    RubberKey(
        onClick = { viewModel.sendCommand(command) },
        modifier = modifier.height(height),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // The label below already names the key for TalkBack.
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun LensExplanation(modifier: Modifier = Modifier) {
    Text(
        "Opens the projector's on-screen menu — adjust with the D-pad on the Remote tab.",
        style = MaterialTheme.typography.bodySmall,
        color = OnInkVariant,
        modifier = modifier
    )
}
