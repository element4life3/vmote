package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.VMote
import kotlinx.coroutines.delay

// Pull-to-refresh runs one poll round; its replies arrive asynchronously with no "done" signal,
// so the indicator shows for a fixed time.
private const val REFRESH_INDICATOR_MS = 800L

private val STATUS_LABELS = linkedMapOf(
    "POWR" to "Power",
    "INPT" to "Input",
    "SINF" to "Signal",
    // Not a query of its own: worked out from the same %3SINF reply as Signal.
    FORMAT_ROW to "Format",
    "PICT" to "Picture mode",
    "LASL" to "Laser",
    "FANS" to "Fan speed",
    "TEMP" to "Temperature",
    "LEDS" to "LED status",
)

// POWR first: see RemoteScreen's queries.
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
    // The readout's rows tighten (statusRowPadding) so the tab fits the cover screen without
    // scrolling, banner or not: measure the rest and the readout's unpadded height, then share
    // out what's left. Converges in one step — the unpadded height doesn't depend on the padding
    // (as long as it's worked out in laid-out pixels: statusRowsNaturalDp).
    // Still scrollable: at very large font sizes or in landscape nothing can make it fit.
    val density = LocalDensity.current
    var cardHeight by remember { mutableStateOf(0.dp) }
    var labelHeight by remember { mutableStateOf(0.dp) }
    var rowsNatural by remember { mutableStateOf(0.dp) }
    // The first frame can only guess the padding (nothing's measured yet), so it's drawn
    // transparent; the second, with the real padding, is the first one seen. Without this the
    // rows visibly slid up as the tab opened. Decided here, from the values this frame is laid
    // out with — not from a flag set during layout, which the same frame's draw already sees.
    val measured = rowsNatural > 0.dp
    val outerPadding = 16.dp
    val rowPadding = statusRowPadding(
        availableDp = (minHeight - outerPadding * 2).value,
        otherContentDp = (cardHeight + labelHeight).value,
        rowsNaturalDp = rowsNatural.value,
        rowCount = STATUS_LABELS.size,
    ).dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .heightIn(min = minHeight)
            .graphicsLayer { alpha = if (measured) 1f else 0f }
            .padding(outerPadding),
        // Fill applies folded (spreads the panels across a tall cover screen); unfolded stays top-aligned.
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        ConnectionCard(
            viewModel,
            connectedIpAddress,
            modifier = Modifier.onSizeChanged { cardHeight = with(density) { it.height.toDp() } },
        )
        PanelLabel("Status", Modifier.onSizeChanged { labelHeight = with(density) { it.height.toDp() } })
        StatusDisplay(
            statusValues,
            rowPadding = rowPadding,
            modifier = Modifier.onSizeChanged {
                rowsNatural = statusRowsNaturalDp(it.height, rowPadding.value, STATUS_LABELS.size, density.density).dp
            },
        )
    }
}

// Connection on the left, the readout on the right; both columns scroll together.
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
            .padding(WidePadding),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ConnectionCard(viewModel, connectedIpAddress, modifier = Modifier.weight(1f))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelLabel("Status")
            StatusDisplay(statusValues, rowPadding = 14.dp)
        }
    }
}

@Composable
private fun StatusDisplay(statusValues: Map<String, String>, rowPadding: Dp, modifier: Modifier = Modifier) {
    DisplayRows(
        STATUS_LABELS.map { (code, label) -> DisplayItem(label, statusValues.shown(code)) },
        modifier = modifier,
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
    val colors = VMote.colors
    val wakeMacAddress by viewModel.wakeMacAddress.collectAsState()
    val securityCodeSaved by viewModel.securityCodeSaved.collectAsState()
    // Not "no readings right now": those also age out, e.g. ten seconds after Standby.
    val hasReplied by viewModel.hasReplied.collectAsState()

    RecessedPanel(modifier = modifier, label = "Connection") {
        Text("Connected to $connectedIpAddress", style = MaterialTheme.typography.bodyMedium)
        if (!hasReplied) {
            Text(
                "No reply from the projector yet — check the IP and that it's on the same Wi-Fi.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        DisplayRows(
            listOf(
                DisplayItem("MAC address", wakeMacAddress ?: "Not set"),
                DisplayItem("Security code", if (securityCodeSaved) "Saved" else "None"),
            ),
        )
        // Disconnect, the MAC and the security code aren't projector commands — they work while
        // off (design.md), and they are how the MAC and security code get changed, so these keys
        // must not look inactive like the rest of the (genuinely blocked) UI.
        CompositionLocalProvider(LocalKeysDimmed provides false) {
            // One row: a second row of keys was what tipped the cover screen into scrolling.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextKey(
                    if (wakeMacAddress == null) "Add MAC" else "Change MAC",
                    { viewModel.openMacSettings() },
                    Modifier.weight(1f),
                    height = 40.dp,
                )
                TextKey("Security code", { viewModel.openCodeSettings() }, Modifier.weight(1f), height = 40.dp)
                TextKey("Disconnect", { viewModel.disconnect() }, Modifier.weight(1f), height = 40.dp)
            }
        }
    }
}
