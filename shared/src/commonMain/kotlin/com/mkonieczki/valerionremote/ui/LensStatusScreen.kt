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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.ui.components.*
import com.mkonieczki.valerionremote.ui.theme.VMote
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Pull-to-refresh runs one poll round; its replies arrive asynchronously with no "done" signal,
// so the indicator shows for a fixed time.
private const val REFRESH_INDICATOR_MS = 800L

// The readout, in two panels: what's coming in, and the projector itself.
private val SIGNAL_LABELS = linkedMapOf(
    "INPT" to "Input",
    "SINF" to "Signal",
    // Not queries of their own: worked out from the same %3SINF reply as Signal.
    FORMAT_ROW to "Format",
    AUDIO_ROW to "Audio",
    "PICT" to "Picture mode",
)
private val PROJECTOR_LABELS = linkedMapOf(
    "POWR" to "Power",
    "LASL" to "Laser",
    "FANS" to "Fan speed",
    "TEMP" to "Temperature",
    "LEDS" to "LED status",
)
private val STATUS_ROW_COUNT = SIGNAL_LABELS.size + PROJECTOR_LABELS.size

// Between the Now playing card, the two panels and the footer.
private val StatusSectionGap = 12.dp

// POWR first: see RemoteScreen's queries.
val StatusQueries = listOf(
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
fun LensStatusScreen(viewModel: ConnectionViewModel) {
    PollWhileVisible(viewModel, StatusQueries)
    val statusValues by viewModel.statusValues.collectAsState()
    val availability by viewModel.availability.collectAsState()
    val nowPlaying = nowPlaying(statusValues, availability)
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
                WideLensStatusLayout(statusValues, nowPlaying)
            } else {
                CompactLensStatusLayout(statusValues, nowPlaying, maxHeight)
            }
        }
    }
}

@Composable
private fun CompactLensStatusLayout(
    statusValues: Map<String, String>,
    nowPlaying: NowPlaying?,
    minHeight: Dp,
) {
    // The readout's rows tighten (statusRowPadding) so the tab fits the cover screen without
    // scrolling, banner or not: measure the tab's unpadded height (card, titles and footer included), then share
    // out what's left. Converges in one step — the unpadded height doesn't depend on the padding
    // or the gaps (as long as it's worked out in laid-out pixels: statusRowsNaturalDp).
    // Still scrollable: at very large font sizes or in landscape nothing can make it fit.
    val density = LocalDensity.current
    // The tab's content with neither row padding nor section gaps, so neither choice feeds back
    // into itself.
    var core by remember { mutableStateOf(0.dp) }
    // The first frame can only guess the padding (nothing's measured yet), so it's drawn
    // transparent; the second, with the real padding, is the first one seen. Without this the
    // rows visibly slid up as the tab opened. Decided here, from the values this frame is laid
    // out with — not from a flag set during layout, which the same frame's draw already sees.
    val measured = core > 0.dp
    // Between the Now playing card (when there is one), the two panels and the footer.
    val gapCount = if (nowPlaying != null) 3 else 2
    // Shorter phones (an iPhone 13) get tighter gaps and edges so the footer still shows.
    val spacing = statusSpacing(minHeight.value, core.value, STATUS_ROW_COUNT, gapCount)
    val rowPadding = statusRowPadding(
        availableDp = (minHeight - spacing.edgeDp.dp * 2).value,
        otherContentDp = gapCount * spacing.gapDp,
        rowsNaturalDp = core.value,
        rowCount = STATUS_ROW_COUNT,
        density = density.density,
    ).dp
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .heightIn(min = minHeight)
            .graphicsLayer { alpha = if (measured) 1f else 0f }
            .padding(horizontal = 16.dp, vertical = spacing.edgeDp.dp),
    ) {
        StatusDisplay(
            statusValues,
            nowPlaying,
            rowPadding = rowPadding,
            sectionGap = spacing.gapDp.dp,
            modifier = Modifier.onSizeChanged {
                // Gaps are laid out in whole pixels, so they're taken off as laid out (see statusRowsNaturalDp).
                val gapsPx = (spacing.gapDp * density.density).roundToInt() * gapCount
                core = (statusRowsNaturalDp(it.height, rowPadding.value, STATUS_ROW_COUNT, density.density) - gapsPx / density.density).dp
            },
        )
    }
}

@Composable
private fun WideLensStatusLayout(statusValues: Map<String, String>, nowPlaying: NowPlaying?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(WidePadding),
    ) {
        // Unfolded there's room for the two panels side by side, so the card and both fit unscrolled.
        StatusDisplay(statusValues, nowPlaying, rowPadding = 14.dp, sideBySide = true)
    }
}

@Composable
private fun StatusDisplay(
    statusValues: Map<String, String>,
    nowPlaying: NowPlaying?,
    rowPadding: Dp,
    modifier: Modifier = Modifier,
    sideBySide: Boolean = false,
    sectionGap: Dp = StatusSectionGap,
) {
    @Composable
    fun Panel(labels: Map<String, String>, title: String, panelModifier: Modifier = Modifier) = DisplayRows(
        labels.map { (code, label) -> DisplayItem(label, statusValues.shown(code)) },
        modifier = panelModifier,
        rowPadding = rowPadding,
        label = title,
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(sectionGap)) {
        if (nowPlaying != null) NowPlayingCard(nowPlaying)
        if (sideBySide) {
            // Same row count on both sides, so the panels come out the same height.
            Row(horizontalArrangement = Arrangement.spacedBy(StatusSectionGap)) {
                Panel(SIGNAL_LABELS, "Signal", Modifier.weight(1f))
                Panel(PROJECTOR_LABELS, "Projector", Modifier.weight(1f))
            }
        } else {
            Panel(SIGNAL_LABELS, "Signal")
            Panel(PROJECTOR_LABELS, "Projector")
        }
        // The tab polls every few seconds while it's open; pull-to-refresh still works, unadvertised.
        Text(
            "Updates automatically every few seconds",
            style = MaterialTheme.typography.labelMedium,
            color = VMote.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
