package com.mkonieczki.valerionremote.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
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
            // cutout, and gesture bar.
            .windowInsetsPadding(WindowInsets.safeDrawing)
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
            // The panel grows or shrinks smoothly when its contents change (the checklist giving
            // way to found projectors), so the radar centered above it glides instead of jumping.
            StateDetails(uiState, onConnect, Modifier.animateContentSize(tween(RadarGlideMs)))
        }
    }
    Box(modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 12.dp, top = 14.dp)) {
        actions()
    }
}

// The radar with the headline under it, centered as a pair in the height they're given. The
// headline is measured first, so the radar stays full size when both fit above the panel and only
// shrinks on short screens (radarDiameterFor); a change of size glides rather than jumps.
@Composable
private fun RadarOverHeadline(
    uiState: ConnectionUiState,
    onSearch: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    // The size the space calls for, worked out while measuring; the first one is taken as is.
    var target by remember { mutableStateOf(Dp.Unspecified) }
    val diameter = remember { Animatable(0.dp, Dp.VectorConverter) }
    var sized by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == Dp.Unspecified) return@LaunchedEffect
        if (sized) diameter.animateTo(target, tween(RadarGlideMs)) else diameter.snapTo(target)
        sized = true
    }
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val headline = subcompose("headline") {
            Headline(uiState, TextAlign.Center, Modifier.padding(horizontal = 10.dp))
        }.map { it.measure(loose) }
        val headlineHeight = headline.maxOfOrNull { it.height } ?: 0
        val fits = radarDiameterFor(
            available = if (constraints.hasBoundedHeight) constraints.maxHeight.toDp() else Dp.Infinity,
            headlineHeight = headlineHeight.toDp()
        )
        if (fits != target) target = fits
        val shown = if (sized) diameter.value else fits
        val radar = subcompose("radar") {
            ProjectorRadar(
                pulsing = uiState is ConnectionUiState.Searching,
                diameter = shown,
                onClick = onSearch,
                dimmed = uiState is ConnectionUiState.NothingFound
            )
        }.map { it.measure(loose) }
        val radarHeight = radar.maxOfOrNull { it.height } ?: 0
        val gap = RadarHeadlineGap.roundToPx()
        val contentHeight = radarHeight + gap + headlineHeight
        val width = constraints.maxWidth
        val height = if (constraints.hasBoundedHeight) constraints.maxHeight else contentHeight
        layout(width, height) {
            val top = (height - contentHeight) / 2
            radar.forEach { it.placeRelative((width - it.width) / 2, top) }
            headline.forEach { it.placeRelative((width - it.width) / 2, top + radarHeight + gap) }
        }
    }
}

private const val RadarGlideMs = 350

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
            RecessedPanel(modifier = modifier, label = label) {
                SetupChecklist()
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
        TextButton(onClick = onManualEntry) {
            Text(
                "Know the IP address?",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
