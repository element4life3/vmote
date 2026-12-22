package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.shape.CircleShape
import com.mkonieczki.valerionremote.ui.components.focusRing
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.VMote

@Composable
fun DiscoveryScreen(
    viewModel: ConnectionViewModel,
    uiState: ConnectionUiState,
    snackbarHostState: SnackbarHostState
) {
    val colors = VMote.colors
    var showManualEntry by rememberSaveable { mutableStateOf(false) }
    val searching = uiState is ConnectionUiState.Searching
    val onSearch: (() -> Unit)? = if (searching) null else viewModel::search

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(colors.glowCenter, colors.background),
                        center = Offset(size.width / 2, size.height * 0.32f),
                        radius = size.width * 0.95f
                    )
                )
            }
            // The app draws edge to edge, so keep content clear of the status bar, camera
            // cutout, and gesture bar. Not the keyboard: on iPhone a sheet's keyboard would
            // squeeze this screen behind it.
            .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.ime))
    ) {
        val wide = maxWidth >= WideLayoutMinWidth
        Column(modifier = Modifier.fillMaxSize()) {
            DiscoveryWordmark()
            val actions = @Composable {
                DiscoveryActions(
                    uiState = uiState,
                    onSearch = viewModel::search,
                    onStop = viewModel::stopSearch,
                    onManualEntry = { showManualEntry = true }
                )
            }
            if (wide) {
                WideDiscovery(uiState, onSearch, viewModel::connectTo, actions)
            } else {
                CompactDiscovery(uiState, onSearch, viewModel::connectTo, actions)
            }
            // Laid out under the content rather than floating over it: an error covering
            // "Know the IP address?" would hide the one fallback when discovery misbehaves.
            SnackbarHost(hostState = snackbarHostState)
        }
    }

    if (showManualEntry) {
        ManualIpSheet(
            onDismiss = { showManualEntry = false },
            onConnect = { ipAddress ->
                showManualEntry = false
                viewModel.connectTo(ipAddress)
            }
        )
    }
}

// Folded: one column. The middle scrolls and owns the leftover height, so the actions stay
// pinned at thumb height however many projectors answer — and "Know the IP address?", the
// one fallback for when discovery misbehaves, can never be pushed off the bottom. Inside it,
// the radar and headline take whatever height the results panel leaves, centred in it, and
// the panel is only as tall as its contents.
@Composable
private fun ColumnScope.CompactDiscovery(
    uiState: ConnectionUiState,
    onSearch: (() -> Unit)?,
    onConnect: (String) -> Unit,
    actions: @Composable () -> Unit
) {
    val hasResults = uiState is ConnectionUiState.Found || uiState is ConnectionUiState.NothingFound
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                // A minimum height (not a fixed one) gives the weighted radar area below real
                // space to fill while everything fits, and lets the column grow and scroll once
                // it doesn't (many projectors, or a large system font).
                .heightIn(min = maxHeight)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RadarOverHeadline(
                uiState = uiState,
                onSearch = if (hasResults) null else onSearch,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            StateDetails(uiState, onConnect)
        }
    }
    Box(modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp, top = 14.dp)) {
        actions()
    }
}

// The radar with the headline under it, centered as a pair in the height they're given. The
// headline is measured first, so the radar stays full size when both fit above the panel and only
// shrinks on short screens (radarDiameterFor). Found projectors keep the radar exactly where the
// search left it whenever the list fits under it (radarPlacement).
@Composable
private fun RadarOverHeadline(
    uiState: ConnectionUiState,
    onSearch: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    // Where the radar sat before projectors were found. Not state: reading it must not re-measure.
    val pin = remember { RadarPin() }
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val headline = subcompose("headline") {
            Headline(uiState, TextAlign.Center, Modifier.padding(horizontal = 10.dp))
        }.map { it.measure(loose) }
        val headlineHeight = headline.maxOfOrNull { it.height } ?: 0
        val gap = RadarHeadlineGap.roundToPx()
        val width = constraints.maxWidth
        val fits = radarDiameterFor(
            available = if (constraints.hasBoundedHeight) constraints.maxHeight.toDp() else Dp.Infinity,
            headlineHeight = headlineHeight.toDp()
        ).roundToPx()
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else fits + gap + headlineHeight
        // Folding or turning the phone changes the width, and the old spot means nothing there.
        if (pin.width != width) pin.placement = null
        val found = uiState is ConnectionUiState.Found
        val placement = radarPlacement(
            height = height,
            headlineHeight = headlineHeight,
            gap = gap,
            fitDiameter = fits,
            pinned = if (found) pin.placement else null
        )
        if (!found) {
            pin.width = width
            pin.placement = placement
        }
        val radar = subcompose("radar") {
            ProjectorRadar(
                pulsing = uiState is ConnectionUiState.Searching,
                diameter = placement.diameter.toDp(),
                onClick = onSearch,
                dimmed = uiState is ConnectionUiState.NothingFound
            )
        }.map { it.measure(loose) }
        layout(width, height) {
            radar.forEach { it.placeRelative((width - it.width) / 2, placement.top) }
            headline.forEach { it.placeRelative((width - it.width) / 2, placement.top + placement.diameter + gap) }
        }
    }
}

