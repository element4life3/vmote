package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.theme.GlowCenter
import com.mkonieczki.valerionremote.ui.theme.Ink

@Composable
fun DiscoveryScreen(
    viewModel: ConnectionViewModel,
    uiState: ConnectionUiState,
    snackbarHostState: SnackbarHostState
) {
    var showManualEntry by rememberSaveable { mutableStateOf(false) }
    val searching = uiState is ConnectionUiState.Searching
    val onSearch: (() -> Unit)? = if (searching) null else viewModel::search

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(GlowCenter, Ink),
                        center = Offset(size.width / 2, size.height * 0.32f),
                        radius = size.width * 0.95f
                    )
                )
            }
            // The app draws edge to edge, so keep content clear of the status bar, camera
            // cutout, and gesture bar.
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val wide = maxWidth >= WideLayoutMinWidth
        Column(modifier = Modifier.fillMaxSize()) {
            DiscoveryAppBar()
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
// one fallback for when discovery misbehaves, can never be pushed off the bottom.
@Composable
private fun ColumnScope.CompactDiscovery(
    uiState: ConnectionUiState,
    onSearch: (() -> Unit)?,
    onConnect: (String) -> Unit,
    actions: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        when (uiState) {
            is ConnectionUiState.Found, ConnectionUiState.NothingFound -> {
                ResultHeader(uiState)
                StateDetails(uiState, onConnect, Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp))
            }
            else -> {
                ProjectorRadar(
                    pulsing = uiState is ConnectionUiState.Searching,
                    diameter = 220.dp,
                    onClick = onSearch,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 30.dp, bottom = 10.dp)
                )
                Headline(uiState, TextAlign.Center, Modifier.padding(horizontal = 28.dp))
            }
        }
    }
    Box(modifier = Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp, top = 12.dp)) {
        actions()
    }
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

@Composable
private fun DiscoveryAppBar() {
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProjectorGlyph(size = 34.dp)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Valerion Remote", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun headlineFor(uiState: ConnectionUiState): Pair<String, String> = when (uiState) {
    is ConnectionUiState.Searching ->
        "Searching…" to "Make sure the projector is awake and AWOL Link is turned on."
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
            style = MaterialTheme.typography.headlineSmall,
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

// Once a search has finished, the radar shrinks into this header to make room for results.
@Composable
private fun ResultHeader(uiState: ConnectionUiState) {
    val (title, detail) = headlineFor(uiState)
    Row(
        modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 26.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProjectorCore(diameter = 64.dp, dimmed = uiState is ConnectionUiState.NothingFound)
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StateDetails(uiState: ConnectionUiState, onConnect: (String) -> Unit, modifier: Modifier = Modifier) {
    when (uiState) {
        is ConnectionUiState.Found -> Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            uiState.projectors.forEach { projector ->
                ProjectorCard(projector, onClick = { onConnect(projector.ipAddress) })
            }
        }
        is ConnectionUiState.NothingFound -> SetupChecklist(modifier)
        else -> Unit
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
        .height(56.dp)
    val outline = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
    // Material 3's outlined button labels default to a neutral grey; keep them in the accent.
    val outlinedColors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)
    val label = @Composable { text: String ->
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // The main button keeps one position across every state, so nothing jumps under
        // the user's thumb as a search starts and finishes.
        when (uiState) {
            is ConnectionUiState.Searching -> OutlinedButton(onClick = onStop, modifier = big, border = outline, colors = outlinedColors) {
                label("Stop")
            }
            is ConnectionUiState.Found -> OutlinedButton(onClick = onSearch, modifier = big, border = outline, colors = outlinedColors) {
                label("Search again")
            }
            is ConnectionUiState.NothingFound -> Button(onClick = onSearch, modifier = big) {
                RefreshIcon(tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(modifier = Modifier.width(10.dp))
                label("Search again")
            }
            else -> Button(onClick = onSearch, modifier = big) {
                SearchIcon(tint = MaterialTheme.colorScheme.onPrimary)
                Spacer(modifier = Modifier.width(10.dp))
                label("Search network")
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        TextButton(onClick = onManualEntry) {
            Text(
                "Know the IP address?",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