private class RadarPin {
    var width = -1
    var placement: RadarPlacement? = null
}

// Unfolded: the radar on the left, everything else on the right, instead of one column
// stretched across the inner display.
@Composable
private fun ColumnScope.WideDiscovery(
    uiState: ConnectionUiState,
    onSearch: (() -> Unit)?,
    onConnect: (String) -> Unit,
    actions: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            ProjectorRadar(
                pulsing = uiState is ConnectionUiState.Searching,
                diameter = 250.dp,
                onClick = onSearch,
                dimmed = uiState is ConnectionUiState.NothingFound
            )
        }
        // A Box centers the scrolling column while it's shorter than the pane; once it's
        // taller, it fills the pane and scrolls.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Headline(uiState, TextAlign.Start)
                StateDetails(uiState, onConnect, Modifier.padding(top = 20.dp))
                Spacer(modifier = Modifier.height(26.dp))
                actions()
            }
        }
    }
}

// The app's name as a spaced-out wordmark, in the style of the Remote tab's model wordmark but a
// little larger, since here it stands in for the title bar.
@Composable
private fun DiscoveryWordmark() {
    Text(
        "VMOTE",
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, letterSpacing = 5.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp)
    )
}

internal fun headlineFor(uiState: ConnectionUiState): Pair<String, String> = when (uiState) {
    is ConnectionUiState.Searching ->
        "Searching…" to "This takes a few seconds."
    is ConnectionUiState.Found -> {
        val count = uiState.projectors.size
        (if (count == 1) "Found 1 projector" else "Found $count projectors") to "Tap to connect."
    }
    is ConnectionUiState.NothingFound -> "No projector found" to "Check these, then try again."
    else -> "Find your projector" to "We'll look for your Valerion on this Wi-Fi network."
}

@Composable
private fun Headline(uiState: ConnectionUiState, textAlign: TextAlign, modifier: Modifier = Modifier) {
    val (title, detail) = headlineFor(uiState)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StateDetails(uiState: ConnectionUiState, onConnect: (String) -> Unit, modifier: Modifier = Modifier) {
    when (uiState) {
        is ConnectionUiState.Found -> RecessedPanel(modifier = modifier, label = "Found") {
            uiState.projectors.forEach { projector ->
                ProjectorKey(projector, onClick = { onConnect(projector.ipAddress) })
            }
        }
        else -> checklistLabel(uiState)?.let { label ->
            Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                RecessedPanel(label = label) {
                    SetupChecklist()
                }
                if (uiState is ConnectionUiState.NothingFound) {
                    val platform = LocalPlatformUi.current
                    TextButton(
                        onClick = { platform.openWebPage(helpUrl(HelpTopic.CantFindOrConnect)) },
                        modifier = Modifier.focusRing(CircleShape),
                    ) {
                        Text(
                            "Still not found? Get help",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryActions(
    uiState: ConnectionUiState,
    onSearch: () -> Unit,
    onStop: () -> Unit,
    onManualEntry: () -> Unit
) {
    val big = Modifier
        .fillMaxWidth()
        .height(58.dp)
    val shape = RoundedCornerShape(16.dp)
    val key = @Composable { text: String, tone: KeyTone, onClick: () -> Unit, icon: (@Composable (Color) -> Unit)? ->
        RubberKey(onClick = onClick, modifier = big, shape = shape, tone = tone) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    icon(LocalContentColor.current)
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // The main key keeps one position across every state, so nothing jumps under the
        // user's thumb as a search starts and finishes. It's the accent color (like Power) when it's the
        // thing to do next, and plain rubber while searching or once there's a result to tap.
        when (uiState) {
            is ConnectionUiState.Searching -> key("Stop", KeyTone.Rubber, onStop, null)
            is ConnectionUiState.Found -> key("Search again", KeyTone.Rubber, onSearch, null)
            is ConnectionUiState.NothingFound -> key("Search again", KeyTone.Power, onSearch) { RefreshIcon(tint = it) }
            else -> key("Search network", KeyTone.Power, onSearch) { SearchIcon(tint = it) }
        }
        Spacer(modifier = Modifier.height(4.dp))
        TextButton(onClick = onManualEntry, modifier = Modifier.focusRing(CircleShape)) {
            Text(
                "Know the IP address?",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
